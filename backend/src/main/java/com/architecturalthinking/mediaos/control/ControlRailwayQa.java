package com.architecturalthinking.mediaos.control;

import com.fasterxml.jackson.databind.JsonNode;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/** Historical V164 adapter, not a runtime bean or part of the V165 release path. */
class ControlRailwayQa {
    private static final String REPO = "stefanVasilev17/media-os";
    private static final String PRODUCTION_PROJECT = "a2b47ba1-385e-4410-93ee-b2198492b724";
    private static final String CONFIG = "/railway.qa.json";
    private static final String DOCKERFILE = "Dockerfile.mediaos-cloud-release-verification";
    private static final Set<String> ACTIVE = Set.of("INITIALIZING", "QUEUED", "WAITING", "NEEDS_APPROVAL", "BUILDING", "DEPLOYING");
    private static final Set<String> TERMINAL = Set.of("SUCCESS", "FAILED", "CRASHED", "REMOVED", "SKIPPED", "SLEEPING");
    private static final Pattern RECEIPT = Pattern.compile("(?:#[0-9]+ [0-9.]+ )?MEDIAOS_QA_V1 ([0-9a-f]{40}) (MAVEN|FRONTEND) (PASSED|FAILED)");
    private final String project, environment, service;
    private final boolean configured;
    private final Api api;

    @FunctionalInterface
    interface Api { JsonNode request(String query, Map<String,String> variables); }
    record Result(String state, String maven, String frontend) {}

    ControlRailwayQa(String project, String environment, String service, String backendProject, boolean hasToken, Api api) {
        this.project = project;
        this.environment = environment;
        this.service = service;
        this.api = api;
        configured = hasToken && uuid(project) && uuid(environment) && uuid(service)
                && uuid(backendProject) && !project.equals(backendProject) && !PRODUCTION_PROJECT.equals(project);
    }

    boolean available() { return configured; }
    static boolean verifierPresent(Map<String,String> tree) {
        return regularBlob(tree.get(CONFIG.substring(1))) && regularBlob(tree.get(DOCKERFILE));
    }
    private static boolean regularBlob(String ref) {
        return ref != null && ref.matches("100644:blob:[0-9a-f]{40}");
    }
    String target() { return project + "/" + environment + "/" + service; }

    void verifyTarget() {
        require(available());
        var data = api.request("""
            query QaTarget($projectId: String!, $environmentId: String!, $serviceId: String!) {
              projectToken { projectId environmentId }
              environment(id: $environmentId, projectId: $projectId) {
                projectId id
                serviceInstances(first: 2) { edges { node { serviceId } } }
                volumeInstances(first: 1) { edges { node { id } } }
              }
              serviceInstance(environmentId: $environmentId, serviceId: $serviceId) {
                environmentId serviceId source { repo image }
                rootDirectory railwayConfigFile dockerfilePath buildCommand startCommand healthcheckPath cronSchedule
                preDeployCommand domains { serviceDomains { domain } customDomains { domain } }
                latestDeployment { status }
              }
              serviceInstanceAutoDeployStatus(projectId: $projectId, environmentId: $environmentId, serviceId: $serviceId) { enabled }
              variables(projectId: $projectId, environmentId: $environmentId, serviceId: $serviceId, unrendered: true)
            }
            """, targetVariables());
        var token = data.path("projectToken");
        var env = data.path("environment");
        var services = env.path("serviceInstances").path("edges");
        var instance = data.path("serviceInstance");
        var source = instance.path("source");
        var domains = instance.path("domains");
        var variables = data.path("variables");
        var auto = data.path("serviceInstanceAutoDeployStatus").path("enabled");
        var deployment = instance.path("latestDeployment");
        var pre = instance.path("preDeployCommand");
        String root = instance.path("rootDirectory").asText("");
        require(project.equals(token.path("projectId").asText()) && environment.equals(token.path("environmentId").asText())
                && project.equals(env.path("projectId").asText()) && environment.equals(env.path("id").asText())
                && services.isArray() && services.size() == 1 && service.equals(services.path(0).path("node").path("serviceId").asText())
                && emptyArray(env.path("volumeInstances").path("edges"))
                && environment.equals(instance.path("environmentId").asText()) && service.equals(instance.path("serviceId").asText())
                && REPO.equals(source.path("repo").asText()) && blank(source, "image")
                && (root.isEmpty() || "/".equals(root)) && CONFIG.equals(instance.path("railwayConfigFile").asText())
                && (blank(instance, "dockerfilePath") || DOCKERFILE.equals(instance.path("dockerfilePath").asText()))
                && blank(instance, "buildCommand") && blank(instance, "startCommand") && blank(instance, "healthcheckPath")
                && blank(instance, "cronSchedule") && (pre.isNull() || (pre.isArray() && pre.isEmpty()))
                && emptyArray(domains.path("serviceDomains")) && emptyArray(domains.path("customDomains"))
                && auto.isBoolean() && !auto.asBoolean()
                && variables.isObject() && variables.size() == 1 && "1".equals(variables.path("MEDIAOS_AUTONOMOUS_QA").asText())
                && (deployment.isNull() || TERMINAL.contains(deployment.path("status").asText())));
    }

    String dispatch(String commit) {
        require(available() && sha(commit));
        var result = api.request("""
            mutation QaDeploy($environmentId: String!, $serviceId: String!, $commitSha: String!) {
              serviceInstanceDeployV2(environmentId: $environmentId, serviceId: $serviceId, commitSha: $commitSha)
            }
            """, Map.of("environmentId",environment,"serviceId",service,"commitSha",commit));
        String id = result.path("serviceInstanceDeployV2").asText();
        require(uuid(id));
        return id;
    }

    Result result(String id, String commit) {
        require(available() && uuid(id) && sha(commit));
        var deployment = api.request("""
            query QaDeployment($id: String!) {
              deployment(id: $id) { id projectId environmentId serviceId status meta }
            }
            """, Map.of("id",id)).path("deployment");
        require(id.equals(deployment.path("id").asText()) && project.equals(deployment.path("projectId").asText())
                && environment.equals(deployment.path("environmentId").asText()) && service.equals(deployment.path("serviceId").asText()));
        String status = deployment.path("status").asText();
        if (ACTIVE.contains(status)) return new Result("PENDING",null,null);
        require(TERMINAL.contains(status) && commit.equals(deployment.path("meta").path("commitHash").asText()));
        var logs = api.request("""
            query QaBuildLogs($id: String!) {
              buildLogs(deploymentId: $id, limit: 500) { message }
            }
            """, Map.of("id",id)).path("buildLogs");
        return evidence(status, commit, logs);
    }

    static Result evidence(String status, String commit, JsonNode logs) {
        require(sha(commit) && logs.isArray());
        var results = new java.util.HashMap<String,String>();
        for (var log : logs) {
            var m = RECEIPT.matcher(log.path("message").asText().strip());
            if (!m.matches()) continue;
            require(commit.equals(m.group(1)) && results.putIfAbsent(m.group(2), m.group(3)) == null);
        }
        String maven = results.getOrDefault("MAVEN","NOT_RUN"), frontend = results.getOrDefault("FRONTEND","NOT_RUN");
        if ("SUCCESS".equals(status) || "SLEEPING".equals(status)) {
            // Railway can acknowledge the deployment before logs arrive. Keep polling until the deadline.
            return "PASSED".equals(maven) && "PASSED".equals(frontend) ? new Result("PASSED",maven,frontend)
                    : new Result("PENDING",null,null);
        }
        // A failed deployment remains a failure even if the build ran both suites successfully.
        if ("FAILED".equals(status) && !results.isEmpty()) return new Result("FAILED",maven,frontend);
        if ("FAILED".equals(status)) return new Result("PENDING",null,null); // allow failure logs to arrive
        require(TERMINAL.contains(status));
        return new Result("FAILED",maven,frontend);
    }

    private Map<String,String> targetVariables() {
        return Map.of("projectId",project,"environmentId",environment,"serviceId",service);
    }
    private static boolean blank(JsonNode node, String key) {
        var value = node.path(key);
        return value.isNull() || (value.isTextual() && value.asText().isBlank());
    }
    private static boolean emptyArray(JsonNode node) { return node.isArray() && node.isEmpty(); }
    private static boolean uuid(String value) {
        return value != null && value.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
    }
    private static boolean sha(String value) { return value != null && value.matches("[0-9a-f]{40}"); }
    private static void require(boolean condition) {
        if (!condition) throw new IllegalStateException("Railway QA safety or evidence check did not pass.");
    }
    private static Api http(String token) {
        var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NEVER).build();
        return (query, variables) -> {
            try {
                var request = HttpRequest.newBuilder(URI.create("https://backboard.railway.com/graphql/v2"))
                        .timeout(Duration.ofSeconds(20)).header("Project-Access-Token", token).header("Content-Type","application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(ControlAutonomousPolicy.json(Map.of("query",query,"variables",variables)))).build();
                var response = client.send(request, HttpResponse.BodyHandlers.ofString());
                require(response.statusCode() == 200);
                var json = ControlAutonomousPolicy.JSON.readTree(response.body());
                require(!json.has("errors") && json.path("data").isObject());
                return json.path("data");
            } catch (InterruptedException failure) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Railway QA request interrupted.");
            } catch (IOException failure) {
                throw new IllegalStateException("Railway QA response was not confirmed.");
            }
        };
    }
}
