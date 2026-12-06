package com.architecturalthinking.mediaos.concept;

import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.*;

class AgentArtifactPinTest {
    private static final String BLOB="13003ae0521bdd960eadfb0cada1fc6ed36e645f";
    private static final String SHA256="cb8daed7b30399a1c3c8b83b3b7bee4b774a30fc389afc1d375e4c23a3cc4ae8";
    private static AgentArtifactPin pin() {
        return new AgentArtifactPin("example/synthetic","a".repeat(40),"results/SYN-1.json",BLOB);
    }
    @Test void matchesIndependentGitAndSha256() {
        byte[] bytes="{\"synthetic\":true}\n".getBytes(StandardCharsets.UTF_8);
        assertEquals(SHA256,pin().verify(bytes));
    }
    @Test void rejectsAlteredBytes() {
        assertThrows(IllegalArgumentException.class,()->pin().verify("{\"synthetic\":false}\n".getBytes(StandardCharsets.UTF_8)));
    }
    @Test void rejectsEmpty() {
        assertThrows(IllegalArgumentException.class,()->pin().verify(new byte[0]));
    }
    @Test void rejectsOversize() {
        assertThrows(IllegalArgumentException.class,()->pin().verify(new byte[AgentArtifactPin.MAX_BYTES+1]));
    }
    @Test void rejectsPathTraversal() {
        assertThrows(IllegalArgumentException.class,()->new AgentArtifactPin("example/synthetic","a".repeat(40),"results/../private.json",BLOB));
    }
    @Test void rejectsBadCommit() {
        assertThrows(IllegalArgumentException.class,()->new AgentArtifactPin("example/synthetic","a".repeat(39),"results/SYN-1.json",BLOB));
    }
    @Test void rejectsBadBlob() {
        assertThrows(IllegalArgumentException.class,()->new AgentArtifactPin("example/synthetic","a".repeat(40),"results/SYN-1.json","not-a-blob"));
    }
}
