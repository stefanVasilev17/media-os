package com.architecturalthinking.mediaos.control;

import com.architecturalthinking.mediaos.ai.UniversalAiGateway.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class ControlPackagePlanningResultTest {
    private Result result(String text,String finish,long tokens){
        return new Result("response",text,List.of(),new Usage(811,tokens),finish);
    }
    @Test void completeTextIsUnchanged(){
        var result=ControlPackagePlanningModelService.classify(result("Plan","stop",100));
        assertEquals("COMPLETE",result.state());
        assertEquals("Plan",result.message());
    }
    @Test void cappedTextIsDurablePartialNotCompletion(){
        var result=ControlPackagePlanningModelService.classify(result("Partial plan","length",1000));
        assertEquals("PARTIAL",result.state());
        assertTrue(result.message().contains("no automatic retry"));
        assertTrue(result.message().endsWith("Partial plan"));
    }
    @Test void unsupportedOrMalformedResponsesFailClosed(){
        for(var result:List.of(result("x","content_filter",20),result(" ","length",1000),
                result("x".repeat(12001),"stop",100),result("x","stop",1001),
                new Result("response","x",List.of(new ToolCall("id","write","{}")),new Usage(1,1),"stop"),
                new Result("response","x",List.of(),new Usage(1,10,0,1),"stop")))
            assertThrows(ResponseStatusException.class,()->ControlPackagePlanningModelService.classify(result));
    }
    @Test void uncertainExecutionHasExplicitConflictResponse(){
        var response=new ControlCenterController(null).packageExecutionUncertain();
        assertEquals(409,response.getStatusCode().value());
        assertEquals("UNCERTAIN",response.getBody().get("status"));
    }
    @Test
    @org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named="CI_POSTGRES_URL",matches="jdbc:postgresql://127\\.0\\.0\\.1:5432/media_os")
    void partialMigrationPreservesUncertainAndRejectsCrossScope() throws Exception {
        try(var c=java.sql.DriverManager.getConnection(System.getenv("CI_POSTGRES_URL"),"media_os","media_os")){
            c.setAutoCommit(false);
            try(var s=c.createStatement()){
                String schema="partial_"+java.util.UUID.randomUUID().toString().replace("-","");
                s.execute("CREATE SCHEMA "+schema+"; SET LOCAL search_path="+schema);
                s.execute("create table episode(id uuid primary key); create table episode_package_import(id uuid primary key)");
                var dir=java.nio.file.Path.of("src/main/resources/db/migration");
                for(String f:List.of("V41__ai_spend_controls.sql","V145__independent_control_center.sql",
                        "V152__ep0072_control_planning_scope.sql","V153__ep0072_control_planning_results.sql"))
                    s.execute(java.nio.file.Files.readString(dir.resolve(f)));
                String pkg="9dac04aa-6177-4a24-8f82-3b76d9242c68";
                s.execute("insert into episode_package_import values ('"+pkg+"')");
                String task="insert into ai_control_task(id,actor_id,domain,agent_key,instruction,state,intake_audit_id,package_id) values ";
                String old=java.util.UUID.randomUUID().toString(), partial=java.util.UUID.randomUUID().toString(), engineering=java.util.UUID.randomUUID().toString();
                String call=java.util.UUID.randomUUID().toString(), newCall=java.util.UUID.randomUUID().toString();
                s.execute(task+"('"+old+"','owner','PRODUCTION','director','synthetic','UNCERTAIN',gen_random_uuid(),'"+pkg+"'), ('"+partial+"','owner','PRODUCTION','director','synthetic','STARTED',gen_random_uuid(),'"+pkg+"'), ('"+engineering+"','owner','ENGINEERING','java','synthetic','QUEUED',gen_random_uuid(),null)");
                s.execute("insert into ai_call_ledger(id,agent_key,operation,status) values ('"+call+"','director','synthetic','FAILED'),('"+newCall+"','director','synthetic','STARTED')");
                s.execute("insert into ai_control_package_result(task_id,call_id,state) values ('"+old+"','"+call+"','UNCERTAIN'),('"+partial+"','"+newCall+"','STARTED')");
                s.execute(java.nio.file.Files.readString(dir.resolve("V154__ep0072_control_partial_result.sql")));
                s.execute("update ai_control_task set state='PARTIAL' where id='"+partial+"'");
                s.execute("update ai_control_package_result set state='PARTIAL',result_sha='"+"a".repeat(64)+"' where task_id='"+partial+"'");
                try(var r=s.executeQuery("select t.state,r.state,r.result_sha from ai_control_task t join ai_control_package_result r on r.task_id=t.id where t.id='"+old+"'")){
                    assertTrue(r.next());assertEquals("UNCERTAIN",r.getString(1));assertEquals("UNCERTAIN",r.getString(2));assertNull(r.getString(3));
                }
                for(String sql:List.of("update ai_control_task set state='PARTIAL' where id='"+engineering+"'",
                        "update ai_control_package_result set result_sha=null where task_id='"+partial+"'")){
                    var sp=c.setSavepoint();
                    var error=assertThrows(java.sql.SQLException.class,()->s.execute(sql));
                    assertEquals("23514",error.getSQLState());c.rollback(sp);
                }
            }finally{c.rollback();}
        }
    }
}
