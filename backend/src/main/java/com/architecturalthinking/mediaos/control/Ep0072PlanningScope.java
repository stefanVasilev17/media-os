package com.architecturalthinking.mediaos.control;

import com.architecturalthinking.mediaos.system.DirectorIdentity;
import com.architecturalthinking.mediaos.workflow.Ep0072Shot04Timing;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

/** Exact imported package planning scope. Never grants render or episode mutation rights. */
public final class Ep0072PlanningScope {
    public static final UUID PACKAGE_ID = UUID.fromString(Ep0072Shot04Timing.PACKAGE);
    private static final String TASKS = "/api/v1/episodes/" + PACKAGE_ID + "/control/tasks";

    private Ep0072PlanningScope() {}

    public static boolean matches(UUID id) { return PACKAGE_ID.equals(id); }

    public static boolean intakePath(String path) {
        return TASKS.equals(path) || path.matches(java.util.regex.Pattern.quote(TASKS)
                + "/[0-9a-fA-F-]{36}/(?:delegation/(?:preview|apply)|actions/(?:preview-start|start))");
    }

    public static void requireOwner(JdbcClient jdbc, DirectorIdentity.Actor actor) {
        if (jdbc == null || !jdbc.sql("""
                select exists(select 1 from episode_package_import
                where id=:package and episode_key='EP0072' and source_sha256=:source
                  and director_issuer=:issuer and director_subject=:subject)
                """).param("package",PACKAGE_ID).param("source",Ep0072Shot04Timing.SOURCE_SHA)
                .param("issuer",actor.issuer()).param("subject",actor.subject()).query(Boolean.class).single())
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,"EP0072 planning package is unavailable.");
    }
}
