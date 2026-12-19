package com.architecturalthinking.mediaos.ai;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.postgresql.ds.PGSimpleDataSource;
import java.nio.file.*;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static com.architecturalthinking.mediaos.ai.UniversalAiGateway.*;

class JdbcGatewayIntegrationTest {
    @Test @EnabledIfEnvironmentVariable(named="CI_POSTGRES_URL",matches="jdbc:postgresql://127\\.0\\.0\\.1:(?:55483/postgres|5432/media_os)")
    void additionalGrantPreservesUncertainHoldAndCannotBeReused() throws Exception {
        var ds=new PGSimpleDataSource();ds.setServerNames(new String[]{"127.0.0.1"});
        boolean standard=System.getenv("CI_POSTGRES_URL").endsWith(":5432/media_os");
        ds.setPortNumbers(new int[]{standard?5432:55483});ds.setDatabaseName(standard?"media_os":"postgres");ds.setUser("media_os");if(standard)ds.setPassword("media_os");
        String schema="gateway_"+UUID.randomUUID().toString().replace("-","");
        try(var c=ds.getConnection();var s=c.createStatement()){s.execute("CREATE SCHEMA "+schema);}
        ds.setCurrentSchema(schema);
        try {
            try(var c=ds.getConnection();var s=c.createStatement()){s.execute(Files.readString(Path.of("src/main/resources/db/migration/V141__independent_ai_gateway_budget.sql")));}
            var initial=new JdbcAiBudget(ds,true);initial.configureEngineeringTrial(310000);
            var prior=UUID.randomUUID();
            assertTrue(initial.reserve(prior,new Scope("owner","ENGINEERING","CONTROL_ENGINEERING",UUID.randomUUID().toString()),"deepseek",307200));
            initial.uncertain(prior);
            assertThrows(IllegalStateException.class,()->new JdbcAiBudget(ds,true,UUID.randomUUID()).configureEngineeringTrial(310000));
            var extra=new JdbcAiBudget(ds,true,prior);extra.configureEngineeringTrial(310000);
            var scope=new Scope("owner","ENGINEERING","CONTROL_ENGINEERING",UUID.randomUUID().toString());
            assertFalse(extra.reserve(UUID.randomUUID(),scope,"deepseek",310001));
            assertFalse(extra.reserve(UUID.randomUUID(),new Scope("owner","episode","task",UUID.randomUUID().toString()),"deepseek",1));
            var next=UUID.randomUUID();assertTrue(extra.reserve(next,scope,"deepseek",301200));extra.settle(next,1800);
            var reopened=new JdbcAiBudget(ds,true,prior);reopened.configureEngineeringTrial(310000);
            assertFalse(reopened.reserve(UUID.randomUUID(),new Scope("owner","ENGINEERING","CONTROL_ENGINEERING",UUID.randomUUID().toString()),"deepseek",1));
            var packageBudget=new JdbcAiBudget(ds,true,prior,1_000_000L);
            packageBudget.configureEngineeringTrial(310000);
            var pkg=new Scope("owner",com.architecturalthinking.mediaos.control.ControlPackagePlanningModelService.SCOPE,
                    com.architecturalthinking.mediaos.control.ControlPackagePlanningModelService.TASK,UUID.randomUUID().toString());
            assertFalse(packageBudget.reserve(UUID.randomUUID(),pkg,"deepseek",310001));
            assertFalse(packageBudget.reserve(UUID.randomUUID(),scope,"deepseek",1));
            assertFalse(packageBudget.reserve(UUID.randomUUID(),new Scope("owner","other-package",pkg.taskId(),"approval"),"deepseek",1));
            for(int j=0;j<3;j++){UUID hold=UUID.randomUUID();assertTrue(packageBudget.reserve(hold,new Scope(pkg.principalId(),pkg.episodeId(),pkg.taskId(),UUID.randomUUID().toString()),"deepseek",301200));packageBudget.uncertain(hold);}
            var packageReopened=new JdbcAiBudget(ds,true,prior,1_000_000L);
            assertFalse(packageReopened.reserve(UUID.randomUUID(),pkg,"deepseek",301200));
            assertFalse(reopened.reserve(UUID.randomUUID(),pkg,"deepseek",1));
            try(var c=ds.getConnection();var ps=c.prepareStatement("SELECT state,held_micros FROM ai_gateway_reservation WHERE id=?")) {
                ps.setObject(1,prior);try(var r=ps.executeQuery()){assertTrue(r.next());assertEquals("UNCERTAIN",r.getString(1));assertEquals(307200,r.getLong(2));}
            }
        } finally {
            ds.setCurrentSchema("public");try(var c=ds.getConnection();var s=c.createStatement()){s.execute("DROP SCHEMA "+schema+" CASCADE");}
        }
    }
    @Test @EnabledIfEnvironmentVariable(named="CI_POSTGRES_URL",matches="jdbc:postgresql://127\\.0\\.0\\.1:(?:55483/postgres|5432/media_os)")
    void engineeringTrialIsScopedDurableAndNeverRefilled() throws Exception {
        var ds=new PGSimpleDataSource();ds.setServerNames(new String[]{"127.0.0.1"});
        boolean standard=System.getenv("CI_POSTGRES_URL").endsWith(":5432/media_os");
        ds.setPortNumbers(new int[]{standard?5432:55483});ds.setDatabaseName(standard?"media_os":"postgres");ds.setUser("media_os");if(standard)ds.setPassword("media_os");
        String schema="gateway_"+UUID.randomUUID().toString().replace("-","");
        try(var c=ds.getConnection();var s=c.createStatement()){s.execute("CREATE SCHEMA "+schema);}
        ds.setCurrentSchema(schema);
        try {
            try(var c=ds.getConnection();var s=c.createStatement()){
                s.execute(Files.readString(Path.of("src/main/resources/db/migration/V141__independent_ai_gateway_budget.sql")));
            }
            var trial=new JdbcAiBudget(ds,true);
            trial.configureEngineeringTrial(310000);
            assertFalse(trial.reserve(UUID.randomUUID(),new Scope("owner","episode","task",UUID.randomUUID().toString()),"deepseek",307200));
            var id=UUID.randomUUID();
            assertTrue(trial.reserve(id,new Scope("owner","ENGINEERING","CONTROL_ENGINEERING",UUID.randomUUID().toString()),"deepseek",307200));
            trial.settle(id,1);
            var reopened=new JdbcAiBudget(ds,true);
            reopened.configureEngineeringTrial(310000);
            assertFalse(reopened.reserve(UUID.randomUUID(),new Scope("owner","ENGINEERING","CONTROL_ENGINEERING",UUID.randomUUID().toString()),"deepseek",307200));
            assertThrows(IllegalStateException.class,()->reopened.configureEngineeringTrial(320000));
        } finally {
            ds.setCurrentSchema("public");
            try(var c=ds.getConnection();var s=c.createStatement()){s.execute("DROP SCHEMA "+schema+" CASCADE");}
        }
    }
    @Test @EnabledIfEnvironmentVariable(named="CI_POSTGRES_URL",matches="jdbc:postgresql://127\\.0\\.0\\.1:(?:55483/postgres|5432/media_os)")
    void migrationDefaultsDenyAndApprovalCannotBeReused() throws Exception {
        var ds=new PGSimpleDataSource();ds.setServerNames(new String[]{"127.0.0.1"});boolean standard=System.getenv("CI_POSTGRES_URL").endsWith(":5432/media_os"); ds.setPortNumbers(new int[]{standard?5432:55483});
        ds.setDatabaseName(standard?"media_os":"postgres");ds.setUser("media_os");if(standard)ds.setPassword("media_os");
        String schema="gateway_"+UUID.randomUUID().toString().replace("-","");
        try(var c=ds.getConnection();var s=c.createStatement()){s.execute("CREATE SCHEMA "+schema);}
        ds.setCurrentSchema(schema);
        try {
            try(var c=ds.getConnection();var s=c.createStatement()){
                s.execute(Files.readString(Path.of("src/main/resources/db/migration/V141__independent_ai_gateway_budget.sql")));
            }
            var budget=new JdbcAiBudget(ds);
            var scope=new Scope("owner","episode","task",UUID.randomUUID().toString());
            assertFalse(budget.reserve(UUID.randomUUID(),scope,"deepseek",10));
            try(var c=ds.getConnection();var s=c.createStatement()){
                s.execute("INSERT INTO ai_gateway_budget_limit VALUES ('GLOBAL','*',100),('PROVIDER','deepseek',100),('TASK','episode/task',100)");
            }
            var id=UUID.randomUUID();assertTrue(budget.reserve(id,scope,"deepseek",10));
            budget.uncertain(id);
            assertThrows(IllegalStateException.class,()->budget.reserve(UUID.randomUUID(),scope,"deepseek",10));
            try(var c=ds.getConnection();var s=c.createStatement();var r=s.executeQuery("SELECT state,held_micros FROM ai_gateway_reservation")){
                assertTrue(r.next());assertEquals("UNCERTAIN",r.getString(1));assertEquals(10,r.getLong(2));assertFalse(r.next());
            }
        } finally {
            ds.setCurrentSchema("public");
            try(var c=ds.getConnection();var s=c.createStatement()){s.execute("DROP SCHEMA "+schema+" CASCADE");}
        }
    }
    @Test @EnabledIfEnvironmentVariable(named="CI_POSTGRES_URL",matches="jdbc:postgresql://127\\.0\\.0\\.1:(?:55483/postgres|5432/media_os)")
    void signedReconciliationAndDurableReplayRequireScopedSingleUseApproval() throws Exception {
        var ds=new PGSimpleDataSource();ds.setServerNames(new String[]{"127.0.0.1"});
        boolean standard=System.getenv("CI_POSTGRES_URL").endsWith(":5432/media_os");
        ds.setPortNumbers(new int[]{standard?5432:55483});ds.setDatabaseName(standard?"media_os":"postgres");ds.setUser("media_os");if(standard)ds.setPassword("media_os");
        String schema="gateway_"+UUID.randomUUID().toString().replace("-","");
        try(var c=ds.getConnection();var s=c.createStatement()){s.execute("CREATE SCHEMA "+schema);}
        ds.setCurrentSchema(schema);
        var context=org.springframework.security.core.context.SecurityContextHolder.getContext();
        var jwt=org.springframework.security.oauth2.jwt.Jwt.withTokenValue("synthetic").header("alg","none").issuer("https://example.test").subject("director").build();
        context.setAuthentication(new org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken(jwt,
            java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_DIRECTOR"))));
        try {
            try(var c=ds.getConnection();var s=c.createStatement()){
                for(String f:java.util.List.of("V43__one_time_preview_authorizations.sql","V96__ai_preview_actor_binding.sql","V141__independent_ai_gateway_budget.sql","V142__ai_gateway_tool_replay.sql"))
                    s.execute(Files.readString(Path.of("src/main/resources/db/migration",f)));
                s.execute("INSERT INTO ai_gateway_budget_limit VALUES ('GLOBAL','*',100),('PROVIDER','deepseek',100),('TASK','episode/task',100)");
            }
            var actor=com.architecturalthinking.mediaos.system.DirectorIdentity.requireDirector().auditName();
            var scope=new Scope(actor,"episode","task",UUID.randomUUID().toString());
            var budget=new JdbcAiBudget(ds);UUID id=UUID.randomUUID();
            assertTrue(budget.reserve(id,scope,"deepseek",10));budget.uncertain(id);
            var pair=java.security.KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
            var time=java.time.Instant.now();var receipt=new SignedBillingEvidence.Receipt(id,"invoice",4,time,"");
            var signature=java.security.Signature.getInstance("Ed25519");signature.initSign(pair.getPrivate());
            signature.update(SignedBillingEvidence.canonical(receipt));
            receipt=new SignedBillingEvidence.Receipt(id,"invoice",4,time,java.util.Base64.getEncoder().encodeToString(signature.sign()));
            new SignedBillingEvidence(pair.getPublic(),java.time.Clock.systemUTC()).reconcile(budget,receipt);
            var jdbc=org.springframework.jdbc.core.simple.JdbcClient.create(ds);
            assertEquals(4L,jdbc.sql("select held_micros from ai_gateway_reservation where id=:id").param("id",id).query(Long.class).single());
            var previews=new com.architecturalthinking.mediaos.system.PreviewAuthorizationService(jdbc);
            var tx=new org.springframework.transaction.support.TransactionTemplate(new org.springframework.jdbc.datasource.DataSourceTransactionManager(ds));
            var service=new DurableToolReplay(jdbc,new com.fasterxml.jackson.databind.ObjectMapper(),previews);
            var assistant=new Result("synthetic","",java.util.List.of(new ToolCall("call","read","{}")),new Usage(1,1),"tool_calls","preserved");
            var spec=new Tool("read","read only",java.util.Map.of("type","object","properties",java.util.Map.of(),"required",java.util.List.of(),"additionalProperties",false));
            tx.executeWithoutResult(status->service.stage(id,scope,assistant,java.util.List.of(spec),java.util.List.of(new ToolReplay.ToolResult("call","server result"))));
            assertThrows(IllegalStateException.class,()->service.preview(id,"other","task"));
            // Recreate service to verify recovery from durable journal rather than process memory.
            var reopened=new DurableToolReplay(jdbc,new com.fasterxml.jackson.databind.ObjectMapper(),previews);
            var token=tx.execute(status->reopened.preview(id,"episode","task")).token().toString();
            assertThrows(org.springframework.web.server.ResponseStatusException.class,()->tx.execute(status->reopened.claim(id,"episode","task",UUID.randomUUID().toString())));
            String payload=tx.execute(status->reopened.claim(id,"episode","task",token));
            assertTrue(payload.contains("preserved"));assertTrue(payload.contains("server result"));
            assertThrows(IllegalStateException.class,()->reopened.claim(id,"episode","task",token));
        } finally {
            org.springframework.security.core.context.SecurityContextHolder.clearContext();
            ds.setCurrentSchema("public");
            try(var c=ds.getConnection();var s=c.createStatement()){s.execute("DROP SCHEMA "+schema+" CASCADE");}
        }
    }
}
