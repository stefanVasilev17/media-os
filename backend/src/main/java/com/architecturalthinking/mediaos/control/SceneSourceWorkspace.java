package com.architecturalthinking.mediaos.control;

import com.fasterxml.jackson.databind.JsonNode;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static com.architecturalthinking.mediaos.control.ControlAutonomousPolicy.*;

/** Immutable pinned originals; mutable proposal only. No shell, filesystem or release execution. */
final class SceneSourceWorkspace {
    static final int READ_CHARS = 10000;
    static final int MAX_READ_FILES = 32;
    private final Map<String,String> tree;
    private final Map<String,ControlGitHubService.SourceFile> originals = new LinkedHashMap<>();
    private final Map<String,Change> staged = new LinkedHashMap<>();
    SceneSourceWorkspace(Map<String,String> tree) { this.tree=Map.copyOf(tree); }

    record Read(String path,int firstLine,int lastLine) {}
    record Window(String path,String originalBlob,String version,int firstLine,int lastLine,int totalLines,String content) {}
    record FileState(String path,String originalBlob,String version,int bytes) {}

    static List<Read> reads(JsonNode input) {
        if(!input.isArray()||input.isEmpty()||input.size()>3)throw new IllegalArgumentException("Read one to three source windows");
        var result=new ArrayList<Read>();var used=new HashSet<String>();
        for(var n:input){
            String path;int first=1,last=200;
            if(n.isTextual())path=n.textValue();
            else if(n.isObject()&&n.size()==3&&n.path("path").isTextual()&&n.path("fromLine").canConvertToInt()
                    &&n.path("fromLine").isIntegralNumber()&&n.path("toLine").canConvertToInt()&&n.path("toLine").isIntegralNumber()){
                path=n.path("path").textValue();first=n.path("fromLine").intValue();last=n.path("toLine").intValue();
            }else throw new IllegalArgumentException("Invalid source window");
            if(!ControlGitHubScope.readablePath(path)||first<1||last<first||last-first>399||!used.add(path))
                throw new IllegalArgumentException("Invalid or repeated source window");
            result.add(new Read(path,first,last));
        }
        return List.copyOf(result);
    }

    List<String> missing(List<Read> reads){
        var result=new ArrayList<String>();
        for(var r:reads){
            if(staged.containsKey(r.path())||originals.containsKey(r.path()))continue;
            if(!normalBlob(tree.get(r.path())))throw new IllegalArgumentException("Source is not a normal pinned repository file");
            result.add(r.path());
        }
        if(originals.size()+result.size()>MAX_READ_FILES)throw new IllegalArgumentException("Source read budget exhausted");
        return List.copyOf(result);
    }

    void accept(List<String> requested,List<ControlGitHubService.SourceFile> files){
        if(files==null||files.size()!=requested.size())throw new IllegalArgumentException("Incomplete pinned source read");
        var next=new LinkedHashMap<String,ControlGitHubService.SourceFile>();
        for(var f:files){
            if(!requested.contains(f.path())||!ControlGitHubScope.readablePath(f.path())||bytes(f.content())>SceneCodingPolicy.MAX_SOURCE_BYTES||!Objects.equals(blob(tree.get(f.path())),f.blobSha())
                    ||!f.blobSha().equals(ControlGitHubScope.blobSha(f.content()))||ControlAutonomousService.containsCredential(f.content())
                    ||next.putIfAbsent(f.path(),f)!=null)throw new IllegalArgumentException("Pinned source digest or content rejected");
        }
        if(next.size()!=requested.size()||originals.size()+next.size()>MAX_READ_FILES)throw new IllegalArgumentException("Invalid source response");
        originals.putAll(next);
    }

    List<Window> windows(List<Read> reads){
        var out=new ArrayList<Window>();
        for(var r:reads){
            var edit=staged.get(r.path());var original=originals.get(r.path());
            String content=edit!=null?edit.content():original==null?null:original.content();
            if(content==null)throw new IllegalArgumentException("Source is missing or staged for deletion");
            String[] lines=content.split("\\r?\\n",-1);
            if(r.firstLine()>lines.length)throw new IllegalArgumentException("Source line is outside the file");
            int end=Math.min(lines.length,r.lastLine()),actual=r.firstLine()-1;
            var result=new StringBuilder();
            for(int i=r.firstLine()-1;i<end;i++){
                int length=lines[i].length()+(result.isEmpty()?0:1);
                if(result.length()+length>READ_CHARS){
                    if(result.isEmpty())throw new IllegalArgumentException("Source line exceeds the window limit; use a shorter source file or explicit whole-file replacement");
                    break;
                }
                if(i>r.firstLine()-1)result.append('\n');
                result.append(lines[i]);actual=i+1;
            }
            out.add(new Window(r.path(),blob(tree.get(r.path())),edit==null?"PINNED":"STAGED",r.firstLine(),actual,lines.length,result.toString()));
        }
        return List.copyOf(out);
    }

    void stage(JsonNode changes){
        if(!changes.isArray()||changes.isEmpty())throw new IllegalArgumentException("No scene changes in action");
        var next=new LinkedHashMap<>(staged);var seen=new HashSet<String>();
        for(var n:changes){
            String path=n.path("path").asText();
            if(!seen.add(path))throw new IllegalArgumentException("Duplicate path in tool action");
            Change change;
            if("patch".equals(n.path("op").asText())){
                if(!n.isObject()||n.size()!=4||!n.path("path").isTextual()||!n.path("before").isTextual()
                        ||!n.path("after").isTextual()||!SceneCodingPolicy.writable(path))throw new IllegalArgumentException("Invalid patch request");
                var existing=next.get(path);var file=originals.get(path);
                String current=existing!=null?existing.content():file==null?null:file.content();
                if(current==null)throw new IllegalArgumentException("Read existing source or create the file before patching");
                String original=blob(tree.get(path));
                if(tree.containsKey(path)&&(original==null||file==null||!original.equals(file.blobSha())))
                    throw new IllegalArgumentException("Patch requires a verified pinned original");
                String updated=replaceUnique(current,n.path("before").textValue(),n.path("after").textValue());
                change=new Change(SceneCodingPolicy.ROLE,path,updated,original);
            }else{
                change=SceneCodingPolicy.stage(n,tree,verified());
            }
            next.put(path,change);
        }
        SceneCodingPolicy.checkedCandidate(List.copyOf(next.values()),tree);
        staged.clear();staged.putAll(next);
    }

    static String replaceUnique(String current,String before,String after){
        if(before==null||before.isEmpty()||after==null||before.equals(after))throw new IllegalArgumentException("Patch must change nonempty exact source");
        int found=current.indexOf(before);
        if(found<0||current.indexOf(before,found+1)>=0)throw new IllegalArgumentException("Patch anchor missing or ambiguous; read a more specific window");
        return current.substring(0,found)+after+current.substring(found+before.length());
    }

    Map<String,String> verified(){
        var v=new LinkedHashMap<String,String>();originals.forEach((p,f)->v.put(p,f.blobSha()));return Map.copyOf(v);
    }
    List<ControlGitHubService.SourceFile> originals(){return List.copyOf(originals.values());}
    List<Change> candidate(){return SceneCodingPolicy.checkedCandidate(List.copyOf(staged.values()),tree);}
    List<FileState> inventory(){
        var out=new LinkedHashMap<String,FileState>();
        originals.forEach((p,f)->out.put(p,new FileState(p,f.blobSha(),"PINNED",bytes(f.content()))));
        staged.forEach((p,c)->out.put(p,new FileState(p,c.originalBlob(),c.content()==null?"DELETED":"STAGED",c.content()==null?0:bytes(c.content()))));
        return List.copyOf(out.values());
    }
    static int bytes(String s){return s.getBytes(StandardCharsets.UTF_8).length;}
}
