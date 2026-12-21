package com.architecturalthinking.mediaos.control;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

class ControlAutonomousQaTest {
    static final String PROJECT="10000000-0000-0000-0000-000000000000", ENV="20000000-0000-0000-0000-000000000000",
            SERVICE="30000000-0000-0000-0000-000000000000", BACKEND="40000000-0000-0000-0000-000000000000",
            DEPLOYMENT="50000000-0000-0000-0000-000000000000", SHA="a".repeat(40);

    @Test void productionProjectAndMissingTokenNeverBecomeAvailable() {
        for (String project:List.of(BACKEND,"a2b47ba1-385e-4410-93ee-b2198492b724","")) {
            var qa=new ControlRailwayQa(project,ENV,SERVICE,BACKEND,true,(q,v)->fail("No API call expected"));
            assertFalse(qa.available());
            assertThrows(IllegalStateException.class,()->qa.dispatch(SHA));
        }
        assertFalse(new ControlRailwayQa(PROJECT,ENV,SERVICE,BACKEND,false,(q,v)->fail()).available());
    }

    @Test void confirmsDedicatedTargetAndDispatchesOnlyExactSha() {
        var mutations=new AtomicInteger();
        var qa=client((q,v)->{
            if(q.contains("query QaTarget")){
                assertEquals(Map.of("projectId",PROJECT,"environmentId",ENV,"serviceId",SERVICE),v);
                return target();
            }
            assertTrue(q.contains("serviceInstanceDeployV2"));
            assertEquals(Map.of("environmentId",ENV,"serviceId",SERVICE,"commitSha",SHA),v);
            mutations.incrementAndGet();
            return tree(Map.of("serviceInstanceDeployV2",DEPLOYMENT));
        });
        qa.verifyTarget();
        assertEquals(DEPLOYMENT,qa.dispatch(SHA));
        assertThrows(IllegalStateException.class,()->qa.dispatch("main"));
        assertEquals(1,mutations.get());
    }

    @Test void rejectsWrongTargetSecretsAutoDeployVolumesAndMissingFields() {
        var changes=List.<Consumer<com.fasterxml.jackson.databind.node.ObjectNode>>of(
            n->n.withObject("/projectToken").put("environmentId",BACKEND),
            n->n.withObject("/serviceInstance").put("railwayConfigFile","/railway.json"),
            n->n.withObject("/serviceInstance").put("startCommand","anything"),
            n->n.withObject("/variables").put("DATABASE_URL","fixture"),
            n->n.withObject("/serviceInstanceAutoDeployStatus").put("enabled",true),
            n->n.withArray("/environment/volumeInstances/edges").addObject(),
            n->n.withArray("/environment/serviceInstances/edges").addObject(),
            n->n.withObject("/serviceInstance/latestDeployment").put("status","BUILDING"),
            n->n.remove("variables"));
        for(var change:changes){
            var target=target();change.accept(target);
            assertThrows(IllegalStateException.class,()->client((q,v)->target).verifyTarget());
        }
    }

    @Test void pollsOnlyReturnedDeploymentAndRejectsDifferentCommitsBeforeReadingLogs() {
        var qa=client((q,v)->{
            assertEquals(Map.of("id",DEPLOYMENT),v);
            if(q.contains("query QaDeployment")) return deployment(SHA);
            assertTrue(q.contains("buildLogs"));
            return tree(Map.of("buildLogs",logs(maven(),frontend())));
        });
        assertEquals(new ControlRailwayQa.Result("PASSED","PASSED","PASSED"),qa.result(DEPLOYMENT,SHA));
        var wrong=client((q,v)->{
            assertTrue(q.contains("query QaDeployment"));
            return deployment("b".repeat(40));
        });
        assertThrows(IllegalStateException.class,()->wrong.result(DEPLOYMENT,SHA));
        assertThrows(IllegalStateException.class,()->client((q,v)->tree(Map.of("serviceInstanceDeployV2",42))).dispatch(SHA));
    }

    @Test void buildStatusAloneCannotPassAndMissingLogsCanArriveLater() {
        assertEquals("PENDING",ControlRailwayQa.evidence("SUCCESS",SHA,logs()).state());
        assertEquals("PENDING",ControlRailwayQa.evidence("SUCCESS",SHA,logs("test output: "+maven(),frontend())).state());
        assertEquals("PENDING",ControlRailwayQa.evidence("FAILED",SHA,logs()).state());
        assertEquals(new ControlRailwayQa.Result("FAILED","NOT_RUN","FAILED"),ControlRailwayQa.evidence("FAILED",SHA,
                logs(frontend().replace("PASSED","FAILED"))));
        assertEquals("FAILED",ControlRailwayQa.evidence("CRASHED",SHA,logs(maven(),frontend())).state());
        assertThrows(IllegalStateException.class,()->ControlRailwayQa.evidence("SUCCESS",SHA,logs(maven(),maven(),frontend())));
        assertThrows(IllegalStateException.class,()->ControlRailwayQa.evidence("SUCCESS",SHA,logs(maven().replace(SHA,"b".repeat(40)),frontend())));
    }

    private static ControlRailwayQa client(ControlRailwayQa.Api api){return new ControlRailwayQa(PROJECT,ENV,SERVICE,BACKEND,true,api);}
    private static JsonNode tree(Object o){return ControlAutonomousPolicy.JSON.valueToTree(o);}
    private static JsonNode logs(String... lines){return tree(java.util.Arrays.stream(lines).map(s->Map.of("message",s)).toList());}
    private static String maven(){return "#16 20.900 MEDIAOS_QA_V1 "+SHA+" MAVEN PASSED";}
    private static String frontend(){return "MEDIAOS_QA_V1 "+SHA+" FRONTEND PASSED";}
    private static JsonNode deployment(String sha){return tree(Map.of("deployment",Map.of("id",DEPLOYMENT,"projectId",PROJECT,
            "environmentId",ENV,"serviceId",SERVICE,"status","SUCCESS","meta",Map.of("commitHash",sha))));}
    private static com.fasterxml.jackson.databind.node.ObjectNode target(){
        try{return (com.fasterxml.jackson.databind.node.ObjectNode)ControlAutonomousPolicy.JSON.readTree("""
            {"projectToken":{"projectId":"%1$s","environmentId":"%2$s"},
             "environment":{"projectId":"%1$s","id":"%2$s","serviceInstances":{"edges":[{"node":{"serviceId":"%3$s"}}]},"volumeInstances":{"edges":[]}},
             "serviceInstance":{"environmentId":"%2$s","serviceId":"%3$s","source":{"repo":"stefanVasilev17/media-os","image":null},
                "railwayConfigFile":"/railway.qa.json","rootDirectory":null,"dockerfilePath":null,"buildCommand":null,"startCommand":null,"healthcheckPath":null,"cronSchedule":null,
                "preDeployCommand":null,"domains":{"serviceDomains":[],"customDomains":[]},"latestDeployment":null},
             "serviceInstanceAutoDeployStatus":{"enabled":false},"variables":{"MEDIAOS_AUTONOMOUS_QA":"1"}}
            """.formatted(PROJECT,ENV,SERVICE));}catch(Exception e){throw new AssertionError(e);}
    }
}
