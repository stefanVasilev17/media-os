
package com.architecturalthinking.mediaos.concept;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class ConceptContractTest {
    private final ObjectMapper mapper=new ObjectMapper();
    @Test void objectKeyOrderDoesNotChangeHash() throws Exception {
        assertEquals(ConceptContract.hash(mapper,mapper.readTree("{\"a\":1,\"b\":2}")),
            ConceptContract.hash(mapper,mapper.readTree("{\"b\":2,\"a\":1}")));
    }
    @Test void changedContentChangesHash() throws Exception {
        assertNotEquals(ConceptContract.hash(mapper,mapper.readTree("{\"a\":1}")),
            ConceptContract.hash(mapper,mapper.readTree("{\"a\":2}")));
    }

    @Test void validThreeConceptsAccepted(){
        var concepts=ConceptFixture.batch(mapper);
        assertDoesNotThrow(()->ConceptContract.validateBatch("Payment retry","CHATGPT",concepts));
        for(var c:concepts)assertTrue(ConceptContract.brief(c,ConceptContract.hash(mapper,c)).contains("research required"));
    }
    @Test void duplicateTitlesRejected(){
        var a=ConceptFixture.concept(mapper,"A");
        assertThrows(ResponseStatusException.class,()->ConceptContract.validateConcepts(List.of(a,a,ConceptFixture.concept(mapper,"C"))));
    }
    @Test void invalidScoreAndMediaRejected(){
        var a=ConceptFixture.concept(mapper,"A");
        ((com.fasterxml.jackson.databind.node.ObjectNode)a.get("scores")).put("viewPotential",101);
        assertThrows(ResponseStatusException.class,()->ConceptContract.validateConcepts(List.of(a,ConceptFixture.concept(mapper,"B"),ConceptFixture.concept(mapper,"C"))));
        var media=ConceptFixture.concept(mapper,"A");
        media.put("hook","data:image/png;base64,AAAA");
        assertThrows(ResponseStatusException.class,()->ConceptContract.validateConcepts(List.of(media,ConceptFixture.concept(mapper,"B"),ConceptFixture.concept(mapper,"C"))));
    }
    @Test void missingAlternativesRejected(){
        assertThrows(ResponseStatusException.class,()->ConceptContract.validateConcepts(List.of()));
    }
    @Test void incompleteConceptRejected(){
        assertThrows(ResponseStatusException.class,()->ConceptContract.validateConcepts(List.of(mapper.createObjectNode(),mapper.createObjectNode(),mapper.createObjectNode())));
    }
}
