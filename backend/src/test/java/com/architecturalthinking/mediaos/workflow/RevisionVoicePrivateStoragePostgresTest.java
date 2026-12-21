package com.architecturalthinking.mediaos.workflow;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.*;
import org.springframework.web.server.ResponseStatusException;

import java.nio.file.*;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@EnabledIfEnvironmentVariable(named="CI_VOICE_MIGRATION_URL",matches="jdbc:postgresql://127\\.0\\.0\\.1:55449/mediaos_voice_migration")
class RevisionVoicePrivateStoragePostgresTest {
    @Test void migrateLegacyVoiceAndReadPrivateManifestWithoutProviderCall() throws Exception {
        var ds=new DriverManagerDataSource(System.getenv("CI_VOICE_MIGRATION_URL"),"media_os","media_os");
        var jdbc=JdbcClient.create(ds);
        var baseline=Flyway.configure().dataSource(ds).target("161").load();
        baseline.migrate();
        UUID episode=UUID.randomUUID(), legacy=UUID.randomUUID(), take=UUID.randomUUID();
        String shot="SHOT 01";
        byte[] wav=Files.readAllBytes(Path.of(System.getenv("EXEC006_WAV_FIXTURE")));
        String sha=MediaObjectStore.sha256(wav);
        jdbc.sql("insert into episode(id,project_id,episode_number,title,current_stage,status) values(:id,:p,'EP995','Voice migration proof','VISUAL','DRAFT')")
                .param("id",episode).param("p",ProductionOverviewService.PROJECT_ID).update();
        jdbc.sql("insert into episode_shot_revision(id,episode_id,shot_key,revision,based_on_script_revision,status,narration) values(gen_random_uuid(),:ep,:shot,1,1,'LOCKED','fixture')")
                .param("ep",episode).param("shot",shot).update();
        jdbc.sql("insert into episode_revision_voice_take(id,episode_id,shot_key,shot_revision,take_number,audio,content_type,file_name,approved_at) values(:id,:ep,:shot,1,1,:wav,'audio/wav','old.wav',now())")
                .param("id",legacy).param("ep",episode).param("shot",shot).param("wav",wav).update();
        String before=jdbc.sql("select approved_at::text from episode_revision_voice_take where id=:id").param("id",legacy).query(String.class).single();
        var candidate=Flyway.configure().dataSource(ds).load();
        assertEquals(2,candidate.migrate().migrationsExecuted);
        candidate.validate();
        baseline.validate();
        assertEquals(before,jdbc.sql("select approved_at::text from episode_revision_voice_take where id=:id").param("id",legacy).query(String.class).single());
        var objects=mock(MediaObjectStore.class);
        var provider=mock(ElevenLabsTextToSpeechService.class);
        var revisions=mock(ShotRevisionService.class);
        var workspace=mock(EpisodeWorkspaceService.class);
        var originals=mock(EpisodeLockedScriptVoiceService.class);
        var identity=mock(Ep002VoiceIdentityGuard.class);
        var spend=mock(Ep002VoiceSpendGate.class);
        var service=new EpisodeRevisionVoiceService(jdbc,revisions,workspace,provider,new ObjectMapper(),
                new DataSourceTransactionManager(ds),originals,identity,spend,objects);
        var approved=new ShotRevisionService.Revision(1,1,"LOCKED","fixture","","","","");
        when(revisions.context(episode,shot)).thenReturn(new ShotRevisionService.Context(1,shot,"fixture","fixture",null,approved));
        when(workspace.episode(episode)).thenReturn(Map.of("episodeNumber","EP995"));
        assertArrayEquals(wav,service.audio(episode,shot,legacy));
        verifyNoInteractions(objects);
        assertThrows(DataIntegrityViolationException.class,()->jdbc.sql("update episode_revision_voice_take set audio=decode('00','hex') where id=:id").param("id",legacy).update());
        assertThrows(DataIntegrityViolationException.class,()->jdbc.sql("insert into episode_revision_voice_take(id,episode_id,shot_key,shot_revision,take_number,audio,content_type,file_name) values(gen_random_uuid(),:ep,:shot,1,2,:wav,'audio/wav','bad.wav')")
                .param("ep",episode).param("shot",shot).param("wav",wav).update());
        UUID request=UUID.randomUUID();
        String key=MediaObjectStore.voiceKey("EP995","SHOT01",request,take,"audio/wav");
        jdbc.sql("insert into ep002_voice_generation_ledger(request_id,episode_id,shot_key,revision,narration_sha256,actor_issuer,actor_subject,status,completed_at) values(:r,:ep,:shot,1,:sha,'https://ci.invalid','fixture','COMPLETED',now())")
                .param("r",request).param("ep",episode).param("shot",shot).param("sha",sha).update();
        jdbc.sql("""
                insert into episode_revision_voice_take(id,episode_id,shot_key,shot_revision,take_number,
                    storage_status,audio_object_key,audio_sha256,audio_size_bytes,generation_request_id,content_type,file_name)
                values(:id,:ep,:shot,1,2,'OBJECT_VERIFIED',:key,:sha,:size,:r,'audio/wav','new.wav')
                """).param("id",take).param("ep",episode).param("shot",shot).param("key",key).param("sha",sha)
                .param("size",wav.length).param("r",request).update();
        when(objects.downloadVerified(key,sha,wav.length)).thenReturn(wav);
        assertArrayEquals(wav,service.audio(episode,shot,take));
        assertEquals("audio/wav",service.audioContentType(episode,shot,take));
        when(objects.downloadVerified(key,sha,wav.length)).thenThrow(new ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT,"Corruption"));
        assertThrows(ResponseStatusException.class,()->service.audio(episode,shot,take));
        assertThrows(DataIntegrityViolationException.class,()->jdbc.sql("update episode_revision_voice_take set audio_sha256=:sha where id=:id").param("sha","b".repeat(64)).param("id",take).update());
        assertArrayEquals(wav,service.audio(episode,shot,legacy));
        assertEquals(before,jdbc.sql("select approved_at::text from episode_revision_voice_take where id=:id").param("id",legacy).query(String.class).single());
        verifyNoInteractions(provider);

        // A second SHOT exercises the real admission and persistence path with an existing WAV,
        // never a network TTS call; the provider and object transport are mocks.
        String second="SHOT 02";
        jdbc.sql("insert into episode_shot_revision(id,episode_id,shot_key,revision,based_on_script_revision,status,narration) values(gen_random_uuid(),:ep,:shot,1,1,'LOCKED','fixture')")
                .param("ep",episode).param("shot",second).update();
        when(revisions.context(episode,second)).thenReturn(new ShotRevisionService.Context(1,second,"fixture","fixture",null,approved));
        when(workspace.writesEnabled()).thenReturn(true);
        var actualSpend=new Ep002VoiceSpendGate(jdbc,workspace,false);
        var actualIdentity=new Ep002VoiceIdentityGuard(jdbc,provider);
        var writer=new EpisodeRevisionVoiceService(jdbc,revisions,workspace,provider,new ObjectMapper(),
                new DataSourceTransactionManager(ds),originals,actualIdentity,actualSpend,objects);
        var jwt=org.springframework.security.oauth2.jwt.Jwt.withTokenValue("fixture").header("alg","none")
                .issuer("https://ci.invalid").subject("fixture").build();
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken(jwt,
                        List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_DIRECTOR"))));
        try {
            when(provider.configured()).thenReturn(true);
            when(provider.modelId()).thenReturn("fixture");
            when(objects.writable()).thenReturn(true);
            UUID blockedRequest=UUID.randomUUID();
            doThrow(new ResponseStatusException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,"Storage probe failed"))
                    .when(objects).verifyPreflightBeforePaid();
            assertThrows(ResponseStatusException.class,()->writer.generate(episode,second,1,blockedRequest));
            assertEquals(0,jdbc.sql("select count(*) from ep002_voice_generation_ledger where request_id=:r")
                    .param("r",blockedRequest).query(Integer.class).single());
            verify(provider,never()).generate(anyString(),anyString(),anyString(),anyString(),anyMap(),anyString());
            doNothing().when(objects).verifyPreflightBeforePaid();
            var existingAudio=new ElevenLabsTextToSpeechService.GenerationResult(wav,"audio/wav","fixture.wav",
                    "fixture","fixture","wav_44100","fixture",Map.of());
            when(provider.generate(anyString(),anyString(),anyString(),anyString(),anyMap(),anyString())).thenReturn(existingAudio);
            when(objects.uploadVerified(anyString(),same(wav),eq("audio/wav")))
                    .thenAnswer(i -> new MediaObjectStore.Stored(i.getArgument(0),sha,wav.length));
            UUID newRequest=UUID.randomUUID();
            writer.generate(episode,second,1,newRequest);
            assertEquals("COMPLETED",jdbc.sql("select status from ep002_voice_generation_ledger where request_id=:r")
                    .param("r",newRequest).query(String.class).single());
            UUID newTake=jdbc.sql("select id from episode_revision_voice_take where generation_request_id=:r and audio is null and storage_status='OBJECT_VERIFIED'")
                    .param("r",newRequest).query(UUID.class).single();
            String newKey=MediaObjectStore.voiceKey("EP995","SHOT02",newRequest,newTake,"audio/wav");
            doReturn(wav).when(objects).downloadVerified(newKey,sha,wav.length);
            assertArrayEquals(wav,writer.audio(episode,second,newTake));
            assertThrows(ResponseStatusException.class,()->writer.generate(episode,second,1,newRequest));
            verify(provider,times(1)).generate(anyString(),anyString(),anyString(),anyString(),anyMap(),anyString());
            when(objects.downloadVerified(newKey,sha,wav.length)).thenThrow(new ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT,"Corruption"));
            assertThrows(ResponseStatusException.class,()->writer.approve(episode,second,1,newTake));
            assertFalse(jdbc.sql("select approved_at is not null from episode_revision_voice_take where id=:id").param("id",newTake).query(Boolean.class).single());
            doReturn(wav).when(objects).downloadVerified(newKey,sha,wav.length);
            writer.approve(episode,second,1,newTake);
            assertTrue(jdbc.sql("select approved_at is not null from episode_revision_voice_take where id=:id").param("id",newTake).query(Boolean.class).single());
        } finally {
            org.springframework.security.core.context.SecurityContextHolder.clearContext();
        }
    }
}
