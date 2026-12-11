package com.architecturalthinking.mediaos.workflow;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

/** Local proposal only: pure data planning, not render admission or a production API. */
public final class DeterministicScenePlanner {
    private static final String VERSION = "mediaos.scene-plan.prototype.v1";
    private static final int FPS = 30;
    private static final int WIDTH = 1920;
    private static final int HEIGHT = 1080;
    public record Node(String id, String assetKey, String label, int centerX, int top,
                       int width, int height, String revealCue) {}
    public record Flow(String id, String assetKey, String from, String to, String cue) {}
    /** The optional selected image identity is metadata only, never a renderable backdrop. */
    public record SceneSpec(List<Node> nodes, List<Flow> flows, String selectedPrototypeSha256) {}
    public record Cue(String beatId, BigDecimal startSeconds, BigDecimal endSeconds) {}
    public record SourceAsset(String component, String gitBlobSha, String status) {}
    public record VerifiedInputs(String episodeKey, String shotKey, int revision, UUID takeId,
                                 String narrationSha256, String audioSha256, String alignmentSha256,
                                 String rendererDependencySha256, String predecessorStateSha256,
                                 BigDecimal measuredSeconds, List<Cue> verifiedCues) {}
    public record NodePlan(String id, String component, String blob, String label, int centerX,
                           int top, int width, int height, int revealStart, int revealEnd) {}
    public record FlowPlan(String id, String component, String blob, int startX, int startY,
                           int endX, int endY, int startFrame, int endFrame) {}
    public record Plan(int durationInFrames, List<NodePlan> nodes, List<FlowPlan> flows,
                       String fingerprint) {}
    /** Server-owned snapshot of the immediately preceding immutable LOCK. The caller must
     * independently verify its admission, render, object and review receipts before use. */
    public record Predecessor(String shotKey, UUID renderId, String videoSha256, String reviewSha256,
                              String planWireSha256, int phaseOffset, Plan plan) {}
    public record ContinuedPlan(String scope, String episodeKey, String shotKey, Plan plan,
                                Predecessor predecessor, String predecessorStateSha256) {}
    public static final String CONTINUITY_SCOPE = "ADMITTED_SCENE_PLAN_CONTINUITY_V2";
    @FunctionalInterface public interface AssetResolver { SourceAsset resolve(String assetKey); }
    private record FrameRange(int start, int end) {}

    /** Call only with server-verified inputs. This does not verify authorization, storage or provenance. */
    public Plan compile(SceneSpec spec, VerifiedInputs input, AssetResolver resolver) {
        return compile(spec,input,resolver,null);
    }

    /** Append-only visual world. Existing elements keep their identities, geometry and order;
     * new elements use the current SHOT's verified audio cues. No synthetic cues are created. */
    public ContinuedPlan compileContinued(SceneSpec spec, VerifiedInputs input, AssetResolver resolver,
                                          Predecessor predecessor) {
        require(input != null && predecessor != null && SceneProductionPreflight.eligible(input.episodeKey()),
                "Protected episode or missing predecessor");
        require(input.shotKey()!=null && input.shotKey().matches("SHOT(0[2-9]|[1-3][0-9]|40)"),"Later SHOT required");
        int ordinal=Integer.parseInt(input.shotKey().substring(4));
        require(String.format(Locale.ROOT,"SHOT%02d",ordinal-1).equals(predecessor.shotKey()),"Wrong predecessor SHOT");
        String state=predecessorStateSha256(predecessor);
        require(state.equals(input.predecessorStateSha256()),"Predecessor state digest mismatch");
        Plan plan=compile(spec,input,resolver,predecessor.plan());
        var result=new ContinuedPlan(CONTINUITY_SCOPE,input.episodeKey(),input.shotKey(),plan,predecessor,state);
        ScenePlanExecutionContract.verifyContinuedPlan(result);
        return result;
    }

    public static String predecessorStateSha256(Predecessor prior) {
        require(prior!=null && prior.shotKey()!=null && prior.shotKey().matches("SHOT(0[1-9]|[1-3][0-9])")
                && prior.renderId()!=null && isSha(prior.videoSha256(),64) && isSha(prior.reviewSha256(),64)
                && isSha(prior.planWireSha256(),64) && prior.phaseOffset()>=0,"Invalid predecessor identity");
        ScenePlanExecutionContract.verifyPlan(prior.plan());
        int before=Integer.parseInt(prior.shotKey().substring(4))-1;
        require(prior.plan().durationInFrames()>=3 && prior.phaseOffset()>=2*before
                && prior.phaseOffset()<=8999*before,"Invalid predecessor phase");
        Plan p=prior.plan();
        List<String> fields=new ArrayList<>(List.of("mediaos.scene-plan.predecessor-state.v2",prior.shotKey(),
                prior.renderId().toString(),prior.videoSha256(),prior.reviewSha256(),prior.planWireSha256(),
                Integer.toString(prior.phaseOffset()),p.fingerprint(),Integer.toString(p.durationInFrames())));
        appendPlanFields(fields,p.nodes(),p.flows());
        return fingerprint(fields);
    }

    private Plan compile(SceneSpec spec, VerifiedInputs input, AssetResolver resolver, Plan predecessor) {
        require(spec != null && input != null && resolver != null, "Missing scene inputs");
        require(input.episodeKey() != null && input.episodeKey().matches("EP[0-9]{3,8}"), "Invalid episode");
        require(Integer.parseInt(input.episodeKey().substring(2)) >= 6, "Protected legacy episode");
        require(input.shotKey() != null && input.shotKey().matches("SHOT(0[1-9]|[1-3][0-9]|40)"), "Invalid SHOT");
        require(input.revision() > 0 && input.takeId() != null, "Missing voice revision or Take");
        for (String hash : Arrays.asList(input.narrationSha256(), input.audioSha256(),
                input.alignmentSha256(), input.rendererDependencySha256())) require(isSha(hash, 64), "Invalid source digest");
        require(input.shotKey().equals("SHOT01") ? input.predecessorStateSha256() == null
                : isSha(input.predecessorStateSha256(), 64), "Predecessor state required for subsequent SHOT");
        require(spec.selectedPrototypeSha256() == null || isSha(spec.selectedPrototypeSha256(), 64), "Invalid prototype digest");
        BigDecimal duration = input.measuredSeconds();
        require(duration != null && duration.signum() > 0 && duration.compareTo(BigDecimal.valueOf(3600)) <= 0, "Invalid measured duration");
        int frames = toFrame(duration, RoundingMode.CEILING);
        if(predecessor!=null)require(frames>=3&&frames<=9000,"Continued SHOT frame budget");
        require(input.verifiedCues() != null && !input.verifiedCues().isEmpty() && input.verifiedCues().size() <= 40, "Verified cues required");
        Map<String, FrameRange> cues = new HashMap<>();
        BigDecimal previous = null;
        for (Cue cue : input.verifiedCues()) {
            require(cue != null && validId(cue.beatId()) && cue.startSeconds() != null && cue.endSeconds() != null, "Invalid cue");
            require(cue.startSeconds().signum() >= 0 && cue.endSeconds().compareTo(cue.startSeconds()) > 0
                    && cue.endSeconds().compareTo(duration) <= 0 && (previous == null || cue.startSeconds().compareTo(previous) > 0), "Cue bounds or order invalid");
            int start = toFrame(cue.startSeconds(), RoundingMode.FLOOR);
            int end = toFrame(cue.endSeconds(), RoundingMode.CEILING);
            require(start < end && end <= frames && cues.putIfAbsent(cue.beatId(), new FrameRange(start, end)) == null, "Duplicate or invalid cue");
            previous = cue.startSeconds();
        }
        require(spec.nodes() != null && !spec.nodes().isEmpty() && spec.nodes().size() <= 20, "Node count out of bounds");
        require(spec.flows() != null && spec.flows().size() <= 40, "Flow count out of bounds");
        if(predecessor!=null)require(spec.nodes().size()>=predecessor.nodes().size()
                &&spec.flows().size()>=predecessor.flows().size(),"Predecessor element removed");
        Map<String, NodePlan> nodeIndex = new LinkedHashMap<>();
        Set<String> ids = new HashSet<>();
        for (Node node : spec.nodes()) {
            require(node != null && validId(node.id()) && ids.add(node.id()), "Duplicate or invalid node ID");
            SourceAsset asset = resolve(resolver, node.assetKey(), "ATPrimaryNode");
            require(node.label() != null && !node.label().isBlank() && node.label().length() <= 40 && node.label().chars().noneMatch(Character::isISOControl), "Invalid node label");
            require(node.width() >= 160 && node.width() <= 900 && node.height() >= 120 && node.height() <= 800
                    && node.centerX() >= 0 && node.centerX() <= WIDTH && node.top() >= 0 && node.top() <= HEIGHT
                    && 2L * node.centerX() >= node.width() && 2L * (WIDTH - node.centerX()) >= node.width()
                    && (long) node.top() + node.height() <= HEIGHT, "Node outside canvas");
            FrameRange cue = range(cues, node.revealCue());
            int index=nodeIndex.size();
            if(predecessor!=null){
                if(index<predecessor.nodes().size()){
                    NodePlan prior=predecessor.nodes().get(index);
                    require(prior.id().equals(node.id())&&prior.component().equals(asset.component())
                            &&prior.blob().equals(asset.gitBlobSha())&&prior.label().equals(node.label())
                            &&prior.centerX()==node.centerX()&&prior.top()==node.top()
                            &&prior.width()==node.width()&&prior.height()==node.height(),"Carried node changed");
                    cue=new FrameRange(0,1);
                }else require(cue.start()>0,"New node visible at predecessor seam");
            }
            nodeIndex.put(node.id(), new NodePlan(node.id(), asset.component(), asset.gitBlobSha(), node.label(), node.centerX(), node.top(), node.width(), node.height(), cue.start(), cue.end()));
        }
        List<FlowPlan> flows = new ArrayList<>();
        for (Flow flow : spec.flows()) {
            require(flow != null && validId(flow.id()) && ids.add(flow.id()), "Duplicate or invalid flow ID");
            SourceAsset asset = resolve(resolver, flow.assetKey(), "ATFlowArrow");
            NodePlan from = nodeIndex.get(flow.from());
            NodePlan to = nodeIndex.get(flow.to());
            require(from != null && to != null && !from.id().equals(to.id()), "Unknown or self-connected flow");
            // Limited vertical slice: left-to-right routes only. General ports need reviewed adapters.
            int startX = from.centerX() + (from.width() + 1) / 2;
            int endX = to.centerX() - (to.width() + 1) / 2;
            require(startX < endX, "Unsupported route geometry");
            FrameRange cue = range(cues, flow.cue());
            if(predecessor!=null && flows.size()<predecessor.flows().size()){
                FlowPlan prior=predecessor.flows().get(flows.size());
                require(prior.id().equals(flow.id())&&prior.component().equals(asset.component())
                        &&prior.blob().equals(asset.gitBlobSha())&&prior.startX()==startX&&prior.endX()==endX
                        &&prior.startY()==from.top()+from.height()/2&&prior.endY()==to.top()+to.height()/2,
                        "Carried flow changed");
                cue=new FrameRange(1,2);
            }
            require(cue.start() >= from.revealEnd() && cue.start() >= to.revealEnd(), "Flow before nodes visible");
            flows.add(new FlowPlan(flow.id(), asset.component(), asset.gitBlobSha(), startX, from.top() + from.height() / 2,
                    endX, to.top() + to.height() / 2, cue.start(), cue.end()));
        }
        List<NodePlan> nodes = List.copyOf(nodeIndex.values());
        List<FlowPlan> immutableFlows = List.copyOf(flows);
        // Length-prefixed values prevent ambiguity. No locale, clock or random input affects the hash.
        List<String> fields = new ArrayList<>(List.of(VERSION, input.episodeKey(), input.shotKey(),
                Integer.toString(input.revision()), input.takeId().toString(), input.narrationSha256(),
                input.audioSha256(), input.alignmentSha256(), input.rendererDependencySha256(),
                Objects.toString(input.predecessorStateSha256(), ""), Objects.toString(spec.selectedPrototypeSha256(), ""),
                duration.stripTrailingZeros().toPlainString(), Integer.toString(frames)));
        if(predecessor!=null)fields.add("CONTINUITY_V2");
        appendPlanFields(fields,nodes,immutableFlows);
        return new Plan(frames, nodes, immutableFlows, fingerprint(fields));
    }
    private static void appendPlanFields(List<String> fields,List<NodePlan> nodes,List<FlowPlan> immutableFlows){
        fields.add("nodes"); fields.add(Integer.toString(nodes.size()));
        for (NodePlan n : nodes) Collections.addAll(fields, n.id(), n.component(), n.blob(), n.label(),
                ""+n.centerX(), ""+n.top(), ""+n.width(), ""+n.height(), ""+n.revealStart(), ""+n.revealEnd());
        fields.add("flows"); fields.add(Integer.toString(immutableFlows.size()));
        for (FlowPlan f : immutableFlows) Collections.addAll(fields, f.id(), f.component(), f.blob(),
                ""+f.startX(), ""+f.startY(), ""+f.endX(), ""+f.endY(), ""+f.startFrame(), ""+f.endFrame());
    }
    private static SourceAsset resolve(AssetResolver resolver, String key, String expected) {
        require(key != null && key.matches("[A-Za-z][A-Za-z0-9_.-]{0,79}"), "Invalid asset key");
        SourceAsset asset = resolver.resolve(key);
        require(asset != null && expected.equals(asset.component()) && isSha(asset.gitBlobSha(), 40)
                && "DIRECTOR_LOCKED_REUSE_ONLY".equals(asset.status()), "Missing, unsupported or unapproved asset");
        return asset;
    }
    private static FrameRange range(Map<String, FrameRange> cues, String id) {
        FrameRange result = cues.get(id); require(result != null, "Unknown verified cue"); return result;
    }
    private static int toFrame(BigDecimal seconds, RoundingMode mode) { return seconds.multiply(BigDecimal.valueOf(FPS)).setScale(0, mode).intValueExact(); }
    private static boolean validId(String id) { return id != null && id.matches("[A-Za-z][A-Za-z0-9_-]{0,49}"); }
    private static boolean isSha(String value, int length) { return value != null && value.length() == length && value.matches("[a-f0-9]+"); }
    private static void require(boolean condition, String reason) { if (!condition) throw new IllegalArgumentException(reason); }
    private static String fingerprint(List<String> fields) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            for (String field : fields) {
                byte[] bytes = field.getBytes(StandardCharsets.UTF_8);
                digest.update(java.nio.ByteBuffer.allocate(4).putInt(bytes.length).array());
                digest.update(bytes);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
}
