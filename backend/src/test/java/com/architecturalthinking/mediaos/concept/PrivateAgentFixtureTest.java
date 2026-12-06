package com.architecturalthinking.mediaos.concept;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Opt-in offline test. Never place private fixtures or pins in a Git working tree.
 * No application context, credentials, database or external calls.
 */
class PrivateAgentFixtureTest {
    private static final ObjectMapper M=new ObjectMapper()
        .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);

    @Test void validatesActualPrivatePilotArtifacts() throws Exception {
        String directory=System.getProperty("mediaos.privateFixtureDir");
        boolean required=Boolean.getBoolean("mediaos.requirePrivateFixtures");
        if(required)assertTrue(directory!=null&&!directory.isBlank(),"Private fixture directory required");
        assumeTrue(directory!=null&&!directory.isBlank(),"Private fixture test not requested");
        Path root=Path.of(directory).toRealPath();
        // Fail closed on any ancestor Git marker; fixtures remain outside the repo.
        for(Path parent=root;parent!=null;parent=parent.getParent())
            assertFalse(Files.exists(parent.resolve(".git")),"Private fixture directory must be outside Git");
        JsonNode manifest=M.readTree(read(root,"pins.json"));
        assertTrue(manifest.isObject()&&manifest.size()==2&&manifest.has("policy")&&manifest.has("artifacts"),"Invalid fixture manifest");
        var policy=M.treeToValue(manifest.get("policy"),AgentResultContract.PolicyPins.class);
        JsonNode refs=manifest.get("artifacts");
        assertTrue(refs.isObject()&&refs.size()==4,"Four trusted artifact pins required");
        var original=load(root,refs,"original","TEST-006");
        var review=load(root,refs,"review","TEST-007");
        var revision=load(root,refs,"revision","TEST-008");
        var reevaluation=load(root,refs,"reevaluation","TEST-009");
        var result=AgentResultContract.validateChain(policy,original,review,revision,reevaluation);
        assertEquals(11,result.changedPaths());
        assertEquals(19,result.findings());
        assertEquals(5,result.lessons());
        assertEquals(Set.of("TEST-006","TEST-007","TEST-008","TEST-009"),result.sha256().keySet());
    }
    private static AgentResultContract.Input load(Path root,JsonNode refs,String key,String expectedId) throws IOException {
        var pin=M.treeToValue(refs.get(key),AgentArtifactPin.class);
        assertNotNull(pin,"Missing trusted artifact pin");
        assertEquals("results/"+expectedId+".json",pin.path(),"Unexpected artifact path");
        return new AgentResultContract.Input(pin,expectedId,read(root,expectedId+".json"));
    }
    private static byte[] read(Path root,String name) throws IOException {
        Path file=root.resolve(name).toRealPath();
        if(!root.equals(file.getParent())||!Files.isRegularFile(file))throw new IOException("Invalid fixture location");
        try(var stream=Files.newInputStream(file)){
            byte[] bytes=stream.readNBytes(AgentArtifactPin.MAX_BYTES+1);
            if(bytes.length==0||bytes.length>AgentArtifactPin.MAX_BYTES)throw new IOException("Invalid fixture size");
            return bytes;
        }
    }
}
