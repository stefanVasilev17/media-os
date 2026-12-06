package com.architecturalthinking.mediaos.orchestration;

import com.architecturalthinking.mediaos.concept.AgentArtifactPin;
import com.architecturalthinking.mediaos.concept.AgentResultContract.PolicyPins;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GitHubPrivateRequestPortTest {
    private static final String BASE="a".repeat(40),HEAD="b".repeat(40),TREE="c".repeat(40);
    private final ObjectMapper json=new ObjectMapper();
    private final UUID request=UUID.randomUUID();
    private final String path="requests/"+request+".json",branch="request/"+request;
    private final AgentDispatchSettings settings=new AgentDispatchSettings("example/private",123,BASE,
            "example/public",456,BASE,new PolicyPins(BASE,BASE,BASE));
    private final byte[] bytes="{\"synthetic\":true}".getBytes(StandardCharsets.UTF_8);

    @Test
    void verifiesExactPrivateDiffAndBytesBeforeCreatingOnlyRequestRef() throws Exception {
        var api=new Api(true,false);
        var reader=mock(GitHubPrivateInputReader.class);
        var pin=new AgentRequestIntent.PrivateInput(settings.privateRepository(),HEAD,path,blob(),AgentArtifactPin.verifyGitBlob(blob(),bytes));
        when(reader.readManifest(pin,123)).thenReturn(new AgentDispatchAuthorization.ObservedInput(pin.repository(),true,pin.commit(),pin.path(),pin.blob(),bytes));
        new GitHubPrivateRequestPort(settings,reader,json,api).create(request,bytes);
        assertEquals(List.of("/git/trees","/git/commits","/git/refs"),api.writes);
        assertTrue(api.readbackBeforeRef);
    }

    @Test
    void publicRepositoryOrWrongDiffCannotPublishRequestRef() throws Exception {
        var reader=mock(GitHubPrivateInputReader.class);
        var publicRepo=new Api(false,false);
        assertThrows(IOException.class,()->new GitHubPrivateRequestPort(settings,reader,json,publicRepo).create(request,bytes));
        assertTrue(publicRepo.writes.isEmpty());
        var wrongDiff=new Api(true,true);
        assertThrows(IOException.class,()->new GitHubPrivateRequestPort(settings,reader,json,wrongDiff).create(request,bytes));
        assertEquals(List.of("/git/trees","/git/commits"),wrongDiff.writes);
        verifyNoInteractions(reader);
    }

    @Test
    void mailboxGrantUsesSeparateCreateOnlyNamespaceAndVerifiedPrivateBytes() throws Exception {
        var slot=new AgentMailboxGrant.Slot(request,AgentMailboxGrant.Stage.EXECUTION);
        var api=new Api(true,false,slot.branch(),slot.path());
        var reader=mock(GitHubPrivateInputReader.class);
        when(reader.readMailboxCandidate(settings.privateRepository(),123,HEAD,slot,blob())).thenReturn(bytes);
        var port=new GitHubPrivateRequestPort(settings,reader,json,api);
        port.create(slot,bytes);
        assertEquals(List.of("/git/trees","/git/commits","/git/refs"),api.writes);
        assertTrue(api.readbackBeforeRef);
        var wrongBytes=new Api(true,false,slot.branch(),slot.path());
        when(reader.readMailboxCandidate(settings.privateRepository(),123,HEAD,slot,blob())).thenReturn(new byte[]{1});
        assertThrows(IOException.class,()->new GitHubPrivateRequestPort(settings,reader,json,wrongBytes).create(slot,bytes));
        assertEquals(List.of("/git/trees","/git/commits"),wrongBytes.writes);
        var existing=new Api(true,false,slot.branch(),slot.path());
        existing.existingRef=true;
        assertThrows(IOException.class,()->new GitHubPrivateRequestPort(settings,reader,json,existing).create(slot,bytes));
        assertTrue(existing.writes.isEmpty());
    }

    private String blob() throws Exception {
        var sha=MessageDigest.getInstance("SHA-1");
        sha.update(("blob "+bytes.length+"\0").getBytes(StandardCharsets.US_ASCII));
        return HexFormat.of().formatHex(sha.digest(bytes));
    }

    private final class Api implements GitHubPrivateRequestPort.Api {
        final boolean privateRepo,wrongDiff;
        final List<String> writes=new ArrayList<>();
        boolean readbackBeforeRef, existingRef;
        final String targetBranch,targetPath;
        Api(boolean privateRepo,boolean wrongDiff){this(privateRepo,wrongDiff,branch,path);}
        Api(boolean privateRepo,boolean wrongDiff,String targetBranch,String targetPath){
            this.privateRepo=privateRepo;this.wrongDiff=wrongDiff;this.targetBranch=targetBranch;this.targetPath=targetPath;
        }
        @Override public JsonNode get(String full) throws IOException {
            String route=full.substring("/repos/example/private".length());
            if(route.isEmpty())return json.createObjectNode().put("full_name","example/private")
                    .put("id",123).put("private",privateRepo).put("visibility",privateRepo?"private":"public");
            if(route.equals("/git/matching-refs/heads/"+targetBranch)){
                var refs=json.createArrayNode();
                if(existingRef) refs.addObject().put("ref","refs/heads/"+targetBranch);
                return refs;
            }
            if(route.equals("/git/commits/"+BASE)){
                var result=json.createObjectNode().put("sha",BASE);result.putObject("tree").put("sha",TREE);return result;
            }
            if(route.equals("/git/commits/"+HEAD)){
                var result=json.createObjectNode().put("sha",HEAD);result.putObject("tree").put("sha",TREE);
                result.putArray("parents").addObject().put("sha",BASE);return result;
            }
            if(route.equals("/compare/"+BASE+"..."+HEAD)){
                readbackBeforeRef=true;
                var result=json.createObjectNode().put("status","ahead").put("total_commits",1).put("behind_by",0);
                result.putObject("base_commit").put("sha",BASE);result.putObject("merge_base_commit").put("sha",BASE);
                try {result.putArray("files").addObject().put("filename",wrongDiff?"requests/wrong.json":targetPath)
                            .put("status","added").put("sha",blob());}
                catch(Exception e){throw new IOException(e);}
                return result;
            }
            throw new IOException("Unexpected synthetic read");
        }
        @Override public JsonNode post(String full,JsonNode body) throws IOException {
            String route=full.substring("/repos/example/private".length());writes.add(route);
            return switch(route){
                case "/git/trees" -> {assertEquals(targetPath,body.path("tree").get(0).path("path").asText());yield json.createObjectNode().put("sha",TREE);}
                case "/git/commits" -> json.createObjectNode().put("sha",HEAD);
                case "/git/refs" -> {
                    assertTrue(readbackBeforeRef);assertEquals("refs/heads/"+targetBranch,body.path("ref").asText());
                    var ref=json.createObjectNode().put("ref","refs/heads/"+targetBranch);ref.putObject("object").put("sha",HEAD);yield ref;
                }
                default -> throw new IOException("Unexpected synthetic write");
            };
        }
    }
}
