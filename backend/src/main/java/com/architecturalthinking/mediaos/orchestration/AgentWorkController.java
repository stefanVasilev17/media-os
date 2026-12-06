package com.architecturalthinking.mediaos.orchestration;

import com.architecturalthinking.mediaos.system.WorkloadCredentialService;
import com.architecturalthinking.mediaos.system.WorkloadIdentityFilter;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.sql.SQLException;
import java.util.UUID;

/** Agent-side protocol entry point; no model invocation, credentials or result writes. */
@RestController
@ConditionalOnProperty(name = {"mediaos.agent-dispatch.enabled", "mediaos.agent-result.enabled",
        "mediaos.worker-auth.enabled", "mediaos.agent-dispatch.private-producer-enabled"}, havingValue = "true")
public class AgentWorkController {
    private final AgentDispatchService service;
    AgentWorkController(AgentDispatchService service) { this.service = service; }

    @GetMapping("/api/v1/worker/agent-tasks/{requestId}/work")
    public ResponseEntity<AgentDispatchService.Work> work(@PathVariable UUID requestId,
            @RequestParam long pullNumber, HttpServletRequest request) {
        if (!(request.getAttribute(WorkloadIdentityFilter.VERIFIED_WORKER)
                instanceof WorkloadCredentialService.Identity identity)
                || !"AGENT_WORK".equals(identity.scope()) || !requestId.equals(identity.jobId())
                || pullNumber <= 0 || request.getHeader("X-MediaOS-Episode-Id") != null)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Request-bound agent credential required.");
        try {
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.readWork(requestId, pullNumber));
        } catch (AgentTaskLedger.Conflict conflict) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Verified agent work unavailable.");
        } catch (SQLException | IOException unavailable) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Agent work read unavailable.");
        }
    }
}
