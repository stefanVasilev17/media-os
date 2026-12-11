package com.architecturalthinking.mediaos.workflow;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import static com.architecturalthinking.mediaos.workflow.DeterministicScenePlanner.*;

/** Test-only cross-language fixture. Fake Take, timing and image identities; never a production receipt. */
public final class ScenePlanFixtureExport {
    private static final String COMMIT="24f537d7eab6f819261edb649c41a93d2ce7c844";
    private static final String BLOB="54203dca0680da3f80ccb10e9cf3868378192778";
    public static void main(String[] args) throws Exception {
        if(args.length!=2) throw new IllegalArgumentException("package fixture path, output path");
        var packageSha=ScenePlanPreview.sha256(Files.readString(Path.of(args[0])));
        var selection=new SceneSpecIntake.PrototypeSelection(List.of("a".repeat(64),"b".repeat(64),"c".repeat(64)),"b".repeat(64));
        var spec=SceneSpecIntake.validate("EP900",new SceneSpecIntake.Draft(List.of(
                new Node("client","SERVICE_NODE","Client",350,350,400,240,"open"),
                new Node("service","SERVICE_NODE","Service",1500,350,400,240,"open")),
                List.of(new Flow("request","FLOW_ARROW","client","service","route")),selection),
                List.of("open","route"),Set.of("SERVICE_NODE","FLOW_ARROW"));
        var reference=new ScenePlanPreview.Reference(COMMIT,ScenePlanPreview.sha256("SYNTHETIC catalog"),ScenePlanPreview.sha256("SYNTHETIC dependency"));
        var take=UUID.fromString("90000000-0000-4000-8000-000000000001");
        var input=new VerifiedInputs("EP900","SHOT01",1,take,ScenePlanPreview.sha256("The client and the service are visible. A request moves towards the service."),
                ScenePlanPreview.sha256("SYNTHETIC no audio"),ScenePlanPreview.sha256("SYNTHETIC alignment"),reference.dependencySha256(),null,
                new BigDecimal("3.000"),List.of(new Cue("open",new BigDecimal("0.1"),new BigDecimal("0.8")),new Cue("route",new BigDecimal("1.1"),new BigDecimal("2.2"))));
        var preview=ScenePlanPreview.prepare(UUID.fromString("90000000-0000-4000-8000-000000000002"),packageSha,spec,input,reference,false,true,
                key -> switch(key){case "SERVICE_NODE" -> new SourceAsset("ATPrimaryNode",BLOB,"DIRECTOR_LOCKED_REUSE_ONLY");case "FLOW_ARROW" -> new SourceAsset("ATFlowArrow",BLOB,"DIRECTOR_LOCKED_REUSE_ONLY");default -> null;});
        if(!"PLAN_PREVIEW_ONLY".equals(preview.status()) || preview.canQueueRender() || preview.canDispatchAi())throw new IllegalStateException("Fixture must be read-only");
        var plan=preview.plan();
        // Bounded fixture strings are constants or hashes; use exact Plan record field names.
        var nodes=plan.nodes().stream().map(n->String.format(java.util.Locale.ROOT,"{\"id\":\"%s\",\"component\":\"%s\",\"blob\":\"%s\",\"label\":\"%s\",\"centerX\":%d,\"top\":%d,\"width\":%d,\"height\":%d,\"revealStart\":%d,\"revealEnd\":%d}",n.id(),n.component(),n.blob(),n.label(),n.centerX(),n.top(),n.width(),n.height(),n.revealStart(),n.revealEnd())).toList();
        var flows=plan.flows().stream().map(f->String.format(java.util.Locale.ROOT,"{\"id\":\"%s\",\"component\":\"%s\",\"blob\":\"%s\",\"startX\":%d,\"startY\":%d,\"endX\":%d,\"endY\":%d,\"startFrame\":%d,\"endFrame\":%d}",f.id(),f.component(),f.blob(),f.startX(),f.startY(),f.endX(),f.endY(),f.startFrame(),f.endFrame())).toList();
        String json="{\"scope\":\"SYNTHETIC_LOCAL_ONLY\",\"episodeKey\":\"EP900\",\"shotKey\":\"SHOT01\",\"referenceCommit\":\""+reference.commit()+"\",\"sourceSha256\":\""+packageSha+"\",\"result\":{\"status\":\""+preview.status()+"\",\"canQueueRender\":false,\"canDispatchAi\":false,\"previewSha256\":\""+preview.previewSha256()+"\",\"blockers\":["+String.join(",",preview.blockers().stream().map(s->"\""+s+"\"").toList())+"],\"plan\":{\"durationInFrames\":"+plan.durationInFrames()+",\"nodes\":["+String.join(",",nodes)+"],\"flows\":["+String.join(",",flows)+"],\"fingerprint\":\""+plan.fingerprint()+"\"}}}\n";
        Files.writeString(Path.of(args[1]),json);
        System.out.println("Java preview exported: "+plan.durationInFrames()+" frames; plan="+plan.fingerprint()+"; synthetic only");
    }
}
