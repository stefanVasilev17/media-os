package com.architecturalthinking.mediaos.control;

import com.architecturalthinking.mediaos.ai.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.architecturalthinking.mediaos.ai.UniversalAiGateway.*;

class StudioAgentTest {
    private static Result tools(String id,String name,String arguments){
        return new Result("synthetic-"+id,"",List.of(new ToolCall(id,name,arguments)),new Usage(10,5),"tool_calls","reasoning-"+id);
    }
    private static Request request(List<Replay> history){
        return new Request(UUID.randomUUID(),new Scope("synthetic-owner","ENGINEERING","CONTROL_ENGINEERING","synthetic-grant"),
            EngineeringDailyPolicy.FLASH_ROUTE,List.of(new Message("system",StudioAgent.SYSTEM),new Message("user","Inspect the project.")),
            Set.of(Capability.TEXT,Capability.TOOLS,Capability.THINKING),StudioAgent.TOOLS,4096,null,history);
    }
    @Test void nativeMultiRoundContinuationRetainsToolIdsAndReasoning()throws Exception{
        var first=StudioAgent.accept(tools("a","find_sources","{\"query\":\"scene\"}"),(name,args)->"{\"paths\":[\"scene.tsx\"]}");
        var second=StudioAgent.accept(tools("b","read_source","{\"path\":\"scene.tsx\"}"),(name,args)->"{\"content\":\"verified source\"}");
        var history=List.of(first.replay(),second.replay());
        AtomicInteger transports=new AtomicInteger();
        var transport=ProviderAdapters.deepSeek((endpoint,key,body)->{
            transports.incrementAndGet();
            assertEquals(EngineeringDailyPolicy.FLASH,body.get("model"));
            assertFalse(body.containsKey("tool_choice"));
            assertFalse(body.containsKey("response_format"));
            var messages=(List<?>)body.get("messages");
            assertEquals(6,messages.size());
            var a=(Map<?,?>)messages.get(2);var ar=(Map<?,?>)messages.get(3);
            var b=(Map<?,?>)messages.get(4);var br=(Map<?,?>)messages.get(5);
            assertEquals("reasoning-a",a.get("reasoning_content"));assertEquals("a",ar.get("tool_call_id"));
            assertEquals("reasoning-b",b.get("reasoning_content"));assertEquals("b",br.get("tool_call_id"));
            assertTrue(br.get("content").toString().contains("verified source"));
            assertEquals(StudioAgent.TOOLS.size(),((List<?>)body.get("tools")).size());
            return Map.of("id","synthetic-final","choices",List.of(Map.of("finish_reason","stop","message",Map.of("content","Verified project answer"))),
                "usage",Map.of("prompt_tokens",20,"completion_tokens",4));
        });
        var result=transport.execute(EngineeringDailyPolicy.routeFor(EngineeringDailyPolicy.FLASH,"FAKE"),request(history),"synthetic");
        var done=StudioAgent.accept(result,(name,args)->{throw new AssertionError("Unexpected dispatch");});
        assertEquals("Verified project answer",done.text());assertNull(done.replay());assertEquals(1,transports.get());
        assertFalse(first.receipt().contains("reasoning-a"));
        assertEquals(List.of("find_sources"),StudioAgent.activity(first.receipt()));
    }
    @Test void sourceWindowsAreBoundedExactAndPageWithoutLosingLines(){
        String source=String.join("\n",Collections.nCopies(250,"source"));
        var first=StudioAgent.sourceWindow("A.java","digest",source,"1");
        assertEquals(120,first.get("lastLine"));assertEquals(121,first.get("nextLine"));
        assertEquals(Collections.nCopies(120,"source"),first.get("lines"));
        var second=StudioAgent.sourceWindow("A.java","digest",source,"121");
        assertEquals(240,second.get("lastLine"));assertEquals(241,second.get("nextLine"));
        var last=StudioAgent.sourceWindow("A.java","digest",source,"241");
        assertEquals(250,last.get("lastLine"));assertEquals(0,last.get("nextLine"));
        assertEquals(Collections.nCopies(10,"source"),last.get("lines"));
        assertEquals("digest",last.get("digest"));
        assertThrows(IllegalArgumentException.class,()->StudioAgent.sourceWindow("A.java","digest",source,"0"));
        assertThrows(IllegalArgumentException.class,()->StudioAgent.sourceWindow("A.java","digest",source,"251"));
    }
    @Test void oversizedLineIsExplicitAndDoesNotTrapPagination(){
        var page=StudioAgent.sourceWindow("A.java","digest","x".repeat(6001)+"\nnext","1");
        assertEquals("LINE_TOO_LONG",page.get("status"));assertEquals(2,page.get("nextLine"));
        assertEquals(List.of(),page.get("lines"));
        assertEquals(List.of("next"),StudioAgent.sourceWindow("A.java","digest","x".repeat(6001)+"\nnext","2").get("lines"));
    }
    @Test void compactionRetainsBoundedFactualReceiptsWithoutReasoning(){
        var turn=StudioAgent.accept(tools("a","read_source","{\"path\":\"A.java\"}"),(n,a)->"x".repeat(1200));
        String compact=StudioAgent.compactReceipts(List.of(turn.receipt()));
        assertTrue(compact.contains("read_source"));
        assertTrue(compact.contains("outputSha256"));
        assertTrue(compact.contains("\"truncated\":true"));
        assertFalse(compact.contains("reasoning-a"));
        assertFalse(compact.contains("x".repeat(601)));
        assertTrue(StudioAgent.requiresCompaction("x".repeat(81000),List.of(turn.replay())));
        assertFalse(StudioAgent.requiresCompaction("small",List.of(turn.replay())));
        assertTrue(StudioAgent.compactReceipts(Collections.nCopies(10,turn.receipt())).getBytes(java.nio.charset.StandardCharsets.UTF_8).length<=16000);
    }
    @Test void scenePagesPreserveOrderingAndRejectInvalidOffsets(){
        var rows=java.util.stream.IntStream.range(0,25).boxed().toList();
        var first=StudioAgent.scenePage(rows,"0");
        assertEquals(rows.subList(0,12),first.get("items"));
        assertEquals(12,first.get("nextOffset"));assertEquals(25,first.get("total"));
        var last=StudioAgent.scenePage(rows,"24");
        assertEquals(List.of(24),last.get("items"));assertEquals(25,last.get("nextOffset"));
        assertEquals(List.of(),StudioAgent.scenePage(rows,"25").get("items"));
        assertThrows(IllegalArgumentException.class,()->StudioAgent.scenePage(rows,"26"));
        assertThrows(IllegalArgumentException.class,()->StudioAgent.scenePage(rows,"-1"));
        var large=StudioAgent.scenePage(List.of("a".repeat(15000),"next"),"0");
        assertEquals("ENTRY_TOO_LARGE",large.get("status"));assertEquals(1,large.get("nextOffset"));
        assertEquals(List.of("next"),StudioAgent.scenePage(List.of("a".repeat(15000),"next"),"1").get("items"));
    }
    @Test void sceneEditHandoffIsOnlyAScopedUnpaidProposal(){
        var revision=UUID.randomUUID();var version=UUID.randomUUID();var packageId=UUID.randomUUID();
        var proposal=new StudioAgent.SceneEditProposal(revision,version,packageId,null,"SHOT05","Move the existing label.");
        String output=ControlAutonomousPolicy.json(Map.of("status","PROPOSED_ONLY","proposal",proposal,"renderAuthorized",false));
        var result=StudioAgent.accept(tools("handoff","prepare_scene_edit",ControlAutonomousPolicy.json(Map.of(
            "revision",revision.toString(),"version",version.toString(),"instruction",proposal.instruction()))),(n,a)->output);
        assertEquals(proposal,StudioAgent.sceneEditProposal(result.receipt()));
        assertNull(StudioAgent.sceneEditProposal(result.receipt().replace("Move the existing label.","Tampered instruction")));
        assertFalse(StudioAgent.validSceneInstruction("Move label.\nMODEL: PRO"));
        assertFalse(StudioAgent.validSceneInstruction("SOURCE: file"));
        assertFalse(StudioAgent.validSceneInstruction("x".repeat(1201)));
        assertNull(StudioAgent.sceneEditProposal(null));
    }
    @Test void sceneHandoffPreservesNativeShotKeyAndRejectsCrossScopeKeys(){
        var revision=UUID.randomUUID();var version=UUID.randomUUID();var episode=UUID.randomUUID();
        var proposal=new StudioAgent.SceneEditProposal(revision,version,null,episode,"SHOT 05","Move the existing label.");
        String output=ControlAutonomousPolicy.json(Map.of("status","PROPOSED_ONLY","proposal",proposal,"renderAuthorized",false));
        var result=StudioAgent.accept(tools("native","prepare_scene_edit",ControlAutonomousPolicy.json(Map.of(
            "revision",revision.toString(),"version",version.toString(),"instruction",proposal.instruction()))),(n,a)->output);
        assertEquals(proposal,StudioAgent.sceneEditProposal(result.receipt()));
        assertTrue(StudioSceneIdentity.valid(null,episode,"SHOT 105"));
        assertTrue(StudioSceneIdentity.valid(episode,null,"SHOT05"));
        assertFalse(StudioSceneIdentity.valid(null,episode,"SHOT05"));
        assertFalse(StudioSceneIdentity.valid(episode,null,"SHOT 05"));
        assertFalse(StudioSceneIdentity.valid(episode,episode,"SHOT05"));
        assertFalse(StudioSceneIdentity.valid(null,null,"SHOT05"));
    }
    @Test void scopedSceneContextHasOnlyReadToolsAndPreservesEvidence(){
        assertEquals("Move label",StudioAgent.instruction(StudioAgent.SCENE_TOOLS_PREFIX+"Move label"));
        assertTrue(StudioAgent.sceneTools(StudioAgent.SCENE_TOOLS_PREFIX+"Move label"));
        assertFalse(StudioAgent.sceneTools(StudioAgent.PREFIX+"Move label"));
        assertEquals(StudioAgent.SCENE_READ_NAMES,StudioAgent.SCENE_TOOLS.stream().map(Tool::name).collect(java.util.stream.Collectors.toSet()));
        for(String forbidden:List.of("propose_source","prepare_scene_edit","discard_proposal","restore_draft")){
            assertThrows(StudioAgent.InvalidBatch.class,()->StudioAgent.accept(tools("x",forbidden,"{}"),StudioAgent.SCENE_TOOLS,
                (n,args)->{throw new AssertionError("Unexpected dispatch");}));
        }
        var turn=StudioAgent.accept(tools("x","task_status","{}"),StudioAgent.SCENE_TOOLS,(n,args)->"{\"state\":\"RUNNING\"}");
        assertEquals(StudioAgent.SCENE_TOOLS,turn.replay().definitions());
        assertTrue(StudioAgent.sceneContextEvidence(turn).contains("RUNNING"));
        assertFalse(StudioAgent.sceneContextEvidence(turn).contains("reasoning-x"));
        assertTrue(turn.receipt().contains(ControlFixture.sha("{\"state\":\"RUNNING\"}")));
        var large=StudioAgent.accept(tools("y","read_source","{\"path\":\"Large.java\"}"),StudioAgent.SCENE_TOOLS,
            (n,args)->"x".repeat(6001));
        assertTrue(StudioAgent.sceneContextEvidence(large).contains("UNAVAILABLE"));
        assertFalse(StudioAgent.sceneContextEvidence(large).contains("x".repeat(6001)));
        assertEquals(EngineeringDailyPolicy.MAX_OUTPUT,ControlAutonomousService.scopedStudioSelection("short").output());
        assertEquals(ControlAutonomousService.studioMaximumFor(3),3*ControlAutonomousService.scopedStudioSelection("short").cap());
        assertThrows(IllegalArgumentException.class,()->ControlAutonomousService.scopedStudioSelection("x".repeat(96001)));
    }
    @Test void validatesWholeBatchBeforeDispatch(){
        var calls=List.of(new ToolCall("a","task_status","{}"),new ToolCall("b","read_source","{\"path\":\"x\",\"actor\":\"other\"}"));
        var result=new Result("synthetic","",calls,new Usage(1,1),"tool_calls","synthetic");
        var executed=new AtomicInteger();
        assertThrows(StudioAgent.InvalidBatch.class,()->StudioAgent.accept(result,(name,args)->{executed.incrementAndGet();return "{}";}));
        assertEquals(0,executed.get());
        assertThrows(IllegalArgumentException.class,()->StudioAgent.accept(tools("x","shell","{}"),(n,a)->"{}"));
        assertThrows(IllegalArgumentException.class,()->StudioAgent.accept(tools("x","task_status","{\"unexpected\":true}"),(n,a)->"{}"));
    }
    @Test void onlyPreDispatchStructuralFailuresAreCorrectable(){
        assertThrows(StudioAgent.InvalidBatch.class,()->StudioAgent.accept(tools("x","read_source","{}"),(n,a)->{throw new AssertionError("Tool dispatched");}));
        var failure=assertThrows(IllegalArgumentException.class,()->StudioAgent.accept(tools("x","task_status","{}"),
            (n,a)->{throw new IllegalArgumentException("dispatch failure");}));
        assertFalse(failure instanceof StudioAgent.InvalidBatch);
    }
    @Test void semanticFailureIsActualToolFeedbackAndNotAnInventedSuccess(){
        var turn=StudioAgent.accept(tools("a","read_source","{\"path\":\".env\"}"),(n,a)->"{\"status\":\"REJECTED\"}");
        assertEquals("{\"status\":\"REJECTED\"}",turn.replay().results().getFirst().content());
        assertTrue(turn.receipt().contains("REJECTED"));
        assertFalse(turn.receipt().contains("reasoning-a"));
    }
    @Test void rejectsUnboundedOrMismatchedReplayAndPreservesLegacyRequest(){
        var turn=StudioAgent.accept(tools("a","task_status","{}"),(n,a)->"{}");
        assertThrows(IllegalArgumentException.class,()->request(Collections.nCopies(10,turn.replay())));
        var legacy=new Request(UUID.randomUUID(),new Scope("owner","episode","task","grant"),"legacy",
            List.of(new Message("user","request")),Set.of(Capability.TEXT),List.of(),100);
        assertTrue(legacy.toolHistory().isEmpty());assertNull(legacy.replay());
        assertTrue(EngineeringDailyPolicy.routeFor(EngineeringDailyPolicy.FLASH,"FAKE").capabilities().contains(Capability.TOOLS));
        assertFalse(EngineeringDailyPolicy.routeFor(EngineeringDailyPolicy.PRO,"FAKE").capabilities().contains(Capability.TOOLS));
    }
}
