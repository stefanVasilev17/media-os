package com.architecturalthinking.mediaos.concept;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.architecturalthinking.mediaos.concept.FeedbackAwareContract.*;

class FeedbackAwareJsonTest {
    private static UUID id(int n){return new UUID(0,n);}
    private final ObjectMapper json=new ObjectMapper();
    private final FeedbackAwareJson contract=new FeedbackAwareJson();
    private FeedbackRevisionService.Packet packet(){
        var p=json.createObjectNode().put("schemaVersion","mediaos.director-feedback-input.v1")
            .put("packetId",id(1).toString()).put("sourceBatch",id(2).toString()).put("sourceRevision",1)
            .put("topic","Payment retry").put("sourceOrigin","MANUAL").put("advisoryOnly",true).putNull("sourceAgentRun");
        var concepts=ConceptFixture.batch(json);
        p.set("concepts",json.valueToTree(concepts));
        var pins=p.putArray("sourcePins");
        for(int i=0;i<3;i++)pins.addObject().put("conceptRevisionId",id(10+i).toString())
            .put("conceptKey",String.valueOf((char)('A'+i))).put("sha256",ConceptContract.hash(json,concepts.get(i)));
        p.putArray("feedback").addObject().put("id",id(6).toString()).put("conceptRevisionId",id(10).toString())
            .put("revision",1).put("conceptKey","A").put("sha256",ConceptContract.hash(json,concepts.getFirst()))
            .put("field","hook").put("severity","MAJOR").put("evidence","Opening lacks a clear conflict")
            .put("correction","Explain uncertainty after a timeout").put("actor","director:synthetic");
        return new FeedbackRevisionService.Packet(id(1),id(2),1,null,ConceptContract.hash(json,p),p,null);
    }
    private FeedbackAwareJson.Handoff handoff(){return contract.input(packet(),id(3),id(4),id(5));}
    private ObjectNode revision(FeedbackAwareJson.Handoff h){
        var r=json.createObjectNode().put("schemaVersion",FeedbackAwareJson.REVISION);
        r.set("binding",json.valueToTree(h.binding()));r.set("concepts",h.input().path("packet").path("concepts").deepCopy());
        ((ObjectNode)r.path("concepts").get(0)).put("hook","The payment succeeds but a timeout makes it look like a failure.");
        var d=h.directives().getFirst();
        r.putArray("changedPaths").add(d.path());
        r.set("journal",json.valueToTree(List.of(new Journal(d.feedbackId(),d.path(),"CHANGED","Explain the conflict",null))));
        return r;
    }
    private ObjectNode qa(FeedbackAwareJson.Handoff h,String digest){
        var q=json.createObjectNode().put("schemaVersion",FeedbackAwareJson.QA).put("revisionSha256",digest)
            .put("recommendation","PASS_ADVISORY").put("globalLearningStatus","NOT_APPROVED");
        q.set("binding",json.valueToTree(h.binding()));var d=h.directives().getFirst();
        q.set("reviews",json.valueToTree(List.of(new Review(d.feedbackId(),d.path(),"RESOLVED","Clearer opening","Director review"))));
        q.putArray("unresolvedFeedbackIds");q.putArray("regressions");q.putArray("learningReviews");
        return q;
    }
    @Test void exactRevisionAndQaRoundTrip()throws Exception{
        var h=handoff();var r=revision(h);var check=contract.revisionCheck(h,r.toString());
        assertFalse(check.deliveryVerified());var q=qa(h,check.revisionSha256());
        var result=contract.validate(h,r.toString(),q.toString());
        assertEquals(1,result.verdict().changedFieldCount());assertFalse(result.verdict().deliveryVerified());
        assertEquals(result,contract.validate(h,r.toString(),q.toString()));
    }
    @Test void changedProtectedFieldAndHiddenEditRejected(){
        var h=handoff();var r=revision(h);((ObjectNode)r.path("concepts").get(0)).put("title","Changed protected title");
        assertThrows(IllegalArgumentException.class,()->contract.revisionCheck(h,r.toString()));
    }
    @Test void tamperedPacketAndCrossContextRejected(){
        var p=packet();((ObjectNode)p.input()).put("topic","Tampered topic");
        assertThrows(IllegalArgumentException.class,()->contract.input(p,id(3),id(4),id(5)));
        var h=handoff();var r=revision(h);var other=contract.input(packet(),id(7),id(4),id(5));
        assertThrows(IllegalArgumentException.class,()->contract.revisionCheck(other,r.toString()));
    }
    @Test void duplicateTrailingAndUnknownFieldsRejected(){
        var h=handoff();var r=revision(h);
        assertThrows(java.io.IOException.class,()->contract.revisionCheck(h,r.toString()+" {}"));
        assertThrows(java.io.IOException.class,()->contract.revisionCheck(h,"{\"schemaVersion\":\"duplicate\","+r.toString().substring(1)));
        r.put("unapprovedField",true);
        assertThrows(java.io.IOException.class,()->contract.revisionCheck(h,r.toString()));
    }
    @Test void qaDigestAndMissingCoverageRejected()throws Exception{
        var h=handoff();var r=revision(h);var digest=contract.revisionCheck(h,r.toString()).revisionSha256();
        var q=qa(h,digest);q.put("revisionSha256","f".repeat(64));
        assertThrows(IllegalArgumentException.class,()->contract.validate(h,r.toString(),q.toString()));
        q.put("revisionSha256",digest).putArray("reviews");
        assertThrows(IllegalArgumentException.class,()->contract.validate(h,r.toString(),q.toString()));
    }
}
