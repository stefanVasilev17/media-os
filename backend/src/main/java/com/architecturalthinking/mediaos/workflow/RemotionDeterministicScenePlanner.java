package com.architecturalthinking.mediaos.workflow;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Read-only editorial candidate. Never writes source, infers technical behavior from prose,
 * changes a locked asset, or admits a scene to a production release.
 */
final class RemotionDeterministicScenePlanner {
    static final String SCHEMA="mediaos.deterministic-remotion-scene.v1";
    static final String MOTION_BASE="c1cbc3d732e72a69e7074d9f5c1ff152a57789b4";
    static final String REVIEW="REVIEW_ONLY_NATIVE_VALIDATION_REQUIRED";
    static final String BLOCKED="BLOCKED_NO_COMPOSITION";
    static final String MARKER="AT_MOTION_V1:";
    private static final Set<String> INTENT_FIELDS=Set.of("preset","target","fromPort","to","toPort","route");
    private final ObjectMapper mapper;
    private final RemotionReusableAssetRegistry assets;
    private final RemotionMotionCandidateCatalog motions;

    RemotionDeterministicScenePlanner(ObjectMapper mapper,RemotionReusableAssetRegistry assets,
                                      RemotionMotionCandidateCatalog motions) {
        this.mapper=mapper;
        this.assets=assets;
        this.motions=motions;
    }
    record Binding(UUID packageId,UUID jobId,String episodeKey,String shotKey,int narrationRevision,
                   String selectedTakeId,String measuredAudioSeconds,String sourceSha256,String readinessFingerprint,
                   String assetCatalogSha256,String motionCatalogSha256,String motionSourceCommit,String visualStorySha256) {}
    record Reuse(String requestedKey,String assetId,String resolution,String sourcePath,String gitBlobSha) {}
    record Node(String key,String assetId,List<Double> position,double scale,boolean visible) {}
    record Port(String node,String port) {}
    record Link(String key,Port from,Port to) {}
    record Cue(String id,int startFrame,int endFrame) {}
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record Event(String preset,String cueId,String target,Integer route) {}
    record SceneSpec(int durationInFrames,int fps,List<Node> nodes,List<Link> links,List<Cue> cues,List<Event> events) {}
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record Plan(String schemaVersion,String status,Binding binding,List<Reuse> reuse,
                List<String> blockers,List<String> reviewNotes,String compositionSha256,String compositionPayloadJson,
                SceneSpec sceneSpec,boolean providerDispatchEnabled,boolean productionReleaseAllowed) {}
    record Intent(String preset,String target,String fromPort,String to,String toPort,Integer route) {}
    record TimedIntent(String cue,Intent intent) {}

    static boolean requested(JsonNode story,List<EpisodeCodeWorkerPreflightService.AssetMatch> matches) {
        if(matches.stream().anyMatch(a->EpisodeCodeWorkerPreflightService.isCinematic(a)
                ||"NEW_ASSET_PROPOSAL_REQUIRED".equals(a.resolution())))return true;
        for(JsonNode beat:story.path("visualBeats"))
            if(beat.path("direction").asText("").contains(MARKER))return true;
        return false;
    }

    Plan plan(UUID pkg,EpisodeMultiShotExecutionService.Job job,EpisodeCodeWorkerPreflightService.Source source,
              JsonNode story,List<EpisodeCodeWorkerPreflightService.AssetMatch> matches,
              List<EpisodeCodeWorkerPreflightService.Cue> verified,int duration,boolean current) {
        var binding=new Binding(pkg,job.jobId(),job.episodeKey(),source.key(),source.revision(),source.take(),
                source.measuredSeconds().toPlainString(),job.sourceSha256(),job.readinessFingerprint(),
                assets.libraryFingerprint(),motions.view().catalogSha256(),MOTION_BASE,
                EpisodePackageValidator.sha256(encode(story)));
        Set<String> blockers=new LinkedHashSet<>(),notes=new LinkedHashSet<>();
        List<Reuse> reuse=new ArrayList<>();
        Map<String,String> aliasToNode=new HashMap<>();
        Map<String,String> ids=new LinkedHashMap<>();
        if(!current||!"PREPARED_NO_DISPATCH".equals(job.state()))blockers.add("VOICE_OR_JOB_SNAPSHOT_STALE");
        if(duration<2||duration>18000||verified.isEmpty()||verified.size()>128)blockers.add("SCENE_LIMIT");
        for(var match:matches) {
            var decision=assets.libraryFirst(match.requestedKey());
            var asset=decision.asset();
            reuse.add(new Reuse(match.requestedKey(),asset==null?null:asset.assetId(),decision.resolution(),
                    asset==null?null:asset.sourcePath(),asset==null?null:asset.gitBlobSha()));
            if(asset==null) {blockers.add("MISSING_ASSET_AFTER_ALL_CATALOGS");continue;}
            if(!"CINEMATIC_CANDIDATE_REQUIRES_BUILD_RENDER_AND_DIRECTOR_REVIEW".equals(decision.resolution())
                    || !motions.view().targetAssets().get("ANY_CINEMATIC").contains(asset.assetId())) {
                blockers.add("EXISTING_ASSET_REQUIRES_COMPATIBILITY_OR_VERSION_REVIEW");
                continue;
            }
            String node=ids.computeIfAbsent(asset.assetId(),id->"n"+(ids.size()+1));
            aliasToNode.put(match.requestedKey(),node);
        }
        if(ids.isEmpty()||ids.size()>12)blockers.add("SCENE_NODE_LIMIT");
        List<Cue> cues=new ArrayList<>();
        Set<String> cueKeys=new HashSet<>();
        List<TimedIntent> explicit=new ArrayList<>();
        Map<String,String> firstUse=new LinkedHashMap<>();
        Map<String,Cue> cueById=new HashMap<>();
        JsonNode beats=story.path("visualBeats");
        int previousStart=-1;
        for(int i=0;i<verified.size();i++) {
            var raw=verified.get(i);
            JsonNode beat=beats.get(i);
            String key=raw.beatId();
            if(key==null||!key.matches("[A-Za-z][A-Za-z0-9_-]{0,59}")||!cueKeys.add(key)
                    ||!raw.anchor().equals(beat.path("cueAnchor").asText())
                    ||raw.anchor().isBlank()||raw.startFrame()<previousStart
                    ||raw.startSeconds()<0||raw.endSeconds()>source.measuredSeconds().doubleValue()+.000001
                    ||raw.startFrame()<0||raw.endFrame()>duration||raw.endFrame()<=raw.startFrame()) {
                blockers.add("VOICE_CUE_INVALID_OR_NOT_BOUND_TO_ORIGINAL_BEAT");
                continue;
            }
            previousStart=raw.startFrame();
            Cue cue=new Cue(key,raw.startFrame(),raw.endFrame());
            cues.add(cue);cueById.put(key,cue);
            for(JsonNode asset:beat.path("assets")) {
                String node=aliasToNode.get(asset.asText());
                if(node!=null)firstUse.putIfAbsent(node,key);
            }
            String direction=beat.path("direction").asText("");
            if(!direction.isBlank())notes.add("NATURAL_LANGUAGE_DIRECTION_REQUIRES_EDITORIAL_REVIEW");
            try {
                for(Intent intent:parseIntents(direction))explicit.add(new TimedIntent(key,intent));
            } catch(Exception malformed) {blockers.add("INVALID_EXPLICIT_MOTION_INTENT");}
        }
        if(!blockers.isEmpty())return blocked(binding,reuse,blockers,notes);
        Map<String,String> assetByNode=new HashMap<>();
        ids.forEach((id,node)->assetByNode.put(node,id));
        Map<String,Boolean> explicitVisibility=new HashMap<>();
        Map<List<String>,Link> links=new LinkedHashMap<>();
        List<Event> events=new ArrayList<>();
        for(TimedIntent item:explicit) {
            var intent=item.intent();
            String target=aliasToNode.get(intent.target());
            String asset=assetByNode.get(target);
            RemotionMotionCandidateCatalog.Decision decision;
            try {decision=motions.lookup(intent.preset(),asset);}
            catch(IllegalArgumentException ex){blockers.add("INVALID_MOTION_QUERY");continue;}
            if(!"REVIEW_EXISTING".equals(decision.resolution())) {
                blockers.add(decision.resolution());continue;
            }
            var preset=decision.candidate();
            if(!"route".equals(preset.channel())&&intent.route()!=null) {
                blockers.add("UNEXPECTED_ROUTE_PARAMETER");continue;
            }
            if("route".equals(preset.channel())&&(intent.route()==null||intent.route()<0||intent.route()>2)) {
                blockers.add("INVALID_ROUTE_PARAMETER");continue;
            }
            if("flow".equals(preset.channel())) {
                String destination=aliasToNode.get(intent.to());
                String destAsset=assetByNode.get(destination);
                if(target==null||destination==null||target.equals(destination)
                        ||!motions.view().targetAssets().get("V4_PORT_PAIR").contains(destAsset)
                        ||!portName(intent.fromPort())||!portName(intent.toPort())) {
                    blockers.add("FLOW_ENDPOINTS_REQUIRE_DECLARED_COMPATIBLE_ASSETS_AND_PORTS");continue;
                }
                List<String> pair=List.of(target,intent.fromPort(),destination,intent.toPort());
                Link link=links.computeIfAbsent(pair,p->new Link("l"+(links.size()+1),
                        new Port(p.get(0),p.get(1)),new Port(p.get(2),p.get(3))));
                target=link.key();
            } else {
                if(intent.to()!=null||intent.fromPort()!=null||intent.toPort()!=null) {
                    blockers.add("UNEXPECTED_FLOW_ENDPOINT");continue;
                }
                if("camera-wide@1".equals(preset.id())) {
                    if(intent.target()!=null) {blockers.add("CAMERA_WIDE_HAS_NO_TARGET");continue;}
                } else if(target==null) {blockers.add("MOTION_TARGET_NOT_DECLARED");continue;}
            }
            if("visibility".equals(preset.channel()))
                explicitVisibility.putIfAbsent(target,"asset-collapse@1".equals(preset.id()));
            if(Set.of("flow","camera","visibility").contains(preset.channel())
                    &&cueById.get(item.cue()).endFrame()-cueById.get(item.cue()).startFrame()<2) {
                blockers.add("MOTION_CUE_TOO_SHORT");continue;
            }
            events.add(new Event(preset.id(),item.cue(),target,intent.route()));
        }
        List<Node> nodes=new ArrayList<>();
        int count=ids.size(),cols=Math.min(4,count),rows=(count+cols-1)/cols,index=0;
        var arrive=motions.lookup("asset-arrive@1",null);
        if(!"REVIEW_EXISTING".equals(arrive.resolution()))blockers.add("MISSING_LIBRARY_ARRIVAL");
        for(var entry:ids.entrySet()) {
            String id=entry.getKey(),node=entry.getValue();
            String first=firstUse.get(node);
            boolean initial=explicitVisibility.getOrDefault(node,first==null);
            if(!explicitVisibility.containsKey(node)&&first!=null) {
                Cue cue=cueById.get(first);
                if(cue.endFrame()-cue.startFrame()<2)blockers.add("MOTION_CUE_TOO_SHORT");
                else events.add(new Event(arrive.candidate().id(),first,node,null));
            }
            int row=index/cols,col=index%cols,rowCount=Math.min(cols,count-row*cols);
            double scale=count<=3?1.0:count<=6?.82:.63;
            nodes.add(new Node(node,id,List.of((col-(rowCount-1)/2.0)*3.1,((rows-1)/2.0-row)*2.12,0.0),scale,initial));
            index++;
        }
        if(links.size()>24||events.size()>256)blockers.add("SCENE_EVENT_OR_LINK_LIMIT");
        // Motion compiler validates exact port existence, overlapping tracks, visibility, route and breaker invariants.
        if(!blockers.isEmpty())return blocked(binding,reuse,blockers,notes);
        notes.add("CANDIDATE_ONLY_NO_AUTOMATIC_RELEASE");
        notes.add("NO_SEMANTIC_ACTION_INFERRED_FROM_PROSE");
        var spec=new SceneSpec(duration,30,List.copyOf(nodes),List.copyOf(links.values()),List.copyOf(cues),List.copyOf(events));
        String payload=encode(List.of(binding,List.copyOf(reuse),spec));
        String digest=EpisodePackageValidator.sha256(payload);
        return new Plan(SCHEMA,REVIEW,binding,List.copyOf(reuse),List.of(),List.copyOf(notes),digest,payload,spec,false,false);
    }

    private List<Intent> parseIntents(String direction) throws Exception {
        int start=direction.indexOf(MARKER);
        if(start<0)return List.of();
        if(start>0&&direction.charAt(start-1)!='\n')throw new IllegalArgumentException("Invalid marker");
        String raw=direction.substring(start+MARKER.length()).trim();
        if(raw.length()>3000||raw.isEmpty()||raw.contains(MARKER))throw new IllegalArgumentException("Invalid intent");
        JsonNode list=mapper.readerFor(JsonNode.class).with(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
                .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readValue(raw);
        if(!list.isArray()||list.isEmpty()||list.size()>12)throw new IllegalArgumentException("Invalid intent list");
        List<Intent> result=new ArrayList<>();
        for(JsonNode item:list) {
            if(!item.isObject())throw new IllegalArgumentException("Invalid intent object");
            var fields=item.fieldNames();
            while(fields.hasNext())if(!INTENT_FIELDS.contains(fields.next()))throw new IllegalArgumentException("Unknown field");
            if(item.has("route")&&(!item.get("route").isIntegralNumber()||!item.get("route").canConvertToInt()))
                throw new IllegalArgumentException("Invalid route");
            String preset=value(item,"preset");
            if(preset==null)throw new IllegalArgumentException("Missing preset");
            result.add(new Intent(preset,value(item,"target"),value(item,"fromPort"),value(item,"to"),
                    value(item,"toPort"),item.has("route")?item.get("route").intValue():null));
        }
        return result;
    }
    private static String value(JsonNode item,String field) {
        if(!item.has(field))return null;
        JsonNode v=item.get(field);
        if(!v.isTextual()||v.asText().isBlank()||v.asText().length()>80)throw new IllegalArgumentException("Invalid intent field");
        return v.asText();
    }
    private static boolean portName(String port){return port!=null&&port.matches("in|out-[1-3]");}
    private Plan blocked(Binding binding,List<Reuse> reuse,Set<String> blockers,Set<String> notes) {
        return new Plan(SCHEMA,BLOCKED,binding,List.copyOf(reuse),List.copyOf(blockers),List.copyOf(notes),null,null,null,false,false);
    }
    private String encode(Object obj) {
        try{return mapper.writeValueAsString(obj);}
        catch(Exception ex){throw new IllegalStateException("Cannot serialize deterministic scene",ex);}
    }
}
