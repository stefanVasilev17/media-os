package com.architecturalthinking.mediaos.orchestration;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.CacheControl;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Map;
import java.util.UUID;

import static com.architecturalthinking.mediaos.orchestration.AgentTaskStateMachine.*;

@RestController
@RequestMapping("/api/v1/concept-batches/{batchId}/agent-tasks")
@ConditionalOnProperty(name = {"mediaos.agent-dispatch.enabled", "mediaos.agent-result.enabled",
        "mediaos.worker-auth.enabled"}, havingValue = "true")
public class AgentDispatchController {
    private final AgentDispatchService service;

    AgentDispatchController(AgentDispatchService service) {
        this.service = service;
    }

    public record DispatchInput(UUID requestId, Operation operation, boolean confirmDispatch, String topic) {
        public DispatchInput(UUID requestId, Operation operation, boolean confirmDispatch) {
            this(requestId, operation, confirmDispatch, null);
        }
    }

    @GetMapping("/capability")
    public Map<String, Boolean> capability() {
        com.architecturalthinking.mediaos.system.DirectorIdentity.requireDirector();
        return Map.of("automaticStaging", service.automaticStagingEnabled());
    }
    public record TaskView(UUID requestId, UUID batchId, Operation operation, Status status, long version,
                           Failure failure, boolean contractValidated, boolean resultConflict,
                           boolean executionRequired, boolean executionClaimed, boolean resultAuthorized) {}

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public TaskView prepare(@PathVariable UUID batchId, @RequestBody DispatchInput input, HttpServletRequest request) {
        if (input == null || input.requestId() == null || input.operation() == null || !input.confirmDispatch()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Explicit Director dispatch confirmation required.");
        }
        if (!(request.getAttribute("MEDIA_OS_CREATION_PREFLIGHT") instanceof Map<?, ?> context)
                || !Boolean.TRUE.equals(context.get("passed")) || !(context.get("auditId") instanceof UUID auditId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Audited Director preflight required.");
        }
        try {
            return view(service.prepare(batchId, input.requestId(), input.operation(), auditId, input.topic()));
        } catch (AgentTaskLedger.Conflict conflict) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Agent task or predecessor identity conflict.");
        } catch (IOException unavailable) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Trusted private input is unavailable.");
        } catch (SQLException unavailable) {
            if ("23505".equals(unavailable.getSQLState())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "An agent operation already exists for this batch.");
            }
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Agent task admission unavailable.");
        }
    }

    @GetMapping
    public java.util.List<TaskView> list(@PathVariable UUID batchId) {
        try {
            var result = new java.util.ArrayList<TaskView>();
            for (var task : service.list(batchId)) result.add(view(task));
            return java.util.List.copyOf(result);
        } catch (SQLException unavailable) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Agent tasks unavailable.");
        }
    }

    @GetMapping("/{requestId}")
    public TaskView get(@PathVariable UUID batchId, @PathVariable UUID requestId) {
        try {
            return view(service.read(batchId, requestId));
        } catch (AgentTaskLedger.Conflict conflict) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Agent task not found.");
        } catch (SQLException unavailable) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Agent task read unavailable.");
        }
    }

    @GetMapping(value = "/{requestId}/result", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<byte[]> result(@PathVariable UUID batchId, @PathVariable UUID requestId) {
        try {
            return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                    .contentType(MediaType.APPLICATION_JSON).body(service.readResult(batchId, requestId));
        } catch (AgentTaskLedger.Conflict conflict) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No current verified result for this task.");
        } catch (IOException | SQLException unavailable) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Verified result read unavailable.");
        }
    }

    private TaskView view(AgentTaskLedger.Authorized authorized) throws SQLException {
        Task task = authorized.prepared().snapshot().task();
        Plan plan = task.plan();
        boolean conflict = service.hasResultConflict(plan.requestId());
        var progress=authorized.executionRequired()?service.executionProgress(plan.requestId())
                :new AgentTaskLedger.ExecutionProgress(false,false);
        return new TaskView(plan.requestId(), plan.batchId(), plan.operation(), task.status(),
                task.version(), task.failure(), task.status() == Status.CONTRACT_VALIDATED && !conflict, conflict,
                authorized.executionRequired(),progress.claimed(),progress.resultAuthorized());
    }
}
