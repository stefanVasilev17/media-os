package com.architecturalthinking.mediaos.ai;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.postgresql.ds.PGSimpleDataSource;
import java.nio.file.*;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static com.architecturalthinking.mediaos.ai.UniversalAiGateway.*;

class EngineeringDailyPolicyTest {
    @Test void choosesBoundedModelAndOutput() {
        var small=EngineeringDailyPolicy.select("short","");
        assertEquals("deepseek-flash",small.model());
        assertEquals(4096,small.output());
        assertEquals(304916,small.cap());
        var medium=EngineeringDailyPolicy.select("a".repeat(10000),"");
        assertEquals(12288,medium.output());
        assertEquals(314746,medium.cap());
        var large=EngineeringDailyPolicy.select("a".repeat(25000),"");
        assertEquals("deepseek-v4-pro",large.model());
        assertEquals(24576,large.output());
        assertEquals(1417321,large.cap());
        assertEquals("deepseek-v4-pro",EngineeringDailyPolicy.select("short","MODEL: PRO").model());
        assertThrows(IllegalArgumentException.class,()->EngineeringDailyPolicy.select("a".repeat(96001),""));
        assertFalse(EngineeringDailyPolicy.fileFits("é".repeat(12001)));
    }
    @Test void sceneProductionUsesFlashEvenWithFullContextAndAllowsExplicitPro(){
        for(int size:new int[]{1,6001,24001,96000}){
            var selected=EngineeringDailyPolicy.selectScene("a".repeat(size),"Rebuild the entire scene");
            assertEquals(EngineeringDailyPolicy.FLASH,selected.model());
            assertEquals(EngineeringDailyPolicy.FLASH_ROUTE,selected.route());
            assertEquals(EngineeringDailyPolicy.cap(EngineeringDailyPolicy.FLASH,selected.output()),selected.cap());
        }
        var large=EngineeringDailyPolicy.selectScene("a".repeat(96000),"Independent review");
        assertEquals(24576,large.output());
        assertEquals(329492,large.cap());
        assertEquals(EngineeringDailyPolicy.PRO,EngineeringDailyPolicy.selectScene("short","MODEL: PRO").model());
        assertEquals(EngineeringDailyPolicy.FLASH,EngineeringDailyPolicy.selectScene("MODEL: PRO","Review scene").model());
        assertThrows(IllegalArgumentException.class,()->EngineeringDailyPolicy.selectScene("a".repeat(96001),""));
    }
    private Scope engineering(){return new Scope("owner","ENGINEERING","CONTROL_ENGINEERING",UUID.randomUUID().toString());}
    @Test @EnabledIfEnvironmentVariable(named="CI_POSTGRES_URL",matches="jdbc:postgresql://127\\.0\\.0\\.1:55483/postgres")
    void dailyBudgetIsUncappedButSeparateDurableAndRateLimited() throws Exception {
        var ds=new PGSimpleDataSource();ds.setServerNames(new String[]{"127.0.0.1"});ds.setPortNumbers(new int[]{55483});ds.setDatabaseName("postgres");ds.setUser("media_os");
        String schema="daily_"+UUID.randomUUID().toString().replace("-","");
        try(var c=ds.getConnection();var s=c.createStatement()){s.execute("CREATE SCHEMA "+schema);}
        ds.setCurrentSchema(schema);
        try {
            try(var c=ds.getConnection();var s=c.createStatement()){s.execute(Files.readString(Path.of("src/main/resources/db/migration/V141__independent_ai_gateway_budget.sql")));}
            var initial=new JdbcAiBudget(ds,true);initial.configureEngineeringTrial(310000);var prior=UUID.randomUUID();
            assertTrue(initial.reserve(prior,engineering(),"deepseek",307200));initial.uncertain(prior);
            var daily=new JdbcAiBudget(ds,true,prior,1000000,true);daily.configureEngineeringTrial(310000);
            var id=UUID.randomUUID();var scope=engineering();
            assertTrue(daily.reserve(id,scope,"deepseek",1400000));
            assertFalse(daily.reserve(UUID.randomUUID(),engineering(),"deepseek",500000));
            daily.settle(id,500000);
            assertFalse(daily.reserve(UUID.randomUUID(),scope,"deepseek",500000));
            assertFalse(daily.reserve(id,engineering(),"deepseek",500000));
            for(int i=0;i<4;i++){var next=UUID.randomUUID();assertTrue(daily.reserve(next,engineering(),"deepseek",1400000));daily.settle(next,500000);}
            assertFalse(daily.reserve(UUID.randomUUID(),engineering(),"deepseek",500000));
            var pkg=new Scope("owner",com.architecturalthinking.mediaos.control.ControlPackagePlanningModelService.SCOPE,com.architecturalthinking.mediaos.control.ControlPackagePlanningModelService.TASK,UUID.randomUUID().toString());
            assertFalse(daily.reserve(UUID.randomUUID(),pkg,"deepseek",310001));
            for(int i=0;i<3;i++){var next=UUID.randomUUID();assertTrue(daily.reserve(next,new Scope("owner",pkg.episodeId(),pkg.taskId(),UUID.randomUUID().toString()),"deepseek",300000));daily.uncertain(next);}
            assertFalse(daily.reserve(UUID.randomUUID(),pkg,"deepseek",300000));
            assertFalse(daily.reserve(UUID.randomUUID(),new Scope("owner","episode","task","x"),"deepseek",1));
            var reopened=new JdbcAiBudget(ds,true,prior,1000000,true);reopened.configureEngineeringTrial(310000);
            assertFalse(reopened.reserve(UUID.randomUUID(),engineering(),"deepseek",500000));
            try(var c=ds.getConnection();var ps=c.prepareStatement("SELECT state,held_micros FROM ai_gateway_reservation WHERE id=?")){ps.setObject(1,prior);try(var r=ps.executeQuery()){assertTrue(r.next());assertEquals("UNCERTAIN",r.getString(1));assertEquals(307200,r.getLong(2));}}
        } finally {ds.setCurrentSchema("public");try(var c=ds.getConnection();var s=c.createStatement()){s.execute("DROP SCHEMA "+schema+" CASCADE");}}
    }
}
