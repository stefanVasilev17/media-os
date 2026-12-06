package com.architecturalthinking.mediaos.orchestration;

import com.architecturalthinking.mediaos.system.WorkloadCredentialService;
import com.architecturalthinking.mediaos.system.WorkloadIdentityFilter;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.UUID;

/** The callback supplies only a request ID. All result authority stays in the ledger/private reader. */
@RestController
@ConditionalOnProperty(name = {"mediaos.agent-result.enabled", "mediaos.worker-auth.enabled"}, havingValue = "true")
public class AgentResultWakeupController {
    private final AgentResultWakeupService service;

    AgentResultWakeupController(AgentResultWakeupService service) {
        this.service = service;
    }

    @PostMapping("/api/v1/worker/agent-results/{requestId}/wake-up")
    public Map<String, String> wakeUp(@PathVariable UUID requestId, HttpServletRequest request) {
        if (!(request.getAttribute(WorkloadIdentityFilter.VERIFIED_WORKER)
                instanceof WorkloadCredentialService.Identity identity)
                || !"AGENT_RESULT".equals(identity.scope()) || identity.jobId() != null
                || request.getHeader("X-MediaOS-Episode-Id") != null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Scoped result wake-up credential required.");
        }
        if (!(request.getAttribute("MEDIA_OS_CREATION_PREFLIGHT") instanceof Map<?, ?> context)
                || !"AGENT_RESULT_RECEIPT_BOUND".equals(context.get("continuation"))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Verified result continuation required.");
        }
        return Map.of("requestId", requestId.toString(),
                "outcome", service.wakeUp(requestId, identity.credentialId()).name());
    }
}
