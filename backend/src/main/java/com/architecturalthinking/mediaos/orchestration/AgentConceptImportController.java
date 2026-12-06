package com.architecturalthinking.mediaos.orchestration;

import com.architecturalthinking.mediaos.concept.ConceptStudioService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Connect verified agent results to the existing, explicitly approved Concept Studio workflow. */
@RestController
@RequestMapping("/api/v1/concept-batches")
@ConditionalOnProperty(name = {"mediaos.agent-dispatch.enabled", "mediaos.agent-result.enabled",
        "mediaos.worker-auth.enabled", "mediaos.agent-dispatch.private-producer-enabled",
        "mediaos.concept-studio.enabled"}, havingValue = "true")
public class AgentConceptImportController {
    private final AgentDispatchService agents;
    private final ConceptStudioService concepts;
    AgentConceptImportController(AgentDispatchService agents, ConceptStudioService concepts) {
        this.agents = agents;
        this.concepts = concepts;
    }

    @GetMapping("/agent-runs")
    public ResponseEntity<List<UUID>> runs() {
        try {
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(agents.recentBatches());
        } catch (SQLException unavailable) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Agent runs unavailable.");
        }
    }

    public record ImportInput(UUID sourceRequestId, UUID qaRequestId, boolean confirmImport) {}

    @PostMapping("/{batchId}/agent-tasks/import")
    public ResponseEntity<Map<String,Object>> importDraft(@PathVariable UUID batchId,
            @RequestBody ImportInput input, HttpServletRequest request) {
        if (input == null || input.sourceRequestId() == null || input.qaRequestId() == null || !input.confirmImport())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Explicit Director draft import required.");
        if (!(request.getAttribute("MEDIA_OS_CREATION_PREFLIGHT") instanceof Map<?,?> context)
                || !Boolean.TRUE.equals(context.get("passed")) || !(context.get("auditId") instanceof UUID auditId))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Audited Director preflight required.");
        try {
            byte[] source=agents.readResult(batchId,input.sourceRequestId());
            byte[] qa=agents.readResult(batchId,input.qaRequestId());
            var result=concepts.importAgentDraft(batchId,input.sourceRequestId(),source,input.qaRequestId(),qa,auditId);
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(result);
        } catch (AgentTaskLedger.Conflict conflict) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Current verified agent evidence required.");
        } catch (IOException | SQLException unavailable) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Verified result import unavailable.");
        }
    }
}
