package com.architecturalthinking.mediaos.workflow;

import java.math.BigDecimal;
import java.util.*;
import static com.architecturalthinking.mediaos.workflow.DeterministicScenePlanner.*;
import static com.architecturalthinking.mediaos.workflow.SceneSpecIntake.*;

public final class SceneSpecIntakeSmoke {
    private static final String A="a".repeat(64),B="b".repeat(64),C="c".repeat(64),D="d".repeat(64);
    private static final String COMMIT="24f537d7eab6f819261edb649c41a93d2ce7c844";
    private static final String BLOB="54203dca0680da3f80ccb10e9cf3868378192778";
    private static final UUID PACKAGE=UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID TAKE=UUID.fromString("00000000-0000-4000-8000-000000000002");
    private static final List<Node> NODES=List.of(new Node("client","SERVICE_NODE","Client",350,350,400,240,"open"),
            new Node("service","SERVICE_NODE","Service",1500,350,400,240,"open"));
    private static final List<Flow> FLOWS=List.of(new Flow("request","FLOW_ARROW","client","service","route"));
    private static final List<String> BEATS=List.of("open","route");
    private static final Set<String> ASSETS=Set.of("SERVICE_NODE","FLOW_ARROW");
    private static final PrototypeSelection SELECTION=new PrototypeSelection(List.of(A,B,C),B);
    private static final Draft DRAFT=new Draft(NODES,FLOWS,SELECTION);
    private static final AssetResolver RESOLVE=key->switch(key) {
        case "SERVICE_NODE"->new SourceAsset("ATPrimaryNode",BLOB,"DIRECTOR_LOCKED_REUSE_ONLY");
        case "FLOW_ARROW"->new SourceAsset("ATFlowArrow",BLOB,"DIRECTOR_LOCKED_REUSE_ONLY");
        default->null;
    };
    private static final ScenePlanPreview.Reference REF=new ScenePlanPreview.Reference(COMMIT,C,D);
    private static int passed;
    private static void check(String name,boolean pass){if(!pass)throw new AssertionError(name);passed++;System.out.println("PASS "+name);}
    private static void rejects(String name,Runnable task){boolean fail=false;try{task.run();}catch(IllegalArgumentException ex){fail=true;}check(name,fail);}
    private static SceneSpec spec(Draft d){return validate("EP900",d,BEATS,ASSETS);}
    private static VerifiedInputs in(String ep,String shot,int rev,String audio,String dependency){return new VerifiedInputs(ep,shot,rev,TAKE,A,audio,C,dependency,null,new BigDecimal("38.960"),List.of(new Cue("open",new BigDecimal("0.10"),new BigDecimal("0.80")),new Cue("route",new BigDecimal("1.10"),new BigDecimal("2.20"))));}
    private static final VerifiedInputs INPUT=in("EP900","SHOT01",1,B,D);
    private static ScenePlanPreview.Result preview(SceneSpec s,VerifiedInputs i,ScenePlanPreview.Reference r,boolean locked,boolean receipt,AssetResolver resolver){return ScenePlanPreview.prepare(PACKAGE,A,s,i,r,locked,receipt,resolver);}
    private static void blocked(String name,String reason,ScenePlanPreview.Result result){check(name,"BLOCKED".equals(result.status())&&result.plan()==null&&result.previewSha256()==null&&result.blockers().contains(reason)&&!result.canQueueRender()&&!result.canDispatchAi());}
    public static void main(String[] args){
        SceneSpec valid=spec(DRAFT);
        check("typed scene validated with real catalog alias names",valid.nodes().size()==2&&valid.flows().size()==1&&B.equals(valid.selectedPrototypeSha256()));
        check("draft without prototype metadata allowed at intake",spec(new Draft(NODES,FLOWS,null)).selectedPrototypeSha256()==null);
        check("new canonical episode identifiers",eligibleEpisode("EP008")&&eligibleEpisode("EP010")&&eligibleEpisode("EP1000"));
        check("EP001 through EP007 and padded aliases protected",java.util.stream.IntStream.rangeClosed(1,7).noneMatch(x->eligibleEpisode(String.format("EP%03d",x)))&&!eligibleEpisode("EP0008")&&!eligibleEpisode("EP01"));
        rejects("old episode typed extension blocked",()->validate("EP007",DRAFT,BEATS,ASSETS));
        rejects("no duplicate prototype digest",()->spec(new Draft(NODES,FLOWS,new PrototypeSelection(List.of(A,A,C),A))));
        rejects("exactly three prototype references",()->spec(new Draft(NODES,FLOWS,new PrototypeSelection(List.of(A,B),A))));
        rejects("selected prototype must belong to candidate list",()->spec(new Draft(NODES,FLOWS,new PrototypeSelection(List.of(A,B,C),D))));
        rejects("no URL in prototype refs",()->spec(new Draft(NODES,FLOWS,new PrototypeSelection(List.of(A,B,"https://example.com/image.png"),A))));
        rejects("prototype null candidate rejected",()->spec(new Draft(NODES,FLOWS,new PrototypeSelection(Arrays.asList(A,B,null),A))));
        rejects("undeclared node asset",()->validate("EP900",DRAFT,BEATS,Set.of("FLOW_ARROW")));
        rejects("undeclared flow asset",()->validate("EP900",DRAFT,BEATS,Set.of("SERVICE_NODE")));
        rejects("invalid cue id",()->validate("EP900",DRAFT,List.of("open","not valid"),ASSETS));
        rejects("duplicate cue id",()->validate("EP900",DRAFT,List.of("open","open"),ASSETS));
        rejects("unknown reveal cue",()->spec(new Draft(List.of(new Node("client","SERVICE_NODE","Client",350,350,400,240,"missing")),List.of(),SELECTION)));
        rejects("flow must follow both reveals",()->spec(new Draft(NODES,List.of(new Flow("r","FLOW_ARROW","client","service","open")),SELECTION)));
        rejects("unknown flow endpoint",()->spec(new Draft(NODES,List.of(new Flow("r","FLOW_ARROW","client","missing","route")),SELECTION)));
        rejects("reverse route unsupported",()->spec(new Draft(NODES,List.of(new Flow("r","FLOW_ARROW","service","client","route")),SELECTION)));
        rejects("duplicate ids across nodes and flows",()->spec(new Draft(NODES,List.of(new Flow("client","FLOW_ARROW","client","service","route")),SELECTION)));
        rejects("off canvas node",()->spec(new Draft(List.of(new Node("client","SERVICE_NODE","Client",10,350,400,240,"open")),List.of(),SELECTION)));
        rejects("overlapping node geometry",()->spec(new Draft(List.of(NODES.getFirst(),new Node("other","SERVICE_NODE","Other",360,350,400,240,"open")),List.of(),SELECTION)));
        rejects("control character label",()->spec(new Draft(List.of(new Node("client","SERVICE_NODE","Client\nX",350,350,400,240,"open")),List.of(),SELECTION)));
        List<Node> mutable=new ArrayList<>(NODES);SceneSpec copied=spec(new Draft(mutable,FLOWS,SELECTION));mutable.clear();check("validated spec copies input lists",copied.nodes().size()==2);
        var p=preview(valid,INPUT,REF,false,true,RESOLVE);
        check("preview only with real alias and synthetic evidence",p.status().equals("PLAN_PREVIEW_ONLY")&&p.plan().durationInFrames()==1169&&p.previewSha256().length()==64&&!p.canQueueRender()&&!p.canDispatchAi());
        check("preview lists all real outstanding authority gates",p.blockers().size()==4&&p.blockers().contains("PROTOTYPE_IMAGES_AND_DIRECTOR_SELECTION_NOT_INDEPENDENTLY_VERIFIED")&&p.blockers().contains("AUDIO_OBJECT_BYTES_NOT_REVERIFIED_IN_PREVIEW"));
        check("preview stable for same inputs",p.equals(preview(valid,INPUT,REF,false,true,RESOLVE)));
        check("different package identity invalidates preview",!p.previewSha256().equals(ScenePlanPreview.prepare(UUID.fromString("00000000-0000-4000-8000-000000000003"),A,valid,INPUT,REF,false,true,RESOLVE).previewSha256()));
        check("different original package digest invalidates preview",!p.previewSha256().equals(ScenePlanPreview.prepare(PACKAGE,B,valid,INPUT,REF,false,true,RESOLVE).previewSha256()));
        check("different voice audio invalidates preview",!p.previewSha256().equals(preview(valid,in("EP900","SHOT01",1,A,D),REF,false,true,RESOLVE).previewSha256()));
        check("different reference commit invalidates preview",!p.previewSha256().equals(preview(valid,INPUT,new ScenePlanPreview.Reference("f".repeat(40),C,D),false,true,RESOLVE).previewSha256()));
        check("different catalog digest invalidates preview",!p.previewSha256().equals(preview(valid,INPUT,new ScenePlanPreview.Reference(COMMIT,B,D),false,true,RESOLVE).previewSha256()));
        blocked("no preview for legacy input","NO_TYPED_SCENE_SPEC",preview(null,INPUT,REF,false,true,RESOLVE));
        blocked("missing selection blocks new SHOT preview","PROTOTYPE_SELECTION_NOT_RECORDED",preview(spec(new Draft(NODES,FLOWS,null)),INPUT,REF,false,true,RESOLVE));
        blocked("protected episode no plan","PROTECTED_EPISODE",preview(valid,in("EP006","SHOT01",1,B,D),REF,false,true,RESOLVE));
        blocked("locked shot no plan","PROTECTED_SHOT_OR_FILM_LOCK",preview(valid,INPUT,REF,true,true,RESOLVE));
        blocked("SHOT02 continuity deliberately not implemented","PREDECESSOR_CONTINUITY_NOT_IMPLEMENTED",preview(valid,in("EP900","SHOT02",1,B,D),REF,false,true,RESOLVE));
        blocked("unverified receipt blocks preview","CURRENT_VOICE_RECEIPT_NOT_VERIFIED",preview(valid,INPUT,REF,false,false,RESOLVE));
        blocked("missing reference blocks preview","EXACT_REFERENCE_SOURCE_NOT_VERIFIED",preview(valid,INPUT,null,false,true,RESOLVE));
        blocked("reference digest mismatch blocks preview","EXACT_REFERENCE_SOURCE_NOT_VERIFIED",preview(valid,INPUT,new ScenePlanPreview.Reference(COMMIT,C,A),false,true,RESOLVE));
        blocked("unresolved asset blocks preview","UNSUPPORTED_OR_INVALID_SCENE_PLAN",preview(valid,INPUT,REF,false,true,k->null));
        blocked("review-only premium asset blocked","UNSUPPORTED_OR_INVALID_SCENE_PLAN",preview(valid,INPUT,REF,false,true,k->new SourceAsset("ATPrimaryNode",BLOB,"EXISTING_REQUIRES_DIRECTOR_REVIEW")));
        System.out.println("RESULT: "+passed+" passed; 0 failed. JDK-only intake and preview logic, synthetic evidence only.");
    }
}
