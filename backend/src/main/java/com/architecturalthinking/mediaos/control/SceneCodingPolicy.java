package com.architecturalthinking.mediaos.control;

import com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.*;
import static com.architecturalthinking.mediaos.control.ControlAutonomousPolicy.*;

/** Text-only scene drafts. Execution and production release are not agent tools. */
final class SceneCodingPolicy {
    static final String ROLE="remotion-engineering";
    static final int MAX_FILES=12;
    static final int MAX_CONTEXT_BYTES=60000;
    static final int MAX_SOURCE_BYTES=64000;
    static final int MAX_SCENE_FILE_BYTES=56000;
    private SceneCodingPolicy(){}

    static boolean writable(String path){
        return ControlGitHubScope.safePath(path)
                && path.matches("remotion-engine/src/[A-Za-z0-9_./-]+\\.(ts|tsx|mjs)")
                && !path.endsWith(".d.ts") && !path.equals("remotion-engine/src/Root.tsx")
                && !path.equals("remotion-engine/src/factory/FactoryRoot.tsx")
                && !path.startsWith("remotion-engine/src/contracts/")
                && !path.matches("(?i).*/[^/]*(timing|narration|voicetake|predecessor)[^/]*\\.(ts|tsx|mjs)");
    }

    static List<String> search(Map<String,String> tree,String query){
        if(query==null||query.length()>160)throw new IllegalArgumentException("Invalid search query");
        String term=query.toLowerCase(Locale.ROOT);
        return tree.entrySet().stream().filter(e->normalBlob(e.getValue())&&ControlGitHubScope.readablePath(e.getKey()))
                .map(Map.Entry::getKey).filter(p->p.toLowerCase(Locale.ROOT).contains(term)).sorted().limit(80).toList();
    }

    static List<String> discover(Map<String,String> tree,String episode,String shot){
        var items=new LinkedHashSet<String>();
        String ep=episode.toLowerCase(Locale.ROOT);
        String key=shot.replace(" ","").toLowerCase(Locale.ROOT);
        var eligible=tree.entrySet().stream().filter(e->normalBlob(e.getValue())&&ControlGitHubScope.readablePath(e.getKey()))
                .map(Map.Entry::getKey).sorted().toList();
        eligible.stream().filter(p->p.toLowerCase(Locale.ROOT).contains("/"+ep+"/")&&p.toLowerCase(Locale.ROOT).contains(key)).limit(20).forEach(items::add);
        eligible.stream().filter(p->p.toLowerCase(Locale.ROOT).contains("/"+ep+"/")).limit(24).forEach(items::add);
        eligible.stream().filter(p->p.startsWith("remotion-engine/src/")&&(p.toLowerCase(Locale.ROOT).contains("premium")||p.contains("/factory/"))).limit(30).forEach(items::add);
        return List.copyOf(items);
    }

    static Change stage(JsonNode node,Map<String,String> tree,Map<String,String> verified){
        if(!node.isObject()||node.size()!=3||!node.path("path").isTextual()||!node.path("op").isTextual()||!node.has("content"))
            throw new IllegalArgumentException("Invalid change schema");
        String path=node.path("path").textValue(), op=node.path("op").textValue();
        if(!writable(path))throw new IllegalArgumentException("Path is not scene source");
        String original=blob(tree.get(path));
        if(tree.containsKey(path)&&(original==null||!original.equals(verified.get(path))))
            throw new IllegalArgumentException("Read the pinned original before changing it");
        JsonNode value=node.get("content");
        if(op.equals("delete")&&original!=null&&value.isNull())return new Change(ROLE,path,null,original);
        if(!((op.equals("create")&&!tree.containsKey(path))||(op.equals("edit")&&original!=null))||!value.isTextual())
            throw new IllegalArgumentException("Operation does not match the pinned tree");
        String content=value.textValue();
        if(!validText(content)||Objects.equals(original,ControlGitHubScope.blobSha(content)))
            throw new IllegalArgumentException("Invalid, sensitive or unchanged file");
        return new Change(ROLE,path,content,original);
    }

    // Build output is untrusted. Keep only compiler coordinates and codes for the exact failed candidate.
    private static final java.util.regex.Pattern BUILD_ERROR=java.util.regex.Pattern.compile(
            "^(?:/app/)?(?:remotion-engine/)?(src/[A-Za-z0-9_./-]+\\.tsx?)\\((\\d{1,6}),(\\d{1,5})\\): error (TS\\d{4,5}):");

    static String buildDiagnostics(JsonNode logs,List<Change> candidate){
        if(!logs.isArray())throw new IllegalArgumentException("Expected compiler log entries");
        Set<String> changed=new HashSet<>();
        for(var c:candidate)if(ROLE.equals(c.role())&&writable(c.path())&&c.content()!=null)changed.add(c.path());
        Set<String> result=new LinkedHashSet<>();
        for(var entry:logs){
            String line=entry.path("message").asText("");
            if(line.length()>8000||ControlAutonomousService.containsCredential(line))continue;
            var m=BUILD_ERROR.matcher(line);
            if(m.find()){
                String path="remotion-engine/"+m.group(1);
                if(changed.contains(path))result.add(path+":"+m.group(2)+":"+m.group(3)+" "+m.group(4));
            }
            if(result.size()>=16)break;
        }
        return String.join("\n",result);
    }

    static List<Change> checkedCandidate(List<Change> input,Map<String,String> tree){
        if(input.isEmpty()||input.size()>MAX_FILES||json(input).getBytes(java.nio.charset.StandardCharsets.UTF_8).length>MAX_CONTEXT_BYTES)
            throw new IllegalArgumentException("Candidate exceeds scene draft limits");
        Set<String> paths=new HashSet<>();
        for(var c:input){
            var path=c.path();String original=blob(tree.get(path));
            if(!ROLE.equals(c.role())||!writable(path)||!paths.add(path)
                    ||(tree.containsKey(path)&&!normalBlob(tree.get(path)))||!Objects.equals(original,c.originalBlob())
                    ||(c.content()==null?original==null:!validText(c.content())||Objects.equals(original,ControlGitHubScope.blobSha(c.content()))))
                throw new IllegalArgumentException("Candidate scope changed");
        }
        return List.copyOf(input);
    }

    static List<Change> readCandidate(String payload,Map<String,String> tree){
        try{return checkedCandidate(Arrays.asList(JSON.readValue(payload,Change[].class)),tree);}
        catch(Exception e){throw new IllegalArgumentException("Invalid stored scene candidate");}
    }

    static List<Change> applyBuildCorrection(String text,String base,List<Change> prior,String diagnostics,Map<String,String> tree){
        var root=parse(text);var files=root.path("files");
        if(root.size()!=2||!base.equals(root.path("baseCommit").asText())||!files.isArray()||files.isEmpty()||files.size()>prior.size())
            throw new IllegalArgumentException("Invalid scene correction schema");
        var original=checkedCandidate(prior,tree);var candidate=new LinkedHashMap<String,Change>();
        for(var c:original)candidate.put(c.path(),c);
        var edited=new HashSet<String>();
        for(var f:files){
            String path=f.path("path").asText();var c=candidate.get(path);
            if(c==null||c.content()==null||!f.isObject()||!f.path("path").isTextual()||!edited.add(path)
                    ||diagnostics.lines().noneMatch(line->line.matches(java.util.regex.Pattern.quote(path)+":\\d{1,6}:\\d{1,5} TS\\d{4,5}")))
                throw new IllegalArgumentException("Correction outside diagnosed scene files");
            String content;
            if(f.size()==2&&f.path("content").isTextual())content=f.path("content").textValue();
            else if(f.size()==3&&f.path("before").isTextual()&&f.path("after").isTextual())
                content=SceneSourceWorkspace.replaceUnique(c.content(),f.path("before").textValue(),f.path("after").textValue());
            else throw new IllegalArgumentException("Invalid correction operation");
            if(!validText(content)||c.content().equals(content))throw new IllegalArgumentException("Invalid or unchanged correction");
            candidate.put(path,new Change(ROLE,path,content,c.originalBlob()));
        }
        return checkedCandidate(List.copyOf(candidate.values()),tree);
    }

    static boolean validText(String content){
        return content!=null&&!content.isBlank()&&content.indexOf('\0')<0&&SceneSourceWorkspace.bytes(content)<=MAX_SCENE_FILE_BYTES&&!ControlAutonomousService.containsCredential(content);
    }
}
