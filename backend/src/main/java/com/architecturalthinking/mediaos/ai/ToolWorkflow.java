package com.architecturalthinking.mediaos.ai;

import com.architecturalthinking.mediaos.system.*;
import com.architecturalthinking.mediaos.workflow.EpisodeWorkspaceService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.*;
import static com.architecturalthinking.mediaos.ai.UniversalAiGateway.*;

/**
 * Internal, explicitly episode-pinned workflow. No shell, filesystem, network tools or releases.
 * One initial call and at most one continuation; every tool invocation has its own Director approval.
 * No HTTP exposure until a selected-episode preflight-aware caller is implemented.
 */
public final class ToolWorkflow {
    static final String ROUTE="tool-workflow", TASK="EPISODE_TOOL_WORKFLOW";
    private static final String START="AI_TOOL_WORKFLOW_START", TOOL="AI_TOOL_EXECUTE";
    private static final ThreadLocal<Dispatch> ACTIVE=new ThreadLocal<>();
    private record Dispatch(Request request,String model,long cap){}
    private final JdbcClient jdbc;
    private final TransactionTemplate tx;
    private final ObjectMapper mapper;
    private final PreviewAuthorizationService previews;
    private final DurableToolReplay journal;
    private final AiRuntimePolicyService policy;
    private final EpisodeWorkspaceService workspace;
    private final UniversalAiGateway gateway;
    private final UUID pinnedEpisode;
    private final String model;
    private final long cap;
    private static final List<Tool> TOOLS=List.of(
        new Tool("read_scope","Read the selected episode and task identifiers.",Map.of("type","object","properties",Map.of(),"required",List.of(),"additionalProperties",false)),
        new Tool("save_draft_artifact","Save an isolated, unapproved draft artifact; no production mutation.",
            Map.of("type","object","properties",Map.of("title",Map.of("type","string"),"content",Map.of("type","string")),
                "required",List.of("title","content"),"additionalProperties",false))
    );

    public ToolWorkflow(JdbcClient jdbc,TransactionTemplate tx,ObjectMapper mapper,PreviewAuthorizationService previews,
                        DurableToolReplay journal,AiRuntimePolicyService policy,EpisodeWorkspaceService workspace,
                        UniversalAiGateway gateway,UUID pinnedEpisode,String model,long cap) {
        this.jdbc=jdbc;this.tx=tx;this.mapper=mapper.copy().enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS);this.previews=previews;this.journal=journal;this.policy=policy;
        this.workspace=workspace;this.gateway=gateway;this.pinnedEpisode=Objects.requireNonNull(pinnedEpisode);
        this.model=Objects.requireNonNull(model);this.cap=cap;
        if(cap<=0 || !Set.of("deepseek-v4-pro","deepseek-flash").contains(model))throw denied();
    }

    public boolean availableFor(UUID episode) { return pinnedEpisode.equals(episode); }

    /** Exact object identity, route, model, cap and verified current principal; no externally-created lease. */
    static boolean permits(Request q,Route r) {
        var active=ACTIVE.get();
        return active!=null && active.request()==q && ROUTE.equals(q.routeId()) &&
            TASK.equals(q.scope().taskId()) && "deepseek".equals(r.provider()) &&
            active.model().equals(r.model()) && active.cap()==r.maxChargeMicros() &&
            q.scope().principalId().equals(DirectorIdentity.requireDirector().auditName());
    }

    public record PaidPreview(UUID token,java.time.OffsetDateTime expiresAt,String model,long maxChargeMicros,int maxOutputTokens){}
    public record ToolPreview(UUID token,java.time.OffsetDateTime expiresAt,String callId,String tool,String arguments,boolean writesDraft){}
    public record StartResult(UUID callId,String status,String text){}
    private record Plan(UUID id,Scope scope,String model,long cap,int tokens,List<Message> messages,Result assistant,String state){}

    public PaidPreview previewStart(UUID episode,String prompt,int tokens) {
        actor(episode);var messages=messages(prompt,tokens);
        policy.requirePaidAiEnabled(START);
        var a=previews.issue(START,startBinding(episode,messages,tokens));
        return paid(a,tokens);
    }
    public StartResult start(UUID episode,String prompt,int tokens,String token) {
        String actor=actor(episode);var messages=messages(prompt,tokens);
        policy.requirePaidAiEnabled(START);AiGatewayCostConsent.require(cap);
        UUID call=tx.execute(status->{
            previews.consume(token,START,startBinding(episode,messages,tokens));
            return policy.beginCall("TOOL_WORKFLOW",START,model,tokens);
        });
        var scope=new Scope(actor,episode.toString(),TASK,UUID.fromString(token.trim()).toString());
        var request=new Request(call,scope,ROUTE,messages,EnumSet.of(Capability.TEXT,Capability.TOOLS,Capability.THINKING),TOOLS,tokens);
        try {
            var result=dispatch(request);
            if("stop".equals(result.finishReason()) && result.tools().isEmpty()) {
                if(result.text()==null || result.text().length()>100000)throw denied();
                policy.completeSuccess(call);return new StartResult(call,"COMPLETE",result.text());
            }
            validateCalls(result);
            // This insert is only after the parent has settled in the existing budget ledger.
            int n=jdbc.sql("""
                insert into ai_gateway_tool_plan(parent_id,model,max_charge_micros,max_output_tokens,original_messages,assistant_payload,state)
                select id,:model,:cap,:tokens,:messages,:assistant,'WAITING_TOOLS' from ai_gateway_reservation
                where id=:id and principal_id=:principal and episode_id=:episode and task_id=:task and approval_id=:approval
                  and provider='deepseek' and state='SETTLED'
                """).param("id",call).param("model",model).param("cap",cap).param("tokens",tokens)
                .param("messages",encode(messages)).param("assistant",encode(result)).param("principal",actor)
                .param("episode",scope.episodeId()).param("task",TASK).param("approval",scope.approvalId()).update();
            if(n!=1)throw denied();
            policy.completeSuccess(call);return new StartResult(call,"WAITING_TOOLS","");
        } catch(RuntimeException failure) { policy.completeFailure(call,"TOOL_WORKFLOW_NOT_CONFIRMED");throw failure; }
    }

    public List<ToolCall> pending(UUID episode,UUID parent) {
        var p=plan(episode,parent,false);
        requireState(p,"WAITING_TOOLS");
        Set<String> done=new HashSet<>(jdbc.sql("select call_id from ai_gateway_tool_result where parent_id=:id")
            .param("id",parent).query(String.class).list());
        return p.assistant().tools().stream().filter(c->!done.contains(c.id())).toList();
    }

    public ToolPreview previewTool(UUID episode,UUID parent,String callId) {
        var p=plan(episode,parent,false);requireState(p,"WAITING_TOOLS");
        var c=call(p,callId);requirePending(parent,callId);
        var a=previews.issue(TOOL,toolBinding(p,c));
        return new ToolPreview(a.token(),a.expiresAt(),c.id(),c.name(),c.arguments(),"save_draft_artifact".equals(c.name()));
    }
    public String executeTool(UUID episode,UUID parent,String callId,String token) {
        return tx.execute(status->{
            var p=plan(episode,parent,true);requireState(p,"WAITING_TOOLS");
            var c=call(p,callId);requirePending(parent,callId);
            previews.consume(token,TOOL,toolBinding(p,c));
            var args=validateCall(c);
            String output=switch(c.name()){
                case "read_scope" -> encode(Map.of("episodeId",p.scope().episodeId(),"task",TASK));
                case "save_draft_artifact" -> {
                    String title=args.get("title").asText(),content=args.get("content").asText();
                    if(title.isBlank()||title.length()>200||content.isBlank()||content.length()>40000)throw denied();
                    jdbc.sql("insert into ai_gateway_draft_artifact(parent_id,call_id,title,content) values (:id,:call,:title,:content)")
                        .param("id",parent).param("call",callId).param("title",title).param("content",content).update();
                    yield encode(Map.of("status","UNAPPROVED_DRAFT","artifactParent",parent.toString(),"callId",callId));
                }
                default -> throw denied();
            };
            jdbc.sql("insert into ai_gateway_tool_result(parent_id,call_id,approval_id,result_text) values (:id,:call,:approval,:result)")
                .param("id",parent).param("call",callId).param("approval",UUID.fromString(token.trim())).param("result",output).update();
            var results=results(parent);
            if(results.size()==p.assistant().tools().size()) {
                journal.stage(parent,p.scope(),p.assistant(),TOOLS,results);
                transition(parent,"WAITING_TOOLS","READY");
            }
            return output;
        });
    }

    public PaidPreview previewContinuation(UUID episode,UUID parent) {
        var p=plan(episode,parent,false);requireState(p,"READY");
        policy.requirePaidAiEnabled("AI_TOOL_CONTINUATION");
        return paid(journal.previewPaid(parent,episode.toString(),TASK,terms(p)),p.tokens());
    }

    public StartResult continueOnce(UUID episode,UUID parent,String token) {
        policy.requirePaidAiEnabled("AI_TOOL_CONTINUATION");AiGatewayCostConsent.require(cap);
        record Claimed(Plan plan,UUID call,List<ToolReplay.ToolResult> results){}
        Claimed claimed=tx.execute(status->{
            var p=plan(episode,parent,true);requireState(p,"READY");
            var results=results(parent);
            String expected=encode(ToolReplay.messages(p.assistant(),p.assistant().reasoning(),TOOLS,results,mapper));
            String actual=journal.claimPaid(parent,episode.toString(),TASK,terms(p),token);
            if(!decode(expected,new TypeReference<JsonNode>(){}).equals(decode(actual,new TypeReference<JsonNode>(){})))throw denied();
            UUID id=policy.beginCall("TOOL_WORKFLOW","AI_TOOL_CONTINUATION",model,p.tokens());
            if(jdbc.sql("update ai_gateway_tool_plan set state='CLAIMED',continuation_call_id=:call where parent_id=:id and state='READY'")
                .param("id",parent).param("call",id).update()!=1)throw denied();
            return new Claimed(p,id,results);
        });
        var p=claimed.plan();UUID id=claimed.call();
        var scope=new Scope(p.scope().principalId(),episode.toString(),TASK,UUID.fromString(token.trim()).toString());
        var replay=new Replay(p.assistant(),TOOLS,claimed.results());
        var q=new Request(id,scope,ROUTE,p.messages(),EnumSet.of(Capability.TEXT,Capability.TOOLS,Capability.THINKING),List.of(),p.tokens(),replay);
        try {
            var result=dispatch(q);
            if(!"stop".equals(result.finishReason())||!result.tools().isEmpty()||result.text()==null||result.text().length()>100000)throw denied();
            if(jdbc.sql("update ai_gateway_tool_plan set state='COMPLETE',final_text=:text where parent_id=:id and state='CLAIMED' and continuation_call_id=:call")
                .param("id",parent).param("call",id).param("text",result.text()).update()!=1)throw denied();
            policy.completeSuccess(id);return new StartResult(id,"COMPLETE",result.text());
        } catch(RuntimeException failure) {
            // Terminal: no automatic retry or re-claim, even if gateway denied before dispatch.
            jdbc.sql("update ai_gateway_tool_plan set state='TERMINAL_UNCERTAIN' where parent_id=:id and state='CLAIMED' and continuation_call_id=:call")
                .param("id",parent).param("call",id).update();
            policy.completeFailure(id,"TOOL_CONTINUATION_NOT_CONFIRMED");throw failure;
        }
    }

    private Result dispatch(Request q) {
        if(ACTIVE.get()!=null)throw denied();
        ACTIVE.set(new Dispatch(q,model,cap));
        try {
            Result r=gateway.execute(q);var u=r.usage();
            policy.recordUsage(q.id(),Math.toIntExact(u.inputTokens()),Math.toIntExact(u.outputTokens()),
                Math.toIntExact(Math.addExact(u.inputTokens(),u.outputTokens())),Math.toIntExact(u.cachedInputTokens()),Math.toIntExact(u.reasoningTokens()));
            return r;
        } finally {ACTIVE.remove();}
    }

    private String actor(UUID episode) {
        String actor=DirectorIdentity.requireDirector().auditName();
        if(!pinnedEpisode.equals(episode))throw denied();
        var e=workspace.episode(episode);String number=String.valueOf(e.get("episodeNumber"));
        if(!number.matches("EP[0-9]{3}") || Integer.parseInt(number.substring(2))<9 || !"DRAFT".equals(e.get("status")))throw denied();
        return actor;
    }
    private Plan plan(UUID episode,UUID parent,boolean lock) {
        String actor=actor(episode);
        return jdbc.sql("""
            select p.model,p.max_charge_micros,p.max_output_tokens,p.original_messages,p.assistant_payload,p.state,r.approval_id
            from ai_gateway_tool_plan p join ai_gateway_reservation r on r.id=p.parent_id
            where p.parent_id=:id and r.principal_id=:actor and r.episode_id=:episode and r.task_id=:task
              and r.state='SETTLED' and p.expires_at>now() and p.model=:model and p.max_charge_micros=:cap
            """+(lock?" for update of p":"")).param("id",parent).param("actor",actor).param("episode",episode.toString())
            .param("task",TASK).param("model",model).param("cap",cap)
            .query((rs,n)->new Plan(parent,new Scope(actor,episode.toString(),TASK,rs.getString("approval_id")),
                rs.getString("model"),rs.getLong("max_charge_micros"),rs.getInt("max_output_tokens"),
                decode(rs.getString("original_messages"),new TypeReference<List<Message>>(){}),
                decode(rs.getString("assistant_payload"),new TypeReference<Result>(){}),rs.getString("state")))
            .optional().orElseThrow(ToolWorkflow::denied);
    }
    private List<ToolReplay.ToolResult> results(UUID parent) {
        return jdbc.sql("select call_id,result_text from ai_gateway_tool_result where parent_id=:id order by call_id")
            .param("id",parent).query((r,n)->new ToolReplay.ToolResult(r.getString(1),r.getString(2))).list();
    }
    private void requirePending(UUID parent,String callId) {
        if(jdbc.sql("select exists(select 1 from ai_gateway_tool_result where parent_id=:id and call_id=:call)")
            .param("id",parent).param("call",callId).query(Boolean.class).single())throw denied();
    }
    private void transition(UUID id,String from,String to) {
        if(jdbc.sql("update ai_gateway_tool_plan set state=:to where parent_id=:id and state=:from")
            .param("id",id).param("from",from).param("to",to).update()!=1)throw denied();
    }
    private static void requireState(Plan p,String state){if(!state.equals(p.state()))throw denied();}
    private ToolCall call(Plan p,String id){return p.assistant().tools().stream().filter(c->c.id().equals(id)).findFirst().orElseThrow(ToolWorkflow::denied);}
    private void validateCalls(Result r) {
        if(!"tool_calls".equals(r.finishReason())||r.tools().isEmpty()||r.tools().size()>8||
            r.reasoning()==null||r.reasoning().length()>200000||r.text()==null||r.text().length()>100000||encode(r).length()>400000)throw denied();
        Set<String> ids=new HashSet<>();
        for(var c:r.tools()){if(!ids.add(c.id()))throw denied();validateCall(c);}
    }
    private JsonNode validateCall(ToolCall c) {
        if(c.id()==null||!c.id().matches("[A-Za-z0-9_-]{1,128}")||c.arguments()==null||c.arguments().length()>50000)throw denied();
        var def=TOOLS.stream().filter(t->t.name().equals(c.name())).findFirst().orElseThrow(ToolWorkflow::denied);
        return new StrictJson(mapper).validate(c.arguments(),mapper.valueToTree(def.schema()));
    }
    private List<Message> messages(String prompt,int tokens) {
        if(prompt==null||prompt.isBlank()||prompt.length()>20000||tokens<1||tokens>9000)throw denied();
        return List.of(new Message("system","Work only on the selected episode. Tools are proposals requiring separate Director approval. Drafts are not approved production assets."),
            new Message("user",prompt));
    }
    private String startBinding(UUID ep,List<Message> messages,int tokens){return encode(List.of(ep,TASK,ROUTE,model,cap,tokens,messages,TOOLS));}
    private String toolBinding(Plan p,ToolCall c){return encode(List.of(p.id(),p.scope().episodeId(),TASK,"handler-v1",c));}
    private String terms(Plan p){return encode(List.of(p.id(),p.scope().episodeId(),TASK,ROUTE,model,cap,p.tokens(),p.messages(),TOOLS));}
    private PaidPreview paid(PreviewAuthorizationService.IssuedAuthorization a,int tokens){return new PaidPreview(a.token(),a.expiresAt(),model,cap,tokens);}
    private String encode(Object obj){try{return mapper.writeValueAsString(obj);}catch(Exception e){throw denied();}}
    private <T>T decode(String json,TypeReference<T> type){try{return mapper.readValue(json,type);}catch(Exception e){throw denied();}}
    private static Rejected denied(){return new Rejected("TOOL_WORKFLOW_DENIED");}
}
