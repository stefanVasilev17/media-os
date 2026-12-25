package com.architecturalthinking.mediaos.control;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SceneRuntimeReviewEvidenceTest {
    private static final String COMMIT="a".repeat(40);
    private static List<ControlGitHubService.SourceFile> sources(){
        return SceneRuntimeReviewEvidence.PATHS.stream().map(p->{
            String source="// synthetic runtime evidence "+p;
            return new ControlGitHubService.SourceFile(p,ControlGitHubScope.blobSha(source),source);
        }).toList();
    }
    private static Map<String,String> tree(List<ControlGitHubService.SourceFile> files){
        var result=new HashMap<String,String>();
        files.forEach(f->result.put(f.path(),"100644:blob:"+f.blobSha()));
        return result;
    }
    @Test void exactRuntimeEvidenceIsReadOnlyAndComplete(){
        var files=sources();
        var result=SceneRuntimeReviewEvidence.verified(COMMIT,tree(files),files);
        assertEquals(4,result.size());
        for(var f:files){
            assertFalse(ControlGitHubScope.readablePath(f.path()));
            assertFalse(SceneCodingPolicy.writable(f.path()));
            assertTrue(result.stream().anyMatch(e->f.path().equals(e.get("path"))&&f.content().equals(e.get("source"))&&COMMIT.equals(e.get("runtimeCommit"))));
        }
    }
    @Test void rejectsMissingDuplicateOrTamperedEvidence(){
        var files=sources();var tree=tree(files);
        assertThrows(IllegalArgumentException.class,()->SceneRuntimeReviewEvidence.verified(COMMIT,tree,files.subList(0,3)));
        var modified=new ArrayList<>(files);var f=files.get(0);
        modified.set(0,new ControlGitHubService.SourceFile(f.path(),f.blobSha(),f.content()+"changed"));
        assertThrows(IllegalArgumentException.class,()->SceneRuntimeReviewEvidence.verified(COMMIT,tree,modified));
        modified.set(0,files.get(1));
        assertThrows(IllegalArgumentException.class,()->SceneRuntimeReviewEvidence.verified(COMMIT,tree,modified));
        assertThrows(IllegalArgumentException.class,()->SceneRuntimeReviewEvidence.verified("main",tree,files));
    }
}
