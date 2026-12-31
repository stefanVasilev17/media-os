package com.architecturalthinking.mediaos.control;

import com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.dao.DataAccessException;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

/** Runs inside the existing rollback-only first-pass PostgreSQL fixture. No providers or production calls. */
public final class UniversalSceneSavedRecoveryChecks {
    private UniversalSceneSavedRecoveryChecks(){}
    public static void verify(JdbcClient jdbc,TransactionTemplate nested,UUID seed,UUID stream,UUID selected,String actor){
        verifyStudioAnswer(jdbc,nested,seed,stream,selected,actor);
        verifyScopedStudio(jdbc,nested,seed,stream,selected,actor,false);
        verifyScopedStudio(jdbc,nested,seed,stream,selected,actor,true);
        verifyMode(jdbc,nested,seed,stream,selected,actor,false);
        verifyMode(jdbc,nested,seed,stream,selected,actor,true);
    }
    /** Exercise the actual answer persistence and settled-context retrieval against disposable PostgreSQL. */
    private static void verifyStudioAnswer(JdbcClient jdbc,TransactionTemplate nested,UUID seed,UUID stream,UUID selected,String actor){
        nested.executeWithoutResult(tx->{
            tx.setRollbackOnly();
            var store=new UniversalSceneVersionStore(jdbc,nested.getTransactionManager());
            UUID run=UUID.randomUUID(),revision=UUID.randomUUID(),auditId=audit(jdbc,actor);
            long cap=EngineeringDailyPolicy.cap(EngineeringDailyPolicy.FLASH,4096);
            String request="Which objects are in this scene?",answer="The fixture is an initial empty graph.";
            String response=UniversalSceneResponseCompiler.compileStudioScene(ControlAutonomousPolicy.json(java.util.Map.of("answer",answer)));
            jdbc.sql("""
                insert into ai_engineering_run(id,actor_id,audit_id,approval_id,instruction,base_commit,max_calls,max_micros,
                    used_calls,committed_micros,state,phase,expires_at)
                values(:id,:actor,:audit,gen_random_uuid(),:instruction,repeat('a',40),3,950000,1,:cap,
                    'RUNNING','UNIVERSAL_SCENE_EDIT',now()+interval '30 minutes')
                """).param("id",run).param("actor",actor).param("audit",auditId)
                .param("instruction",StudioAgent.PREFIX+request).param("cap",cap).update();
            cloneRevision(jdbc,seed,revision,run);
            jdbc.sql("""
                insert into universal_scene_edit_grant(run_id,source_revision_id,stream_id,selected_version)
                values(:run,:revision,:stream,:selected)
                """).param("run",run).param("revision",revision).param("stream",stream).param("selected",selected).update();
            UUID call=step(jdbc,run,1,"universal_scene_edit",response,cap);
            assertThrows(IllegalArgumentException.class,()->nested.executeWithoutResult(t->
                store.completeStudioAnswer(revision,run,actor,selected,response)));
            settle(jdbc,call,actor,cap);
            assertThrows(IllegalArgumentException.class,()->nested.executeWithoutResult(t->
                store.completeStudioAnswer(revision,run,"wrong-owner",selected,response)));
            assertThrows(IllegalArgumentException.class,()->nested.executeWithoutResult(t->
                store.completeStudioAnswer(revision,run,actor,UUID.randomUUID(),response)));
            assertThrows(IllegalArgumentException.class,()->nested.executeWithoutResult(t->
                store.completeStudioAnswer(revision,run,actor,selected,"{\"answer\":\"different\"}")));
            store.completeStudioAnswer(revision,run,actor,selected,response);
            assertEquals("STUDIO_SCENE_ANSWER",jdbc.sql("select phase from ai_engineering_run where id=:run")
                .param("run",run).query(String.class).single());
            assertEquals("READY",jdbc.sql("select state from ai_engineering_run where id=:run").param("run",run).query(String.class).single());
            assertEquals(selected,head(jdbc,stream));assertEquals(1,countSteps(jdbc,run));
            assertEquals(0,jdbc.sql("select count(*) from universal_scene_version where run_id=:run").param("run",run).query(Integer.class).single());
            assertEquals(0,eligible(jdbc,run,actor));
            assertEquals(java.util.List.of(java.util.Map.of("request",request,"answer",answer)),
                store.studioConversation(selected,actor,UUID.randomUUID()));
            assertTrue(store.studioConversation(selected,"wrong-owner",UUID.randomUUID()).isEmpty());
            assertTrue(store.studioConversation(UUID.randomUUID(),actor,UUID.randomUUID()).isEmpty());
            assertTrue(store.studioConversation(selected,actor,run).isEmpty());
            jdbc.sql("update ai_engineering_run set summary='tampered' where id=:run").param("run",run).update();
            assertTrue(store.studioConversation(selected,actor,UUID.randomUUID()).isEmpty());
            assertEquals(selected,head(jdbc,stream));
        });
    }
    private static void verifyScopedStudio(JdbcClient jdbc,TransactionTemplate nested,UUID seed,UUID stream,UUID selected,String actor,boolean answerOnly){
        nested.executeWithoutResult(tx->{
            tx.setRollbackOnly();
            var store=new UniversalSceneVersionStore(jdbc,nested.getTransactionManager());
            UUID run=UUID.randomUUID(),revision=UUID.randomUUID(),auditId=audit(jdbc,actor);
            long cap=EngineeringDailyPolicy.cap(EngineeringDailyPolicy.FLASH,EngineeringDailyPolicy.MAX_OUTPUT);
            // The first-pass renderer gate checks a live capability for the exact root.
            // Match the existing rollback-only recovery fixture, not a production worker.
            jdbc.sql("""
                insert into episode_factory_worker_capability(worker_id,source_commit,bundled_scenes,build_checked,
                    reviewed_release_protocol,reviewed_baseline,universal_scene_build_checked)
                values(:worker,repeat('a',40),'[]'::jsonb,true,true,true,true)
                """).param("worker","scoped-studio-fixture-"+run).update();
            String request=answerOnly?"Describe the scene":"Add a blue card";
            jdbc.sql("""
                insert into ai_engineering_run(id,actor_id,audit_id,approval_id,instruction,base_commit,max_calls,max_micros,
                    used_calls,committed_micros,state,phase,expires_at)
                values(:id,:actor,:audit,gen_random_uuid(),:instruction,repeat('a',40),3,:maximum,1,:cap,
                    'RUNNING','STUDIO_SCENE_CONTEXT',now()+interval '30 minutes')
                """).param("id",run).param("actor",actor).param("audit",auditId)
                .param("instruction",StudioAgent.SCENE_TOOLS_PREFIX+request).param("maximum",3*cap).param("cap",cap).update();
            cloneRevision(jdbc,seed,revision,run);
            jdbc.sql("""
                insert into universal_scene_edit_grant(run_id,source_revision_id,stream_id,selected_version)
                values(:run,:revision,:stream,:selected)
                """).param("run",run).param("revision",revision).param("stream",stream).param("selected",selected).update();
            String result="{\"state\":\"RUNNING\"}";
            String receipt=ControlAutonomousPolicy.json(java.util.Map.of("finishReason","tool_calls","tools",java.util.List.of(
                java.util.Map.of("tool","task_status","id","context-1","result",result,"outputSha256",ControlFixture.sha(result)))));
            UUID context=step(jdbc,run,1,"studio_scene_context",receipt,cap);
            assertFalse(store.studioContextSettled(run));
            settle(jdbc,context,actor,cap);
            assertTrue(store.studioContextSettled(run));
            nested.executeWithoutResult(t->{
                t.setRollbackOnly();
                String tampered=receipt.replace("RUNNING","READY");
                jdbc.sql("update ai_engineering_step set result_json=:body,result_sha=:sha where run_id=:run and seq=1")
                    .param("run",run).param("body",tampered).param("sha",ControlFixture.sha(tampered)).update();
                assertFalse(store.studioContextSettled(run));
            });
            String response=answerOnly?"{\"answer\":\"The scene is empty.\"}":
                "{\"baseVersion\":\""+selected+"\",\"edits\":[{\"operation\":\"add\",\"target\":\"card\",\"node\":{\"id\":\"card\",\"kind\":\"container\",\"properties\":{\"x\":200,\"y\":100,\"width\":300,\"height\":120,\"color\":\"#132842\"}}}]}";
            response=UniversalSceneResponseCompiler.compileStudioScene(response);
            jdbc.sql("update ai_engineering_run set phase='UNIVERSAL_SCENE_EDIT',used_calls=2,committed_micros=:cap where id=:run")
                .param("run",run).param("cap",2*cap).update();
            UUID generation=UUID.randomUUID();
            jdbc.sql("""
                insert into ai_engineering_step(run_id,seq,role,call_id,max_micros,state)
                values(:run,2,'universal_scene_edit',:call,:cap,'STARTED')
                """).param("run",run).param("call",generation).param("cap",cap).update();
            settle(jdbc,generation,actor,cap,true);
            UniversalSceneProviderEvidence.persist(jdbc,run,2,generation,response,!answerOnly);
            jdbc.sql("update ai_engineering_step set state='COMPLETE',result_json=:json,result_sha=:sha where run_id=:run and seq=2")
                .param("run",run).param("json",response).param("sha",ControlFixture.sha(response)).update();
            jdbc.sql("update ai_call_ledger set status='SUCCEEDED',completed_at=now() where id=:call").param("call",generation).update();
            assertEquals(selected,head(jdbc,stream));
            if(answerOnly){
                store.completeStudioAnswer(revision,run,actor,selected,response);
                assertEquals(selected,head(jdbc,stream));assertEquals(2,countSteps(jdbc,run));
                assertEquals(java.util.List.of(java.util.Map.of("request",request,"answer","The scene is empty.")),
                    store.studioConversation(selected,actor,UUID.randomUUID()));
                assertEquals(0,eligible(jdbc,run,actor));
                return;
            }
            var candidate=store.stage(revision,run,actor,selected,response,UniversalSceneAssetCatalog::approved);
            assertEquals(selected,head(jdbc,stream));
            Runnable promote=()->jdbc.sql("update universal_scene_stream set head_version=:next where id=:stream")
                .param("next",candidate.id()).param("stream",stream).update();
            assertThrows(DataAccessException.class,()->nested.executeWithoutResult(t->promote.run()));
            String review="{\"approved\":true,\"summary\":\"Independent fixture review\"}";
            jdbc.sql("update ai_engineering_run set used_calls=3,committed_micros=:cap where id=:run").param("run",run).param("cap",3*cap).update();
            UUID reviewCall=step(jdbc,run,3,"review",review,cap);
            nested.executeWithoutResult(t->{
                t.setRollbackOnly();markReviewed(jdbc,run,candidate.digest());
                assertThrows(DataAccessException.class,()->nested.executeWithoutResult(t2->promote.run()));
            });
            settle(jdbc,reviewCall,actor,cap);
            store.recordReview(revision,run,actor,selected,candidate.id(),review,UniversalSceneAssetCatalog::approved);
            store.promote(revision,run,actor,selected,candidate.id(),UniversalSceneAssetCatalog::approved);
            assertEquals(candidate.id(),head(jdbc,stream));assertEquals(3,countSteps(jdbc,run));
            assertEquals(1,jdbc.sql("select count(*) from universal_scene_first_pass_reviewed_head where run_id=:run").param("run",run).query(Integer.class).single());
            assertEquals(0,eligible(jdbc,run,actor));
        });
    }
    private static void verifyMode(JdbcClient jdbc,TransactionTemplate nested,UUID seed,UUID stream,UUID selected,String actor,boolean rawEvidence){
        nested.executeWithoutResult(tx->{
            tx.setRollbackOnly();
            var store=new UniversalSceneVersionStore(jdbc,nested.getTransactionManager());
            UUID old=UUID.randomUUID(),origin=UUID.randomUUID(),next=UUID.randomUUID(),revision=UUID.randomUUID();
            UUID originalAudit=audit(jdbc,actor),freshAudit=audit(jdbc,actor);
            String root="a".repeat(40),instruction="Create a fixture scene";
            long cap=EngineeringDailyPolicy.cap(EngineeringDailyPolicy.FLASH,4096);
            jdbc.sql("""
                insert into episode_factory_worker_capability(worker_id,source_commit,bundled_scenes,build_checked,
                    reviewed_release_protocol,reviewed_baseline,universal_scene_build_checked)
                values(:worker,:root,'[]'::jsonb,true,true,true,true)
                """).param("worker","saved-recovery-fixture-"+old).param("root",root).update();
            jdbc.sql("""
                insert into ai_engineering_run(id,actor_id,audit_id,approval_id,instruction,base_commit,max_calls,max_micros,
                    used_calls,committed_micros,state,phase,summary,expires_at)
                values(:id,:actor,:audit,gen_random_uuid(),:instruction,:root,3,1000000,1,:cap,
                    :state,'UNIVERSAL_SCENE_EDIT',:summary,now()+interval '30 minutes')
                """).param("id",old).param("actor",actor).param("audit",originalAudit).param("instruction",instruction)
                .param("root",root).param("cap",cap).param("state",rawEvidence?"RUNNING":"BLOCKED")
                .param("summary",rawEvidence?null:UniversalScenePatchDiagnostics.ORIGINAL_SUMMARY,java.sql.Types.VARCHAR).update();
            cloneRevision(jdbc,seed,origin,old);
            jdbc.sql("""
                insert into universal_scene_edit_grant(run_id,source_revision_id,stream_id,selected_version)
                values(:run,:revision,:stream,:selected)
                """).param("run",old).param("revision",origin).param("stream",stream).param("selected",selected).update();
            String patch="""
                {"baseVersion":"%s","edits":[{"operation":"add","target":"card",
                  "node":{"id":"card","kind":"container","properties":{"x":200,"y":100,"width":300,"height":120,
                    "color":"#132842","secondayColor":"#24A6EF"}}},
                  {"operation":"add","target":"fade","node":{"id":"fade","kind":"animation","properties":{
                    "target":"card","property":"opacity","cue":"beat-1","keyframes":[
                      {"frame":0,"value":0},{"frame":10,"value":0.5},{"frame":20,"value":1}]}}}]}
                """.formatted(selected);
            String originalGraph=jdbc.sql("select graph_json from universal_scene_version where id=:id")
                .param("id",selected).query(String.class).single();
            UUID generationCall;
            String saved;
            if(rawEvidence){
                // Simulate a previously rejected response whose structure the current compiler
                // can now decode. No historical run or real provider is used by this fixture.
                generationCall=UUID.randomUUID();
                var canonical=ControlAutonomousPolicy.parse(patch.replace("\"frame\":0","\"frame\":1"));
                saved=ControlAutonomousPolicy.json(java.util.Map.of("baseVersion",selected.toString(),
                    "edits",ControlAutonomousPolicy.json(canonical.get("edits"))));
                jdbc.sql("""
                    insert into ai_engineering_step(run_id,seq,role,call_id,max_micros,state)
                    values(:run,1,'universal_scene_edit',:call,:cap,'STARTED')
                    """).param("run",old).param("call",generationCall).param("cap",cap).update();
                assertThrows(DataAccessException.class,()->nested.executeWithoutResult(t->
                    UniversalSceneProviderEvidence.persist(jdbc,old,1,generationCall,saved,true)));
                nested.executeWithoutResult(t->{
                    t.setRollbackOnly();
                    settle(jdbc,generationCall,"wrong-owner",cap,true);
                    assertThrows(DataAccessException.class,()->nested.executeWithoutResult(t2->
                        UniversalSceneProviderEvidence.persist(jdbc,old,1,generationCall,saved,true)));
                });
                settle(jdbc,generationCall,actor,cap,true);
                nested.executeWithoutResult(t->{
                    t.setRollbackOnly();
                    UniversalSceneProviderEvidence.persist(jdbc,old,1,generationCall,"{\"edits\":[",true);
                    rejectRaw(jdbc,old,generationCall);
                    assertEquals(1,eligible(jdbc,old,actor)); // evidence only, not a render grant
                    assertEquals("COMPILER_INCOMPLETE_JSON",UniversalScenePatchDiagnostics.diagnose(jdbc,old,actor));
                    // The store joins the current REQUIRED transaction. Isolate its
                    // expected rejection with a savepoint so rollback cannot poison the fixture.
                    var rejected=assertThrows(UniversalSceneVersionStore.RecoveryRejected.class,()->
                        nested.execute(t2->store.recoveryDraft(old,next,selected,actor,UniversalSceneAssetCatalog::approved)));
                    assertEquals("COMPILER_INCOMPLETE_JSON",rejected.code());
                    assertEquals(selected,head(jdbc,stream));
                });
                nested.executeWithoutResult(t->{
                    t.setRollbackOnly();
                    UniversalSceneProviderEvidence.persist(jdbc,old,1,generationCall,saved,false);
                    rejectRaw(jdbc,old,generationCall);
                    assertEquals(0,eligible(jdbc,old,actor)); // incomplete provider completion cannot recover
                });
                UniversalSceneProviderEvidence.persist(jdbc,old,1,generationCall,saved,true);
                assertEquals(0,eligible(jdbc,old,actor)); // still STARTED; no rejected settled evidence view
                assertThrows(DataAccessException.class,()->nested.executeWithoutResult(t->
                    UniversalSceneProviderEvidence.persist(jdbc,old,1,generationCall,saved,true)));
                assertThrows(DataAccessException.class,()->nested.executeWithoutResult(t->
                    jdbc.sql("update universal_scene_provider_evidence set response_text='rewritten' where run_id=:run")
                        .param("run",old).update()));
                assertThrows(DataAccessException.class,()->nested.executeWithoutResult(t->
                    jdbc.sql("delete from universal_scene_provider_evidence where run_id=:run").param("run",old).update()));
                rejectRaw(jdbc,old,generationCall);
                verifySettledIncidentClassification(jdbc,nested,old,generationCall);
                assertEquals(saved,jdbc.sql("select response_text from universal_scene_provider_evidence where run_id=:run")
                    .param("run",old).query(String.class).single());
                assertEquals(0,jdbc.sql("select count(*) from ai_engineering_step where run_id=:run and result_json is not null")
                    .param("run",old).query(Integer.class).single());
            }else{
                generationCall=step(jdbc,old,1,"universal_scene_edit",patch,cap);
                saved=patch;
                assertEquals(0,eligible(jdbc,old,actor)); // completed JSON alone is not financial evidence
                settle(jdbc,generationCall,actor,cap);
            }
            assertEquals(1,eligible(jdbc,old,actor));
            assertEquals(0,eligible(jdbc,old,"another-director"));
            assertEquals("CORE_SCHEMA_VALID_NOW",UniversalScenePatchDiagnostics.diagnose(jdbc,old,actor));
            var draft=store.recoveryDraft(old,next,selected,actor,UniversalSceneAssetCatalog::approved);
            assertEquals("#24A6EF",draft.candidate().nodes().getFirst().properties().get("secondaryColor"));
            if(rawEvidence){
                assertTrue(draft.cueRepairs().isEmpty());
                assertEquals(java.util.List.of("$.edits"),draft.transportRepairs());
                var unauthorized=assertThrows(UniversalSceneVersionStore.RecoveryRejected.class,()->
                    nested.execute(t->store.recoveryDraft(old,next,selected,"another-director",UniversalSceneAssetCatalog::approved)));
                assertEquals("SETTLED_EVIDENCE",unauthorized.code());
                assertEquals(selected,head(jdbc,stream));
            }else{
                assertEquals(1,draft.cueRepairs().size());
                assertEquals(java.util.List.of(0,10,20),draft.cueRepairs().getFirst().before());
                assertEquals(java.util.List.of(1,10,20),draft.cueRepairs().getFirst().after());
            }
            assertEquals(draft,store.recoveryDraft(old,next,selected,actor,UniversalSceneAssetCatalog::approved));
            assertEquals(UniversalSceneGraphJson.digest(saved),draft.patchDigest());
            assertEquals(selected,head(jdbc,stream));
            String prompt="independent fixture review";
            jdbc.sql("""
                insert into ai_engineering_run(id,actor_id,audit_id,approval_id,instruction,base_commit,max_calls,max_micros,
                    expires_at,recovery_source_run,recovery_source_commit,universal_recovery)
                values(:id,:actor,:audit,gen_random_uuid(),:instruction,:root,1,:cap,now()+interval '30 minutes',:old,:root,true)
                """).param("id",next).param("actor",actor).param("audit",freshAudit).param("instruction",instruction)
                .param("root",root).param("cap",cap).param("old",old).update();
            cloneRevision(jdbc,origin,revision,next);
            store.bindGrant(revision,next,actor,selected);
            jdbc.sql("""
                insert into universal_scene_recovery_grant(run_id,source_run,stream_id,selected_version,original_graph_sha,
                    patch_sha,candidate_sha,review_prompt_sha,model,output_tokens,max_micros)
                values(:run,:old,:stream,:selected,:original,:patch,:candidate,:prompt,'deepseek-flash',4096,:cap)
                """).param("run",next).param("old",old).param("stream",stream).param("selected",selected)
                .param("original",draft.originalDigest()).param("patch",draft.patchDigest()).param("candidate",draft.digest())
                .param("prompt",ControlFixture.sha(prompt)).param("cap",cap).update();
            assertThrows(DataAccessException.class,()->nested.executeWithoutResult(t->
                jdbc.sql("update universal_scene_recovery_grant set patch_sha=repeat('0',64) where run_id=:run")
                    .param("run",next).update()));
            assertThrows(DataAccessException.class,()->nested.executeWithoutResult(t->
                jdbc.sql("""
                    insert into ai_engineering_run(id,actor_id,audit_id,approval_id,instruction,base_commit,max_calls,max_micros,
                        expires_at,recovery_source_run,recovery_source_commit,universal_recovery)
                    values(gen_random_uuid(),:actor,:audit,gen_random_uuid(),:instruction,:root,1,:cap,
                        now()+interval '30 minutes',:old,:root,true)
                    """).param("actor",actor).param("audit",freshAudit).param("instruction",instruction)
                    .param("root",root).param("cap",cap).param("old",old).update()));
            jdbc.sql("update ai_engineering_run set state='RUNNING',phase='DISCOVERY' where id=:run").param("run",next).update();
            var candidate=store.stageSavedRecovery(revision,next,actor,draft,UniversalSceneAssetCatalog::approved);
            assertEquals(next,candidate.id());assertEquals(draft.digest(),candidate.digest());
            assertEquals(selected,head(jdbc,stream));assertEquals(0,countSteps(jdbc,next));
            store.verifyRecoveryDispatch(next,actor,store.recoveryGrant(next,actor));
            Runnable promote=()->jdbc.sql("update universal_scene_stream set head_version=:next where id=:stream")
                .param("next",next).param("stream",stream).update();
            assertThrows(DataAccessException.class,()->nested.executeWithoutResult(t->promote.run()));
            // Even a forged reviewed state cannot promote a rejected or unsettled receipt.
            nested.executeWithoutResult(t->{
                t.setRollbackOnly();
                String rejected="{\"approved\":false,\"summary\":\"not approved\"}";
                setReviewDebit(jdbc,next,cap);
                UUID review=step(jdbc,next,1,"review",rejected,cap);settle(jdbc,review,actor,cap);
                markReviewed(jdbc,next,draft.digest());
                assertFalse(reviewed(jdbc,next));
                assertThrows(DataAccessException.class,()->nested.executeWithoutResult(t2->promote.run()));
            });
            nested.executeWithoutResult(t->{
                t.setRollbackOnly();
                setReviewDebit(jdbc,next,cap);
                step(jdbc,next,1,"review","{\"approved\":true,\"summary\":\"unsettled\"}",cap);
                markReviewed(jdbc,next,draft.digest());
                assertFalse(reviewed(jdbc,next));
                assertThrows(DataAccessException.class,()->nested.executeWithoutResult(t2->promote.run()));
            });
            String review="{\"approved\":true,\"summary\":\"independent fixture approval\"}";
            setReviewDebit(jdbc,next,cap);
            UUID reviewCall=step(jdbc,next,1,"review",review,cap);settle(jdbc,reviewCall,actor,cap);
            store.recordReview(revision,next,actor,selected,candidate.id(),review,UniversalSceneAssetCatalog::approved);
            assertTrue(reviewed(jdbc,next));
            store.promote(revision,next,actor,selected,candidate.id(),UniversalSceneAssetCatalog::approved);
            assertEquals(next,head(jdbc,stream));
            assertEquals(1,jdbc.sql("select count(*) from universal_scene_first_pass_reviewed_head where run_id=:run")
                .param("run",next).query(Integer.class).single());
            assertEquals("READY",jdbc.sql("select state from ai_engineering_run where id=:run").param("run",next).query(String.class).single());
            assertEquals(1,countSteps(jdbc,next));
            assertEquals("review",jdbc.sql("select role from ai_engineering_step where run_id=:run").param("run",next).query(String.class).single());
            assertEquals("BLOCKED",jdbc.sql("select state from ai_engineering_run where id=:run").param("run",old).query(String.class).single());
            if(rawEvidence){
                assertEquals(saved,jdbc.sql("select response_text from universal_scene_provider_evidence where run_id=:run")
                    .param("run",old).query(String.class).single());
                assertEquals(0,jdbc.sql("select count(*) from ai_engineering_step where run_id=:run and result_json is not null")
                    .param("run",old).query(Integer.class).single());
            }else assertEquals(saved,jdbc.sql("select result_json from ai_engineering_step where run_id=:run and seq=1")
                .param("run",old).query(String.class).single());
            assertEquals(originalGraph,jdbc.sql("select graph_json from universal_scene_version where id=:id").param("id",selected).query(String.class).single());
            assertEquals(2,jdbc.sql("select count(*) from ai_gateway_reservation where id in (:generation,:review) and state='SETTLED'")
                .param("generation",generationCall).param("review",reviewCall).query(Integer.class).single());
        });
    }
    private static long classified(JdbcClient jdbc,UUID run){
        return jdbc.sql("with "+Execution01ReleaseIdleCheck.SETTLED_SCENE_REJECTIONS+
            " select count(*) from settled_scene_rejections where run_id=:run")
            .param("run",run).query(Long.class).single();
    }
    private static void verifySettledIncidentClassification(JdbcClient jdbc,TransactionTemplate nested,UUID run,UUID call){
        // The live authorization must still block, even with a settled charge.
        assertEquals(0,classified(jdbc,run));
        nested.executeWithoutResult(t->{
            t.setRollbackOnly();
            // Disposable fixture only: create a coherent expired authorization timeline.
            jdbc.sql("""
                update ai_engineering_run set created_at=now()-interval '2 hours',
                    expires_at=now()-interval '1 minute',updated_at=now() where id=:run
                """).param("run",run).update();
            jdbc.sql("update ai_engineering_step set created_at=now()-interval '1 hour' where call_id=:call")
                .param("call",call).update();
            jdbc.sql("update ai_call_ledger set started_at=now()-interval '1 hour' where id=:call")
                .param("call",call).update();
            assertEquals(1,classified(jdbc,run));
            assertEquals(call,jdbc.sql("with "+Execution01ReleaseIdleCheck.SETTLED_SCENE_REJECTIONS+
                " select call_id from settled_scene_rejections where run_id=:run").param("run",run).query(UUID.class).single());
            String originalSummary=jdbc.sql("select summary from ai_engineering_run where id=:run").param("run",run).query(String.class).single();
            jdbc.sql("""
                update ai_engineering_run set summary='AI result not confirmed: JSON_VALIDATION. Charge settled; no new draft published. A new correction requires fresh approval.'
                where id=:run
                """).param("run",run).update();
            assertEquals(1,classified(jdbc,run)); // same evidence for the pre-V187 failure path
            jdbc.sql("update ai_engineering_run set summary='Unconfirmed provider call' where id=:run").param("run",run).update();
            assertEquals(0,classified(jdbc,run));
            jdbc.sql("update ai_engineering_run set summary=:summary where id=:run").param("summary",originalSummary).param("run",run).update();
            assertEquals(1,classified(jdbc,run));
            jdbc.sql("update ai_gateway_reservation set state='UNCERTAIN' where id=:call").param("call",call).update();
            assertEquals(0,classified(jdbc,run));
            jdbc.sql("update ai_gateway_reservation set state='SETTLED' where id=:call").param("call",call).update();
            assertEquals(1,classified(jdbc,run));
            String owner=jdbc.sql("select principal_id from ai_gateway_reservation where id=:call").param("call",call).query(String.class).single();
            jdbc.sql("update ai_gateway_reservation set principal_id='wrong-owner' where id=:call").param("call",call).update();
            assertEquals(0,classified(jdbc,run));
            jdbc.sql("update ai_gateway_reservation set principal_id=:owner where id=:call").param("owner",owner).param("call",call).update();
            assertEquals(1,classified(jdbc,run));
            jdbc.sql("update ai_engineering_step set state='STARTED' where call_id=:call").param("call",call).update();
            assertEquals(0,classified(jdbc,run));
            jdbc.sql("update ai_engineering_step set state='UNCERTAIN' where call_id=:call").param("call",call).update();
            assertEquals(1,classified(jdbc,run));
            jdbc.sql("update ai_call_ledger set total_tokens=301 where id=:call").param("call",call).update();
            assertEquals(0,classified(jdbc,run));
            jdbc.sql("update ai_call_ledger set total_tokens=300 where id=:call").param("call",call).update();
            assertEquals(1,classified(jdbc,run));
            jdbc.sql("update ai_engineering_run set publication_started=true where id=:run").param("run",run).update();
            assertEquals(0,classified(jdbc,run));
            jdbc.sql("update ai_engineering_run set publication_started=false where id=:run").param("run",run).update();
            assertEquals(1,classified(jdbc,run));
            assertEquals("UNCERTAIN",jdbc.sql("select state from ai_engineering_step where call_id=:call")
                .param("call",call).query(String.class).single());
            assertEquals("SETTLED",jdbc.sql("select state from ai_gateway_reservation where id=:call")
                .param("call",call).query(String.class).single());
        });
        assertEquals(0,classified(jdbc,run)); // no fixture change leaks into the independent review checks
    }
    private static void rejectRaw(JdbcClient jdbc,UUID run,UUID call){
        jdbc.sql("""
            update ai_engineering_step set state='UNCERTAIN' where run_id=:run and seq=1 and call_id=:call
            """).param("run",run).param("call",call).update();
        jdbc.sql("""
            update ai_call_ledger set status='FAILED',failure_message='AUTONOMOUS_RESULT_NOT_CONFIRMED',
                input_tokens=100,output_tokens=200,total_tokens=300,completed_at=now() where id=:call
            """).param("call",call).update();
        jdbc.sql("""
            update ai_engineering_run set state='BLOCKED',
                summary='AI result not confirmed: JSON_VALIDATION [JSON_SYNTAX]. Charge settled; response evidence retained; no new draft published.'
            where id=:run
            """).param("run",run).update();
    }
    private static UUID audit(JdbcClient jdbc,String actor){
        UUID id=UUID.randomUUID();
        jdbc.sql("insert into ai_control_engineering_audit(id,actor_id) values(:id,:actor)")
            .param("id",id).param("actor",actor).update();return id;
    }
    private static void cloneRevision(JdbcClient jdbc,UUID origin,UUID revision,UUID run){
        assertEquals(1,jdbc.sql("""
            insert into director_scene_revision(id,shot_id,native_episode_id,native_shot_key,actor_id,audit_id,
                root_commit,base_commit,parent_run_id,run_id,input_snapshot)
            select :id,shot_id,native_episode_id,native_shot_key,actor_id,audit_id,root_commit,base_commit,
                parent_run_id,:run,input_snapshot from director_scene_revision where id=:origin
            """).param("id",revision).param("run",run).param("origin",origin).update());
    }
    private static int eligible(JdbcClient jdbc,UUID old,String actor){
        return jdbc.sql("select count(*) from universal_scene_saved_patch where run_id=:run and actor_id=:actor")
            .param("run",old).param("actor",actor).query(Integer.class).single();
    }
    private static UUID head(JdbcClient jdbc,UUID stream){
        return jdbc.sql("select head_version from universal_scene_stream where id=:stream").param("stream",stream).query(UUID.class).single();
    }
    private static int countSteps(JdbcClient jdbc,UUID run){
        return jdbc.sql("select count(*) from ai_engineering_step where run_id=:run").param("run",run).query(Integer.class).single();
    }
    private static UUID step(JdbcClient jdbc,UUID run,int seq,String role,String json,long cap){
        UUID id=UUID.randomUUID();
        jdbc.sql("""
            insert into ai_engineering_step(run_id,seq,role,call_id,max_micros,state,result_json,result_sha)
            values(:run,:seq,:role,:id,:cap,'COMPLETE',:json,:sha)
            """).param("run",run).param("seq",seq).param("role",role).param("id",id).param("cap",cap)
            .param("json",json).param("sha",ControlFixture.sha(json)).update();return id;
    }
    private static void settle(JdbcClient jdbc,UUID id,String actor,long cap){settle(jdbc,id,actor,cap,false);}
    private static void settle(JdbcClient jdbc,UUID id,String actor,long cap,boolean active){
        jdbc.sql("""
            insert into ai_call_ledger(id,agent_key,operation,model,requested_output_token_limit,status,started_at,completed_at)
            values(:id,'CONTROL_ENGINEERING','CONTROL_ENGINEERING_MODEL','deepseek-flash',4096,:status,now(),
                case when :active then null else now() end)
            """).param("id",id).param("status",active?"STARTED":"SUCCEEDED").param("active",active).update();
        jdbc.sql("""
            insert into ai_gateway_reservation(id,principal_id,episode_id,task_id,approval_id,provider,held_micros,state)
            values(:id,:actor,'ENGINEERING','CONTROL_ENGINEERING',:approval,'deepseek',:cost,'SETTLED')
            """).param("id",id).param("actor",actor).param("approval",UUID.randomUUID().toString()).param("cost",Math.min(cap,1000L)).update();
    }
    private static void setReviewDebit(JdbcClient jdbc,UUID run,long cap){
        jdbc.sql("update ai_engineering_run set used_calls=1,committed_micros=:cap where id=:run")
            .param("run",run).param("cap",cap).update();
    }
    private static void markReviewed(JdbcClient jdbc,UUID run,String digest){
        jdbc.sql("update ai_engineering_run set phase='UNIVERSAL_SCENE_REVIEWED',reviewed_sha=:sha where id=:run")
            .param("run",run).param("sha",digest).update();
    }
    private static boolean reviewed(JdbcClient jdbc,UUID run){
        return jdbc.sql("select universal_scene_recovery_reviewed(:run,:run)").param("run",run).query(Boolean.class).single();
    }
}
