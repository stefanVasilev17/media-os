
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
    @Test void missingAlternativesRejected(){
        assertThrows(ResponseStatusException.class,()->ConceptContract.validateConcepts(List.of()));
    }
    @Test void incompleteConceptRejected(){
        assertThrows(ResponseStatusException.class,()->ConceptContract.validateConcepts(List.of(mapper.createObjectNode(),mapper.createObjectNode(),mapper.createObjectNode())));
    }
}
