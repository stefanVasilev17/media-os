package com.architecturalthinking.mediaos.orchestration;

import com.architecturalthinking.mediaos.system.WorkloadCredentialService;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.sql.SQLException;
import java.time.Clock;
import java.util.Objects;
import java.util.UUID;

import static com.architecturalthinking.mediaos.orchestration.AgentTaskStateMachine.Status;

/**
 * Candidate outbound bridge using existing V130 transactions.
 * No controller, scheduled bean or automatic credential issuance. The caller must independently
 * authenticate the actual request-bound worker and bind its execution/claim; mailbox data alone
 * cannot construct that authority. No such event-runtime ingress has been established.
 */
final class AgentMailboxV130Adapter {
    private final AgentTaskLedger ledger;
    private final AgentDispatchService service;
    private final AgentDispatchSettings settings;
    private final GitHubPrivateInputReader reader;
    private final GitHubPrivateRequestPort port;
    private final PrivateKey signingKey;
    private final PublicKey trustedKey;
    private final Clock clock;

    AgentMailboxV130Adapter(AgentTaskLedger ledger, AgentDispatchService service, AgentDispatchSettings settings,
            GitHubPrivateInputReader reader, GitHubPrivateRequestPort port,
            PrivateKey signingKey, PublicKey trustedKey, Clock clock) {
        this.ledger=Objects.requireNonNull(ledger); this.service=Objects.requireNonNull(service);
        this.settings=Objects.requireNonNull(settings); this.reader=Objects.requireNonNull(reader);
        this.port=Objects.requireNonNull(port); this.signingKey=Objects.requireNonNull(signingKey);
        this.trustedKey=Objects.requireNonNull(trustedKey); this.clock=Objects.requireNonNull(clock);
    }

    /** For a future trusted polling caller only; never deserialize authenticated identity from a Git file. */
    AgentMailboxGrant.Outcome publish(UUID request, UUID execution, String independentlyAuthenticatedClaim,
            WorkloadCredentialService.Identity authenticated, AgentMailboxGrant.Stage stage, String digest)
            throws IOException, SQLException, GeneralSecurityException {
        var initial = load(request, execution, independentlyAuthenticatedClaim, authenticated);
        var grant = new AgentMailboxGrant.Grant(initial.context(), stage, digest);
        var publisher = new AgentMailboxGrant.Publisher(port, expected -> {
            // Recheck authoritative context, manifest and lineage before touching the durable gate.
            var latest = load(request, execution, independentlyAuthenticatedClaim, authenticated);
            if (!expected.context().equals(latest.context())) return false;
            if (stage == AgentMailboxGrant.Stage.EXECUTION)
                return ledger.claimExecution(latest.authorized(), latest.receipt(), authenticated.credentialId(), execution);
            return ledger.authorizeExecutionResult(request, authenticated.credentialId(), execution, expected.resultSha256());
        }, signingKey, trustedKey, clock);
        return publisher.publish(grant);
    }

    private record Bound(AgentTaskLedger.Authorized authorized, AgentTriggerDelivery.Receipt receipt,
                         AgentMailboxGrant.Context context) {}

    private Bound load(UUID request, UUID execution, String authenticatedClaim, WorkloadCredentialService.Identity identity)
            throws SQLException, IOException {
        Objects.requireNonNull(request); Objects.requireNonNull(execution);
        if (identity == null || !"AGENT_WORK".equals(identity.scope()) || !request.equals(identity.jobId())
                || identity.credentialId() == null || authenticatedClaim == null || !authenticatedClaim.matches("[0-9a-f]{40}"))
            throw new AgentTaskLedger.Conflict("Authenticated request-bound mailbox identity required");
        var authorized = ledger.findAuthorized(request).orElseThrow(() -> new AgentTaskLedger.Conflict("Mailbox task unavailable"));
        var resultContext = ledger.resultContext(request).orElseThrow(() -> new AgentTaskLedger.Conflict("Mailbox receipt unavailable"));
        var task = authorized.prepared().snapshot().task();
        var plan = task.plan();
        var receipt = resultContext.receipt();
        if (!authorized.executionRequired() || !settings.matches(authorized)
                || !authorized.prepared().equals(resultContext.prepared()) || !authorized.scope().equals(resultContext.scope())
                || task.status() != Status.DISPATCHED || !clock.instant().isBefore(plan.deadline()))
            throw new AgentTaskLedger.Conflict("Mailbox task not eligible");
        var work = service.readWork(request, receipt.pullNumber());
        if (!request.equals(work.requestId()) || plan.operation() != work.operation()
                || !work.manifest().equals(authorized.manifest()) || !work.input().equals(authorized.prepared().intent().input())
                || work.fence() != task.fence() || work.pullNumber() != receipt.pullNumber()
                || !settings.privateBase().equals(work.privateBase()))
            throw new AgentTaskLedger.Conflict("Mailbox work changed");
        String claim = reader.verifiedMailboxClaim(settings.privateRepository(), settings.privateRepositoryId(), settings.privateBase(), request, execution);
        if (!authenticatedClaim.equals(claim)) throw new AgentTaskLedger.Conflict("Authenticated mailbox claim changed");
        var manifest = authorized.manifest();
        return new Bound(authorized, receipt, new AgentMailboxGrant.Context(request, plan.batchId(), plan.operation().name(),
                task.fence(), receipt.pullNumber(), settings.privateRepository(), settings.privateRepositoryId(),
                settings.privateBase(), settings.publicRepositoryId(), receipt.headCommit(), receipt.markerBlob(),
                manifest.commit(), manifest.blob(), manifest.sha256(), plan.inputSha256(),
                plan.knowledgeCommit(), plan.contractCommit(), plan.packCommit(), claim, execution,
                identity.credentialId(), plan.deadline()));
    }
}
