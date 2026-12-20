package com.architecturalthinking.mediaos.control;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.architecturalthinking.mediaos.system.PreviewAuthorizationService;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.util.*;

@Service
public class ControlDelegationService {
    private static final ObjectMapper JSON=JsonMapper.builder().enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();
    private final ControlCenterService center;
    private final JdbcClient jdbc;
    private final TransactionTemplate tx;
    private final PreviewAuthorizationService approvals;
    public record Assignment(String agent,String instruction,List<String> dependsOn){
        public Assignment(String agent,String instruction){this(agent,instruction,List.of());}
        public Assignment{dependsOn=List.copyOf(dependsOn);}
    }
    public record Plan(UUID token,String expiresAt,String mode,List<Assignment> assignments){}
    public ControlDelegationService(ControlCenterService center,JdbcClient jdbc,PlatformTransactionManager tx,PreviewAuthorizationService approvals){
        this.center=center;this.jdbc=jdbc;this.tx=new TransactionTemplate(tx);this.approvals=approvals;
    }
    public Plan preview(UUID ep,UUID parent,String mode){
        String actor=center.actor(ep);var task=center.task(ep,actor,parent);var assignments=plan(ep,task,mode);
        var auth=approvals.issue("CONTROL_DELEGATE",binding(parent,mode,assignments));
        return new Plan(auth.token(),auth.expiresAt().toString(),mode,assignments);
    }
    public List<ControlCenterService.Task> apply(UUID ep,UUID parent,String mode,String token,UUID audit){
        String actor=center.actor(ep);
        return tx.execute(status->{
            var task=center.task(ep,actor,parent);
            var assignments=plan(ep,task,mode);
            String binding=binding(parent,mode,assignments);
            approvals.consume(token,"CONTROL_DELEGATE",binding);
            List<UUID> ids=assignments.stream().map(a->UUID.randomUUID()).toList();
            int n=jdbc.sql("insert into ai_control_delegation(parent_id,actor_id,mode,proposal_hash,child_ids,audit_id) values(:id,:actor,:mode,:sha,cast(:children as jsonb),:audit) on conflict do nothing")
                .param("id",parent).param("actor",actor).param("mode",mode).param("sha",ControlFixture.sha(binding)).param("children",json(ids)).param("audit",audit).update();
            if(n!=1)throw denied("Delegation already applied; open the saved child tasks.");
            List<ControlCenterService.Task> children=new ArrayList<>();
            for(int i=0;i<assignments.size();i++){var a=assignments.get(i);children.add(center.enqueue(ep,a.agent(),a.instruction(),ids.get(i),parent,audit));}
            Map<String,UUID> owners=new HashMap<>();
            for(int i=0;i<assignments.size();i++){
                Assignment a=assignments.get(i);UUID child=ids.get(i);
                for(String predecessor:a.dependsOn())jdbc.sql("insert into ai_control_dependency(task_id,prerequisite_id) values(:task,:prior)").param("task",child).param("prior",owners.get(predecessor)).update();
                owners.put(a.agent(),child);
            }
            return List.copyOf(children);
        });
    }
    private List<Assignment> plan(UUID ep,ControlCenterService.Task task,String mode){
        if(!task.agent().equals(ep==null?"development":"director"))throw denied("Only Director or Development may delegate.");
        if("LOCAL_RULES".equals(mode)){
            if(!"QUEUED".equals(task.state()))throw denied("Local planner applies only to queued tasks.");
            if(ep!=null&&!Ep0072PlanningScope.matches(ep))return productionPreparationPlan();
            String context=task.instruction().substring(0,Math.min(8000,task.instruction().length()));
            return ep==null?List.of(new Assignment("system-architect","Design a bounded solution for: "+context),new Assignment("java","Propose implementation for: "+context),new Assignment("test","Define independent acceptance tests for: "+context)):
                List.of(new Assignment("research","Verify facts for: "+context),new Assignment("architect","Prepare architecture for: "+context),new Assignment("scriptwriter","Draft a script for: "+context),new Assignment("visual-designer","Prepare visual direction for: "+context));
        }
        if(!"MODEL_RESULT".equals(mode)||!"COMPLETE".equals(task.state()))throw denied("No confirmed Director proposal.");
        if(ep==null&&jdbc.sql("select exists(select 1 from ai_control_engineering_result where task_id=:id and state='REJECTED')").param("id",task.id()).query(Boolean.class).single())throw denied("Engineering proposal rejected.");
        String text=jdbc.sql("select content from ai_control_message where task_id=:id and role='AGENT' order by created_at desc,id limit 1").param("id",task.id()).query(String.class).optional().orElse("");
        return parse(text,ep==null?ControlCenterService.ENGINEERING_AGENTS:ControlCenterService.PRODUCTION_AGENTS,ep==null?"development":"director");
    }
    static List<Assignment> productionPreparationPlan(){
        return List.of(
            new Assignment("research","Prepare a source-grounded Truth Map, unknowns and evidence gaps for the Director instruction. Return a concise, self-contained handoff."),
            new Assignment("architect","Use the verified research handoff to define architecture, normal/failure paths and teaching boundaries. Carry forward relevant facts and uncertainties.",List.of("research")),
            new Assignment("scriptwriter","Prepare the English narration outline, timing estimates, three aha moments and three standalone reels, grounded in the architecture handoff. Preserve unresolved facts.",List.of("architect")),
            new Assignment("storyboard","Map the script handoff into a shot-by-shot HEAR → SEE plan. Include relevant narration and timing estimates; do not claim approved voice timing.",List.of("scriptwriter")),
            new Assignment("visual-designer","Propose three visual directions and concrete shot choreography from the storyboard. Preserve narration and physical architecture; require Director selection before implementation.",List.of("storyboard")),
            new Assignment("object-engineer","Produce the reusable asset inventory and missing-object specifications for the visual directions. Distinguish proposed assets from verified approved assets; no source changes or rendering.",List.of("visual-designer")));
    }
    static List<Assignment> parse(String text){
        return parse(text,ControlCenterService.PRODUCTION_AGENTS,"director");
    }
    static List<Assignment> parse(String text,List<String> roles,String lead){
        try{
            if(text.length()>48000)throw denied("Proposal too large.");
            var root=JSON.readTree(text);
            if(!root.isObject()||root.size()!=1||!root.path("delegations").isArray()||root.path("delegations").size()<1||root.path("delegations").size()>6)throw denied("Invalid structured proposal.");
            var found=new HashSet<String>();List<Assignment> out=new ArrayList<>();
            for(var item:root.path("delegations")){
                if(!item.isObject()||(item.size()!=2&&!(item.size()==3&&item.has("dependsOn")))||!item.path("agent").isTextual()||!item.path("instruction").isTextual())throw denied("Invalid assignment.");
                String a=item.path("agent").asText(),i=item.path("instruction").asText();
                if(!roles.contains(a)||a.equals(lead)||found.contains(a)||i.isBlank()||i.length()>8000)throw denied("Invalid specialist assignment.");
                List<String> dependencies=new ArrayList<>();
                if(item.has("dependsOn")){
                    if(!item.path("dependsOn").isArray()||item.path("dependsOn").size()>5)throw denied("Invalid dependencies.");
                    for(var dep:item.path("dependsOn")){if(!dep.isTextual()||!found.contains(dep.asText())||dependencies.contains(dep.asText()))throw denied("Dependencies must name distinct earlier assignments.");dependencies.add(dep.asText());}
                }
                found.add(a);out.add(new Assignment(a,i,dependencies));
            }
            return List.copyOf(out);
        }catch(Exception e){throw denied("No valid structured Director proposal.");}
    }
    private static String binding(UUID parent,String mode,List<Assignment> items){return parent+"|"+mode+"|"+json(items);}
    private static String json(Object value){try{return JSON.writeValueAsString(value);}catch(Exception e){throw denied("Invalid proposal.");}}
    private static ResponseStatusException denied(String msg){return new ResponseStatusException(HttpStatus.CONFLICT,msg);}
}
