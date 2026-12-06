package com.architecturalthinking.mediaos.concept;

import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.function.Consumer;
import static org.junit.jupiter.api.Assertions.*;

class AgentResultContractTest {
    private static final AgentResultContract.PolicyPins POLICY=new AgentResultContract.PolicyPins(
        "a".repeat(40),"b".repeat(40),"c".repeat(40));
    private static AgentResultChainFixture.Chain build(int stage, Consumer<ObjectNode> mutate) throws Exception {
        return AgentResultChainFixture.build(POLICY, List.of("SYN-1", "SYN-2", "SYN-3", "SYN-4"),
                "example/synthetic", java.util.Collections.nCopies(4, "d".repeat(40)), stage, mutate);
    }
    private static void rejects(int stage,Consumer<ObjectNode> mutate) throws Exception {
        var chain=build(stage,mutate);
        assertThrows(IllegalArgumentException.class,chain::validate);
    }
    @Test void acceptsSyntheticChain() throws Exception {
        var e=build(0,n->{}).validate();
        assertEquals(1,e.changedPaths());assertEquals(1,e.findings());assertEquals(1,e.lessons());
        assertEquals(4,e.sha256().size());
    }
    @Test void validatesCompletedPrefixes() throws Exception {
        var c=build(0,n->{});
        assertEquals(1,AgentResultContract.validatePrefix(POLICY,List.of(c.original())).sha256().size());
        assertEquals(1,AgentResultContract.validatePrefix(POLICY,List.of(c.original(),c.review())).findings());
        assertEquals(1,AgentResultContract.validatePrefix(POLICY,List.of(c.original(),c.review(),c.revision())).changedPaths());
        assertThrows(IllegalArgumentException.class,()->AgentResultContract.validatePrefix(POLICY,List.of()));
        assertThrows(IllegalArgumentException.class,()->AgentResultContract.validatePrefix(POLICY,List.of(c.original(),c.original())));
    }
    @Test void rejectsWrongOriginalContract() throws Exception {
        var c=build(1,n->((ObjectNode)n.path("payload").path("concepts").get(0)).put("targetDurationSeconds",719));
        assertThrows(org.springframework.web.server.ResponseStatusException.class,c::validate);
    }
    @Test void rejectsScoreSum() throws Exception {
        rejects(2,n->((ObjectNode)n.path("concepts").get(0)).put("total",81));
    }
    @Test void rejectsOutOfRangeDimension() throws Exception {
        rejects(2,n->((ObjectNode)n.path("concepts").get(0).path("dimensions")).put("shortsPotential",6));
    }
    @Test void rejectsMissingFindingPath() throws Exception {
        rejects(2,n->((ObjectNode)n.path("concepts").get(0).path("findings").get(0)).put("fieldPath","payload.concepts[99].normalPath"));
    }
    @Test void rejectsWrongLineage() throws Exception {
        rejects(3,n->((ObjectNode)n.path("sourceArtifact")).put("commit","e".repeat(40)));
    }
    @Test void rejectsUnloggedChange() throws Exception {
        rejects(3,n->((ObjectNode)n.path("payload").path("concepts").get(1)).put("hook","Unlogged change."));
    }
    @Test void rejectsFakeChange() throws Exception {
        rejects(3,n->((ObjectNode)n.path("correctionJournal").get(0)).putArray("changedPaths").add("payload.concepts[0].hook"));
    }
    @Test void rejectsMissingJournal() throws Exception {
        rejects(3,n->n.putArray("correctionJournal"));
    }
    @Test void rejectsProtectedSourceChange() throws Exception {
        rejects(3,n->((ObjectNode)n.path("payload").path("concepts").get(0).path("sources").get(0)).put("claim","Altered claim."));
    }
    @Test void rejectsAutomaticLearningApproval() throws Exception {
        rejects(3,n->((ObjectNode)n.path("correctionJournal").get(0)).put("globalLearningStatus","APPROVED"));
        rejects(4,n->((ObjectNode)n.path("learningReviews").get(0)).put("globalLearningStatus","APPROVED"));
    }
    @Test void rejectsFalseJavaPass() throws Exception {
        rejects(4,n->n.put("validationStatus","PASS"));
    }
    @Test void rejectsWrongDeltaOrAverage() throws Exception {
        rejects(4,n->((ObjectNode)n.path("concepts").get(0)).put("delta",1));
        rejects(4,n->((ObjectNode)n.path("comparison")).put("revisedAverage",80.01));
    }
    @Test void rejectsMissingLearningOrFinding() throws Exception {
        rejects(4,n->n.putArray("learningReviews"));
        rejects(4,n->n.putArray("findingReviews"));
    }
    @Test void rejectsSourceClaimMismatch() throws Exception {
        rejects(4,n->((ObjectNode)n.path("sourceChecks").get(0)).put("claim","Different claim."));
    }
    @Test void rejectsNonexistentRegressionPath() throws Exception {
        rejects(4,n->n.putArray("regressions").add(AgentResultChainFixture.finding("REG-1","payload.concepts[0].doesNotExist")));
    }
    @Test void rejectsTamperedBytes() throws Exception {
        var chain=build(0,n->{});
        var original=chain.original();
        byte[] altered=original.bytes().clone();altered[0]='[';
        var bad=new AgentResultContract.Input(original.pin(),original.requestId(),altered);
        assertThrows(IllegalArgumentException.class,()->AgentResultContract.validateChain(
            POLICY,bad,chain.review(),chain.revision(),chain.reevaluation()));
    }
}
