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
        "mediaos.worker-auth.enabled", "mediaos.agent-dispatch.private-producer-enabled",
        "mediaos.agent-dispatch.work-execution-enabled"}, havingValue = "true")
public class AgentWorkController {
    private final AgentDispatchService service;
    AgentWorkController(AgentDispatchService service) { this.service = service; }

    public record ClaimInput(long pullNumber, UUID executionId) {}
    public record ResultAuthorizationInput(UUID executionId, String sha256) {}

    @PostMapping("/api/v1/worker/agent-tasks/{requestId}/claim")
    public ResponseEntity<AgentDispatchService.ExecutionGrant> claim(@PathVariable UUID requestId,
            @RequestBody ClaimInput input, HttpServletRequest request) {
        var identity = requireExecutionIdentity(requestId,request);
        if(input==null || input.pullNumber()<=0 || input.executionId()==null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Exact execution identity required.");
        try {
            var grant=service.claimWork(requestId,input.pullNumber(),identity.credentialId(),input.executionId());
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(grant);
        } catch(AgentTaskLedger.Conflict conflict) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Execution claim unavailable.");
        } catch(SQLException | IOException unavailable) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Execution claim not confirmed; do not execute.");
        }
    }

    @PostMapping("/api/v1/worker/agent-tasks/{requestId}/result-authorization")
    public ResponseEntity<java.util.Map<String,Boolean>> authorizeResult(@PathVariable UUID requestId,
            @RequestBody ResultAuthorizationInput input, HttpServletRequest request) {
        var identity=requireExecutionIdentity(requestId,request);
        if(input==null || input.executionId()==null || input.sha256()==null || !input.sha256().matches("[0-9a-f]{64}"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Exact execution and result digest required.");
        try {
            boolean created=service.authorizeResult(requestId,identity.credentialId(),input.executionId(),input.sha256());
            return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                    .body(java.util.Map.of("authorized",true,"newAuthorization",created));
        } catch(AgentTaskLedger.Conflict conflict) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Execution result authorization unavailable.");
        } catch(SQLException unavailable) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Result authorization not confirmed.");
        }
    }

    private static WorkloadCredentialService.Identity requireExecutionIdentity(UUID requestId,HttpServletRequest request) {
        if (!(request.getAttribute(WorkloadIdentityFilter.VERIFIED_WORKER)
                instanceof WorkloadCredentialService.Identity identity)
                || !"AGENT_WORK".equals(identity.scope()) || !requestId.equals(identity.jobId())
                || request.getHeader("X-MediaOS-Episode-Id")!=null)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Request-bound agent credential required.");
        if (!(request.getAttribute("MEDIA_OS_CREATION_PREFLIGHT") instanceof java.util.Map<?,?> context)
                || !"AGENT_WORK_RECEIPT_BOUND".equals(context.get("continuation")))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Verified execution continuation required.");
        return identity;
    }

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
