
package com.architecturalthinking.mediaos.concept;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;

public final class ConceptFixture {
    public static ObjectNode concept(ObjectMapper m,String suffix) {
        ObjectNode c=m.createObjectNode();
        c.put("schemaVersion","mediaos.concept.v1").put("channelKey","architectural-thinking")
          .put("policyReference",ConceptContract.POLICY).put("title","Payment conflict "+suffix)
          .put("hook","A payment succeeds but the response is lost.")
          .put("centralQuestion","What happens to the transaction?")
          .put("viewerPromise","Understand the difference between response and commit.")
          .put("architecturalConflict","Distributed decision "+suffix)
          .put("humanBusinessConsequence","The customer may retry an uncertain payment.")
          .put("normalPath","Client to service to transaction store.")
          .put("failurePath","Commit followed by a lost response.")
          .put("effort","Illustrative concept; review sources before production.")
          .put("thumbnailConcept","Two receipts and a single payment.")
          .put("seriesRole","DEPTH").put("targetDurationSeconds",720);
        c.putArray("storyOutline").add("Start payment").add("Commit transaction").add("Lose response");
        c.putArray("ahaMoments").add("Timeout is not rollback").add("Retries need identity").add("Store decision outcome");
        c.putArray("architectureNodes").add("Payment Service").add("Database");
        c.putArray("assumptions").add("Illustrative architecture");
        c.putArray("openQuestions").add("Verify provider behavior.");
        c.putArray("risks");c.putArray("relatedEpisodeReferences");c.putArray("sources");
        c.putArray("componentCandidates").addObject().put("name","Database").put("status","UNKNOWN");
        var shorts=c.putArray("shorts");
        for(String kind:List.of("PARADOX","MECHANISM","TRADE_OFF"))
            shorts.addObject().put("type",kind).put("hook","Hook "+kind).put("mechanism","Show "+kind)
                .put("payoff","Explain "+kind).put("verticalIntent","Native 9:16");
        var scores=c.putObject("scores");
        for(String k:List.of("viewPotential","premiumAudienceFit","visualStorytelling","engineeringDepth"))scores.putNull(k);
        scores.put("rationale","No observed analytics.").put("confidence","UNKNOWN");
        return c;
    }
    static List<JsonNode> batch(ObjectMapper m){return List.of(concept(m,"A"),concept(m,"B"),concept(m,"C"));}
}
