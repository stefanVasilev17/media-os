package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.control.ControlAutonomousService;
import com.architecturalthinking.mediaos.system.DirectorIdentity;
import com.architecturalthinking.mediaos.system.RetiredEpisodes;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.UUID;

/** Saved scene versions of one imported package SHOT. */
@RestController
@RequestMapping("/api/v1/episode-packages/{packageId}/shots/{shotKey}/scene-chat/coding-revisions")
public class PackageShotSceneController {
    record Fork(UUID parentRevisionId, Boolean initializeUniversal) {}
    record Forked(UUID id, boolean legacyRender) {}

    private final JdbcClient jdbc;
    private final ControlAutonomousService engineering;

    public PackageShotSceneController(JdbcClient jdbc, ControlAutonomousService engineering) {
        this.jdbc = jdbc;
        this.engineering = engineering;
    }

    @GetMapping
    public SceneHistory codingRevisions(@PathVariable UUID packageId, @PathVariable String shotKey) {
        return engineering.sceneRevisions(shot(packageId, shotKey));
    }

    @PostMapping
    @Transactional
    public Forked codingFork(@PathVariable UUID packageId, @PathVariable String shotKey, @RequestBody Fork request,
                             HttpServletRequest http) {
        UUID auditId = audit(http);
        UUID shot = shot(packageId, shotKey);
        UUID revision = Boolean.TRUE.equals(request.initializeUniversal())
                ? firstPass(shot, request.parentRevisionId(), auditId)
                : fork(shot, request.parentRevisionId(), auditId);
        return new Forked(revision, false);
    }

    private UUID firstPass(UUID shot, UUID parent, UUID auditId) {
        if (parent != null) throw conflict("First-pass creation cannot select a source parent.");
        if (!engineering.packageFirstPassCreationAvailable(shot))
            throw conflict("Verified first-pass package graph creation unavailable.");
        return engineering.initializeFirstPassPackageScene(shot, auditId);
    }

    private UUID fork(UUID shot, UUID parent, UUID auditId) {
        var current = engineering.sceneRevisions(shot).universal();
        if (current != null) {
            if (parent != null || !current.editable()) throw conflict("Current package graph is not editable.");
            return engineering.forkScene(shot, null, auditId);
        }
        if (engineering.packageFirstPassCreationAvailable(shot))
            throw conflict("Verified package graph initialization required. Legacy source coding is disabled.");
        return engineering.forkScene(shot, parent, auditId);
    }

    private UUID shot(UUID packageId, String shotKey) {
        var actor = DirectorIdentity.requireDirector();
        return jdbc.sql("""
                select s.id from episode_package_shot s join episode_package_import p on p.id=s.package_id
                where p.id=:package and s.shot_key=:shot and p.director_issuer=:issuer and p.director_subject=:subject
                  and p.episode_key not in\s""" + RetiredEpisodes.SQL_LIST)
                .param("package", packageId).param("shot", shotKey)
                .param("issuer", actor.issuer()).param("subject", actor.subject())
                .query(UUID.class).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "SHOT not found."));
    }

    private static UUID audit(HttpServletRequest http) {
        DirectorIdentity.requireDirector();
        if (http.getAttribute("MEDIA_OS_CREATION_PREFLIGHT") instanceof Map<?, ?> audit
                && audit.get("auditId") instanceof UUID id) return id;
        throw conflict("Audited Director preflight required.");
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
