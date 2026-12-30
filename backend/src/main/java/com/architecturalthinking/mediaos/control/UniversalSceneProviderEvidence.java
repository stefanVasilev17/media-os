package com.architecturalthinking.mediaos.control;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Internal immutable evidence only. Never return response text to the Director, logs or renderer. */
final class UniversalSceneProviderEvidence {
    private UniversalSceneProviderEvidence(){}
    record Capture(String text,String sha,int bytes,String code){}
    static Capture prepare(String raw){
        String body=raw==null?"":raw;
        int bytes=body.getBytes(StandardCharsets.UTF_8).length;
        String sha=UniversalSceneGraphJson.digest(body);
        if(body.isBlank())return new Capture(null,sha,bytes,"EMPTY");
        if(bytes>UniversalSceneGraphWire.MAX_RESPONSE_BYTES)return new Capture(null,sha,bytes,"OVERSIZE");
        if(body.indexOf(0)>=0||!StandardCharsets.UTF_8.newEncoder().canEncode(body)||ControlAutonomousService.containsCredential(body))return new Capture(null,sha,bytes,"SENSITIVE");
        return new Capture(body,sha,bytes,"CAPTURED");
    }
    static void persist(JdbcClient jdbc,UUID run,int seq,UUID call,String raw,boolean completeResponse){
        var c=prepare(raw);
        if(jdbc.sql("""
            insert into universal_scene_provider_evidence(run_id,seq,call_id,response_text,response_sha,response_bytes,capture_code,replayable)
            values(:run,:seq,:call,:text,:sha,:bytes,:code,:replayable)
            """).param("run",run).param("seq",seq).param("call",call)
            .param("text",c.text(),java.sql.Types.VARCHAR).param("sha",c.sha()).param("bytes",c.bytes())
            .param("code",c.code()).param("replayable",completeResponse&&"CAPTURED".equals(c.code())).update()!=1)throw new IllegalStateException("Scene response evidence unavailable");
    }
}
