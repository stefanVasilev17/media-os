package com.architecturalthinking.mediaos.control;

import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.util.*;

/** Only verified paths, scoped proposals and data-only model responses. */
final class ControlAutonomousPolicy {
    static final ObjectMapper JSON=JsonMapper.builder().enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();
    static final Set<String> SPECIALISTS=Set.of("java","frontend","test","devops","remotion-engineering");
    static final Set<String> ADVISORS=Set.of("system-architect","database","security");
    record Assignment(String role,String instruction,List<String> paths,List<String> dependsOn){}
    record Change(String role,String path,String content,String originalBlob){}
    record Verdict(boolean approved,String summary){}
    private ControlAutonomousPolicy(){}

    static JsonNode parse(String text){
        try {
            if(text==null||text.length()>48000)throw new IllegalArgumentException("Invalid bounded response");
            var n=JSON.readTree(text);
            if(n==null||!n.isObject())throw new IllegalArgumentException("Expected JSON object");
            return n;
        }catch(Exception e){throw new IllegalArgumentException("Model response does not match expected JSON schema");}
    }
    static String json(Object value){try{return JSON.writeValueAsString(value);}catch(Exception e){throw new IllegalArgumentException("Invalid structured result");}}
    static boolean normalBlob(String entry){return entry!=null&&entry.matches("100644:blob:[0-9a-f]{40}");}
    static String blob(String entry){return normalBlob(entry)?entry.substring(12):null;}
    static Set<String> words(String text){
        var out=new HashSet<String>();
        for(String word:text.replaceAll("([a-z])([A-Z])","$1 $2").toLowerCase(Locale.ROOT).split("[^a-z0-9]+"))
            if(word.length()>=3)out.add(word);
        return out;
    }
    static int rank(String path,Set<String> terms){
        var tokens=words(path);
        int score=0;for(String term:terms)if(tokens.contains(term))score+=4;
        if(path.contains("/control/")||path.contains("ControlCenter")||path.contains("controlCenter"))score+=2;
        return score;
    }
    static List<String> catalog(Map<String,String> tree,String instruction){
        Set<String> terms=words(instruction);
        Comparator<String> order=Comparator.<String>comparingInt(p->rank(p,terms)).reversed().thenComparing(Comparator.naturalOrder());
        var eligible=tree.entrySet().stream().filter(e->normalBlob(e.getValue())&&ControlGitHubScope.readablePath(e.getKey())).map(Map.Entry::getKey).sorted(order).toList();
        var paths=new LinkedHashSet<String>();
        // Writable paths are explicitly surfaced before contextual read-only paths.
        for(String role:List.of("frontend","java","test","devops","remotion-engineering"))
            eligible.stream().filter(p->ControlGitHubScope.allowedPath(role,p)).limit(12).forEach(paths::add);
        eligible.stream().limit(60).forEach(paths::add);
        return List.copyOf(paths);
    }
    static List<Assignment> plan(String text,Collection<String> catalog,int maxSpecialists){
        var root=parse(text);var items=root.path("assignments");
        if(maxSpecialists<1||maxSpecialists>3||root.size()!=1||!items.isArray()||items.isEmpty()||items.size()>maxSpecialists)
            throw new IllegalArgumentException("Invalid engineering plan");
        var seen=new HashSet<String>();var out=new ArrayList<Assignment>();
        for(var item:items){
            String role=item.path("role").asText(), instruction=item.path("instruction").asText();
            if(!item.isObject()||item.size()!=4||(!SPECIALISTS.contains(role)&&!ADVISORS.contains(role))
                    ||seen.contains(role)||!item.path("instruction").isTextual()||instruction.isBlank()||instruction.length()>4000
                    ||!item.path("paths").isArray()||item.path("paths").isEmpty()||item.path("paths").size()>3
                    ||!item.path("dependsOn").isArray()||item.path("dependsOn").size()>3)
                throw new IllegalArgumentException("Invalid specialist assignment");
            var paths=new LinkedHashSet<String>();
            for(var p:item.path("paths"))if(!p.isTextual()||!catalog.contains(p.asText())||!paths.add(p.asText())
                    ||SPECIALISTS.contains(role)&&!ControlGitHubScope.allowedPath(role,p.asText()))
                throw new IllegalArgumentException("Unverified or out-of-role source path in plan");
            var dependencies=new LinkedHashSet<String>();
            for(var d:item.path("dependsOn"))if(!d.isTextual()||!seen.contains(d.asText())||!dependencies.add(d.asText()))
                throw new IllegalArgumentException("Invalid dependency");
            seen.add(role);out.add(new Assignment(role,instruction,List.copyOf(paths),List.copyOf(dependencies)));
        }
        if(out.stream().noneMatch(a->SPECIALISTS.contains(a.role())))throw new IllegalArgumentException("No implementation specialist");
        return List.copyOf(out);
    }
    static String planJson(List<Assignment> assignments){
        var rows=new ArrayList<Map<String,Object>>();
        for(var a:assignments){var row=new LinkedHashMap<String,Object>();row.put("role",a.role());row.put("instruction",a.instruction());row.put("paths",a.paths());row.put("dependsOn",a.dependsOn());rows.add(row);}
        return json(Map.of("assignments",rows));
    }
    static List<Change> changes(String text,Assignment assignment,String base,Map<String,String> tree,Map<String,String> verified){
        var n=parse(text);var files=n.path("files");
        if(n.size()!=3||!base.equals(n.path("baseCommit").asText())||!files.isArray()||files.isEmpty()||files.size()>4)
            throw new IllegalArgumentException("Expected a scoped code proposal with a bounded handoff");
        handoff(n);
        var out=new ArrayList<Change>();var seen=new HashSet<String>();
        for(var f:files){
            String path=f.path("path").asText(),content=f.path("content").asText();
            if(!f.isObject()||f.size()!=2||!f.path("path").isTextual()||!f.path("content").isTextual()||!ControlGitHubScope.allowedPath(assignment.role(),path)
                    ||!seen.add(path)||content.isBlank()||!com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.fileFits(content))
                throw new IllegalArgumentException("File outside approved role scope");
            String original=blob(tree.get(path));
            if(tree.containsKey(path)&&(!normalBlob(tree.get(path))||!assignment.paths().contains(path)||!original.equals(verified.get(path))))
                throw new IllegalArgumentException("Existing file was not read and verified at pinned commit");
            if(original!=null&&original.equals(ControlGitHubScope.blobSha(content)))throw new IllegalArgumentException("Unchanged file");
            out.add(new Change(assignment.role(),path,content,original));
        }
        return List.copyOf(out);
    }
    static Verdict verdict(String text){
        var n=parse(text);
        if(n.size()!=3||!n.path("approved").isBoolean()||!n.path("summary").isTextual()
                ||n.path("summary").asText().isBlank()||n.path("summary").asText().length()>8000)
            throw new IllegalArgumentException("Invalid review result");
        handoff(n);
        return new Verdict(n.path("approved").asBoolean(),n.path("summary").asText());
    }
    static String handoff(JsonNode result){
        var handoff=result==null?null:result.get("handoff");
        if(handoff==null||!handoff.isTextual()||handoff.asText().isBlank()||handoff.asText().length()>3000)
            throw new IllegalArgumentException("Missing or oversized durable handoff");
        return handoff.asText();
    }
    static List<String> dependencies(String text){
        try {
            var n=JSON.readTree(text);
            if(n==null||!n.isArray()||n.size()>3)throw new IllegalArgumentException();
            var out=new ArrayList<String>();
            for(var item:n)if(!item.isTextual()||item.asText().isBlank()||!out.add(item.asText()))throw new IllegalArgumentException();
            return List.copyOf(out);
        }catch(Exception e){throw new IllegalArgumentException("Invalid persisted dependency list");}
    }
    static String handoffFromResult(String result){
        if(result==null)return null;
        try{return handoff(JSON.readTree(result));}catch(Exception e){return null;}
    }
    static String dependencyContext(String role,String result,int maxChars){
        if(role==null||role.isBlank()||result==null||result.isBlank()||maxChars<1)
            throw new IllegalArgumentException("Dependency result exceeds its verified context bound; narrow the task or use a separately authorized run");
        try {
            var node=JSON.readTree(result);
            String context=role+": "+handoff(node);
            if(context.length()>maxChars)throw new IllegalArgumentException("Oversized durable handoff");
            return context;
        } catch(Exception e) {
            throw new IllegalArgumentException("Dependency result lacks a verified bounded handoff; narrow the task or use a separately authorized run");
        }
    }
    static List<Change> combine(List<Change> files){
        if(files.isEmpty()||files.size()>4||files.stream().map(Change::path).distinct().count()!=files.size())
            throw new IllegalArgumentException("Overlapping, empty or excessive candidate files");
        if(json(files).length()>100000)throw new IllegalArgumentException("Candidate exceeds review limit");
        return List.copyOf(files);
    }
}
