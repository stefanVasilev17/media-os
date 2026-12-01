package com.architecturalthinking.mediaos.workflow;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
@ConditionalOnProperty(name="mediaos.diagnostics.ep005.shot08.source",havingValue="true")
final class Ep005Shot08SourceReceipt {
    private static final Logger LOG=LoggerFactory.getLogger(Ep005Shot08SourceReceipt.class);
    private static final UUID PACKAGE=UUID.fromString("b6a83708-8549-4ff9-8091-ffabccfc2f4a");
    private static final String SOURCE="778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f";
    private final JdbcClient jdbc;
    private final ObjectMapper mapper;
    private final EpisodePackageCueTimingVerifier verifier;
    private final AtomicBoolean done=new AtomicBoolean();

    Ep005Shot08SourceReceipt(JdbcClient jdbc,ObjectMapper mapper,EpisodePackageCueTimingVerifier verifier){
        this.jdbc=jdbc;
        this.mapper=mapper;
        this.verifier=verifier;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void receipt(){
        if(!done.compareAndSet(false,true))return;
        try{
            record Input(String sourceText,String title,String narration,String story,String currentNarration,
                         String alignment,java.math.BigDecimal duration){}
            var input=jdbc.sql("""
                    select p.original_source_text,s.title,s.original_narration,s.original_visual_story::text as story,
                           r.narration,t.generated_alignment::text as alignment,t.duration_seconds
                      from episode_package_import p
                      join episode_package_shot s on s.package_id=p.id and s.shot_key='SHOT08'
                      join lateral(select revision,narration from episode_package_shot_revision
                            where shot_id=s.id order by revision desc limit 1) r on true
                      join lateral(select take_id,actor_issuer,actor_subject from episode_package_voice_choice
                            where shot_id=s.id and revision=r.revision order by selected_at desc,id desc limit 1) c on true
                      join episode_package_voice_take t on t.id=c.take_id and t.shot_id=s.id and t.revision=r.revision
                     where p.id=:packageId and p.episode_key='EP005' and p.source_sha256=:source
                       and c.actor_issuer=p.director_issuer and c.actor_subject=p.director_subject
                       and t.storage_status='OBJECT_VERIFIED'
                    """).param("packageId",PACKAGE).param("source",SOURCE)
                    .query((rs,i)->new Input(rs.getString("original_source_text"),rs.getString("title"),
                            rs.getString("original_narration"),rs.getString("story"),rs.getString("narration"),
                            rs.getString("alignment"),rs.getBigDecimal("duration_seconds")))
                    .optional().orElseThrow();
            if(!SOURCE.equals(EpisodePackageValidator.sha256(input.sourceText()))||
                    !input.narration().equals(input.currentNarration())){
                LOG.warn("EP005_SHOT08_SOURCE_RECEIPT_BLOCKED original or selected narration fingerprint mismatch");
                return;
            }
            var story=mapper.readTree(input.story());
            var timing=verifier.verify(input.currentNarration(),input.story(),input.alignment(),input.duration());
            LOG.info("EP005_SHOT08_SOURCE_RECEIPT title={} narrationSha={} duration={} timingVerified={} failure={}",
                    input.title(),EpisodePackageValidator.sha256(input.narration()),input.duration(),timing.verified(),timing.failureCode());
            LOG.info("EP005_SHOT08_NARRATION {}",mapper.writeValueAsString(input.narration()));
            for(var key:java.util.List.of("visualGoal","startingFrame","cameraDirection","assetKeys","endingFrame","transitionToNext")){
                if(story.has(key))LOG.info("EP005_SHOT08_STORY {} {}",key,mapper.writeValueAsString(story.get(key)));
            }
            for(var beat:story.path("visualBeats")){
                LOG.info("EP005_SHOT08_BEAT {}",mapper.writeValueAsString(beat));
            }
            for(var cue:timing.cues()){
                LOG.info("EP005_SHOT08_CUE {} {} {}",cue.beatId(),cue.startSeconds(),cue.endSeconds());
            }
        }catch(Exception failure){
            LOG.warn("EP005_SHOT08_SOURCE_RECEIPT_BLOCKED type={}",failure.getClass().getSimpleName());
        }
    }
}
