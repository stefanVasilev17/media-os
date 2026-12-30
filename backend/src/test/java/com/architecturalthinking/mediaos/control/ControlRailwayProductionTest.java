package com.architecturalthinking.mediaos.control;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static com.architecturalthinking.mediaos.control.ControlRailwayProduction.*;

class ControlRailwayProductionTest {
    static final String SHA="a".repeat(40), ID="130caacb-8f9f-4b98-ba1b-72ad6e6b0df8";
    static JsonNode node(Object o){return ControlAutonomousPolicy.JSON.valueToTree(o);}
    static Map<String,Object> deployment(String status,String commit){return Map.of("id",ID,"projectId",PROJECT,"environmentId",ENV,"serviceId",BACKEND,"status",status,"meta",Map.of("commitHash",commit));}
    static Object events(String step, Map<String,?> payload){
        var fields=new java.util.HashMap<String,Object>();fields.put("error",null);fields.put("skipped",null);fields.putAll(payload);
        return Map.of("edges",List.of(Map.of("node",Map.of("step",step,"completedAt","2026-01-01T01:00:00Z","payload",fields))),"pageInfo",Map.of("hasNextPage",false));
    }
    @Test void exactShaMutationTargetsBackendOnly(){
        var client=new ControlRailwayProduction(true,(q,v)->{
            assertTrue(q.contains("serviceInstanceDeployV2(environmentId:$environment,serviceId:$service,commitSha:$sha)"));
            assertEquals(Map.of("environment",ENV,"service",BACKEND,"sha",SHA),v);
            return node(Map.of("serviceInstanceDeployV2",ID));
        });
        assertEquals(ID,client.dispatch(SHA));
        assertThrows(IllegalStateException.class,()->client.dispatch("main"));
    }
    @Test void workerDispatchTargetsOnlyExactSha(){
        var client=new ControlRailwayProduction(true,(q,v)->{
            assertEquals(Map.of("environment",ENV,"service",WORKER,"sha",SHA),v);
            return node(Map.of("serviceInstanceDeployV2",ID));
        });
        assertEquals(ID,client.dispatchWorker(SHA));
        assertThrows(IllegalStateException.class,()->client.dispatchWorker("main"));
    }
    @Test void pinnedTargetRejectsWorkerAutoDeployAndWrongBase(){
        var data=(com.fasterxml.jackson.databind.node.ObjectNode)node(Map.of("projectToken",Map.of("projectId",PROJECT,"environmentId",ENV),
                "backendAuto",Map.of("enabled",false),"workerAuto",Map.of("enabled",false)));
        var svc=data.putObject("serviceInstance");svc.put("environmentId",ENV).put("serviceId",BACKEND)
            .put("railwayConfigFile","/railway.json").put("dockerfilePath","Dockerfile.backend").put("healthcheckPath","/actuator/health")
            .putNull("rootDirectory").putNull("buildCommand").putNull("startCommand").putNull("cronSchedule").putNull("preDeployCommand");
        svc.putObject("source").put("repo","stefanVasilev17/media-os").putNull("image");
        svc.putObject("latestDeployment").put("status","SUCCESS");svc.set("activeDeployments",node(List.of(deployment("SUCCESS",SHA))));
        var client=new ControlRailwayProduction(true,(q,v)->data);
        assertEquals(ID,client.preflight(SHA).id());
        assertThrows(IllegalStateException.class,()->client.preflight("b".repeat(40)));
        String guard="sh -ec 'test \"${RAILWAY_GIT_COMMIT_SHA:-}\" = \""+SHA+"\" || exit 86; java -cp /app/release-preflight/classes:/app/release-preflight/postgresql.jar com.architecturalthinking.mediaos.control.Execution01ReleaseIdleCheck \""+SHA+"\"; echo MEDIAOS_EX01_BACKEND_PREDEPLOY_PASS'";
        svc.putArray("preDeployCommand").add(guard);
        assertEquals(ID,client.studioPreflight(SHA).id());
        assertThrows(IllegalStateException.class,()->client.preflight(SHA));
        assertThrows(IllegalStateException.class,()->client.studioPreflight("b".repeat(40)));
        svc.putArray("preDeployCommand").add(guard+"; echo unexpected");
        assertThrows(IllegalStateException.class,()->client.studioPreflight(SHA));
        svc.putArray("preDeployCommand").add(guard);
        data.putObject("workerAuto").put("enabled",true);
        assertThrows(IllegalStateException.class,()->client.studioPreflight(SHA));
        assertThrows(IllegalStateException.class,()->client.preflight(SHA));
    }
    @Test void verifiedHealthRequiresMatchingActiveCommitAndUnskippedEvent(){
        for(boolean skipped:List.of(true,false)){
            var client=new ControlRailwayProduction(true,(q,v)->{
                if(q.contains("ProductionDeploymentEvents"))return node(Map.of("deploymentEvents",events("HEALTHCHECK",Map.of("skipped",skipped))));
                if(q.contains("ProductionActive"))return node(Map.of("serviceInstance",Map.of("activeDeployments",List.of(deployment("SUCCESS",SHA)))));
                return node(Map.of("deployment",deployment("SUCCESS",SHA)));
            });
            assertEquals(skipped?"PENDING":"HEALTHY",client.result(ID,SHA).state());
            assertEquals("UNCERTAIN",client.result(ID,"b".repeat(40)).state());
        }
    }
    @Test void onlyConfirmedBuildFailureReadsLogsAndReducesThemToCoordinates(){
        for(String step:List.of("BUILD_IMAGE","HEALTHCHECK")){
            var client=new ControlRailwayProduction(true,(q,v)->{
                if(q.contains("ProductionDeploymentEvents"))return node(Map.of("deploymentEvents",events(step,Map.of("error","failure"))));
                if(q.contains("ProductionBuildLogs")){
                    assertEquals("BUILD_IMAGE",step);
                    return node(Map.of("buildLogs",List.of(Map.of("message","src/pages/control-extension/Fix.tsx(12,8): error TS2322: sensitive detail"),Map.of("message","src/pages/LocalAuthGate.tsx(2,3): error TS1005: outside scope"))));
                }
                return node(Map.of("deployment",deployment("FAILED",SHA)));
            });
            var result=client.result(ID,SHA);
            assertEquals("BUILD_IMAGE".equals(step)?new Result("BUILD_FAILED","frontend/src/pages/control-extension/Fix.tsx:12:8 TS2322"):new Result("DEPLOY_FAILED",null),result);
        }
    }
    @Test void correctionCannotExpandCandidateOrModifyUndiagnosedFiles(){
        String path="frontend/src/pages/control-extension/Fix.tsx", other="frontend/src/pages/control-extension/Other.tsx";
        var c=new ControlAutonomousPolicy.Change("frontend",path,"export {};",null);
        var keep=new ControlAutonomousPolicy.Change("frontend",other,"export {};",null);
        var prior=List.of(c,keep);
        String diagnostics=path+":1:1 TS1005";
        for(String edit:List.of(path,other,"Dockerfile.backend")){
            String patch=ControlAutonomousPolicy.json(Map.of("baseCommit",SHA,"files",List.of(Map.of("path",edit,"content","export const n = 1;"))));
            if(edit.equals(path))assertTrue(ControlAutonomousPolicy.applyCorrection(patch,SHA,prior,diagnostics,Map.of()).contains(keep));
            else assertThrows(IllegalArgumentException.class,()->ControlAutonomousPolicy.applyCorrection(patch,SHA,prior,diagnostics,Map.of()));
        }
    }
    @Test void workerDeploymentSuccessIsNotIsolatedRenderApproval(){
        var worker=new java.util.HashMap<>(deployment("SUCCESS",SHA));worker.put("serviceId",WORKER);
        var client=new ControlRailwayProduction(true,(q,v)->{
            if(q.contains("ProductionDeploymentEvents"))return node(Map.of("deploymentEvents",events("BUILD_IMAGE",Map.of())));
            if(q.contains("ProductionActive")){
                assertEquals(WORKER,v.get("service"));
                return node(Map.of("serviceInstance",Map.of("activeDeployments",List.of(worker))));
            }
            return node(Map.of("deployment",worker));
        });
        assertEquals(new Result("AWAITING_REVIEWED_CAPABILITY",null),client.workerResult(ID,SHA,List.of()));
        assertThrows(IllegalStateException.class,()->client.result(ID,SHA));
        assertEquals(new Result("UNCERTAIN",null),client.workerResult(ID,"b".repeat(40),List.of()));
    }
}
