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
    @Test void v7UsesDistinctExactReadOnlyRuntimeEvidence(){
        var files=SceneRuntimeReviewEvidence.REFERENCE_PATHS.stream().map(p->{
            String source="// synthetic reference runtime "+p;
            return new ControlGitHubService.SourceFile(p,ControlGitHubScope.blobSha(source),source);
        }).toList();
        var result=SceneRuntimeReviewEvidence.verifiedReference(COMMIT,tree(files),files);
        assertEquals(6,result.size());
        assertEquals(4,SceneRuntimeReviewEvidence.verified(COMMIT,tree(sources()),sources()).size());
        assertThrows(IllegalArgumentException.class,()->SceneRuntimeReviewEvidence.verifiedReference(COMMIT,tree(files),files.subList(0,5)));
        assertThrows(IllegalArgumentException.class,()->SceneRuntimeReviewEvidence.verified(COMMIT,tree(files),files));
        assertTrue(SceneRuntimeReviewEvidence.allowed("remotion-engine/premium-reference-v7/Shot04ReferenceArchitecture.tsx"));
        assertFalse(SceneCodingPolicy.writable("remotion-engine/premium-reference-v7/Shot04ReferenceArchitecture.tsx"));
        assertFalse(ControlGitHubScope.readablePath("remotion-engine/premium-reference-v7/Shot04ReferenceArchitecture.tsx"));
    }
    @Test void simpleProofRuntimeEvidenceIsSeparateAndReadOnly(){
        var files=SceneRuntimeReviewEvidence.SIMPLE_PROOF_PATHS.stream().map(p->new ControlGitHubService.SourceFile(p,ControlGitHubScope.blobSha("// "+p),"// "+p)).toList();
        assertEquals(6,SceneRuntimeReviewEvidence.verifiedSimpleProof(COMMIT,tree(files),files).size());
        assertThrows(IllegalArgumentException.class,()->SceneRuntimeReviewEvidence.verifiedReference(COMMIT,tree(files),files));
        assertThrows(IllegalArgumentException.class,()->SceneRuntimeReviewEvidence.verifiedSimpleProof(COMMIT,tree(files),files.subList(0,5)));
        String p="remotion-engine/premium-reference-v8/Shot04SimpleProof.tsx";
        assertTrue(SceneRuntimeReviewEvidence.allowed(p));assertFalse(SceneCodingPolicy.writable(p));assertFalse(ControlGitHubScope.readablePath(p));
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
