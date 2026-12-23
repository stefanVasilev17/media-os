package com.architecturalthinking.mediaos.control;

import java.util.*;
import java.util.function.Function;
import static com.architecturalthinking.mediaos.control.ControlAutonomousPolicy.*;

/** Deterministic, bounded read-only preparation using the existing immutable blob verifier. */
final class SceneContextPreparation {
    private static final String SRC="remotion-engine/src/";
    private static final int MAX_FILES=9;
    private static final int MAX_PREPARED_JSON_BYTES=30000;
    private SceneContextPreparation(){}

    static List<String> select(Map<String,String> tree,String episode,String shot){
        String ep=episode.toLowerCase(Locale.ROOT), key=shot.replace(" ","").toLowerCase(Locale.ROOT);
        String directory=SRC+"episodes/"+ep+"/";
        var eligible=tree.entrySet().stream()
                .filter(e->normalBlob(e.getValue())&&ControlGitHubScope.readablePath(e.getKey())
                        &&e.getKey().startsWith(SRC)&&!e.getKey().endsWith(".d.ts"))
                .map(Map.Entry::getKey).sorted().toList();
        var out=new LinkedHashSet<String>();
        // Prioritize dedicated scene, then its shot-local architecture, layout and timing.
        eligible.stream().filter(p->p.startsWith(directory)&&p.toLowerCase(Locale.ROOT).endsWith("/"+key+"generatedscene.tsx"))
                .limit(1).forEach(out::add);
        // A continuation must read the actual creative component before its wrapper's dependencies.
        eligible.stream().filter(p->p.startsWith(directory)&&p.toLowerCase(Locale.ROOT).endsWith("/"+key+"creativevisual.tsx"))
                .limit(1).forEach(out::add);
        eligible.stream().filter(p->p.startsWith(directory)&&p.substring(directory.length()).toLowerCase(Locale.ROOT).startsWith(key)
                &&p.matches("(?i).*(architecture|visuallayout|timing)\\.ts$")).limit(3).forEach(out::add);
        for(String p:List.of(SRC+"components/architectural-thinking/ATPremiumPaymentAssetsV4.tsx",
                SRC+"cinematic-v4/Asset.tsx",SRC+"cinematic-v4/catalog.ts",SRC+"components/architectural-thinking/ATPremiumTypographyGate.tsx"))
            if(eligible.contains(p))out.add(p);
        return out.stream().limit(MAX_FILES).toList();
    }

    static List<SceneSourceWorkspace.Window> prepare(Map<String,String> tree,String episode,String shot,
            SceneSourceWorkspace workspace,Function<List<String>,List<ControlGitHubService.SourceFile>> load){
        var result=new ArrayList<SceneSourceWorkspace.Window>();
        for(String path:select(tree,episode,shot)){
            var reads=List.of(new SceneSourceWorkspace.Read(path,1,200));
            var missing=workspace.missing(reads);
            if(!missing.isEmpty())workspace.accept(missing,load.apply(missing));
            var window=workspace.windows(reads).getFirst();
            var next=new ArrayList<>(result);
            next.add(window);
            if(SceneSourceWorkspace.bytes(json(next))>MAX_PREPARED_JSON_BYTES)break;
            result.add(window);
        }
        return List.copyOf(result);
    }

    // Never present stale original text as current after a staged edit or deletion.
    static List<SceneSourceWorkspace.Window> remaining(List<SceneSourceWorkspace.Window> prepared,
            List<SceneSourceWorkspace.FileState> inventory){
        var changed=new HashSet<String>();
        for(var state:inventory)if(!"PINNED".equals(state.version()))changed.add(state.path());
        return prepared.stream().filter(w->!changed.contains(w.path())).toList();
    }
}
