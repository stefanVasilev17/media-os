package com.architecturalthinking.mediaos.orchestration;

import com.architecturalthinking.mediaos.concept.ConceptCorrectionHistory;
import com.architecturalthinking.mediaos.system.DirectorIdentity;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.UUID;

/** Default-off, Director-only advisory history. No state transition, import, approval or learning activation. */
@RestController
@RequestMapping("/api/v1/concept-batches/{batchId}/agent-tasks/correction-history")
@ConditionalOnProperty(name = {"mediaos.agent-dispatch.enabled", "mediaos.agent-result.enabled",
        "mediaos.worker-auth.enabled", "mediaos.concept-studio.enabled",
        "mediaos.concept-correction-history.enabled"}, havingValue = "true")
public class AgentCorrectionHistoryController {
    private final ConceptCorrectionHistory.EvidencePort port;

    AgentCorrectionHistoryController(AgentDispatchService service) {
        this.port = new AgentCorrectionHistoryReader(service);
    }

    @GetMapping
    public ResponseEntity<ConceptCorrectionHistory.View> history(@PathVariable UUID batchId) {
        DirectorIdentity.requireDirector();
        try {
            return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                    .body(ConceptCorrectionHistory.read(batchId, port));
        } catch (AgentTaskLedger.Conflict | IllegalArgumentException invalid) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Current validated concept correction history unavailable.");
        } catch (IOException unavailable) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Concept correction history read unavailable.");
        }
    }
}
