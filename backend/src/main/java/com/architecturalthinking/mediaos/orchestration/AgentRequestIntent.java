package com.architecturalthinking.mediaos.orchestration;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.UUID;
import static com.architecturalthinking.mediaos.orchestration.AgentTaskStateMachine.*;

/** Immutable dispatch intent, not authorization or evidence of remote dispatch.
 * Private input must already have been independently verified by a trusted caller.
 * The public marker is an opaque candidate protocol, not an activated automation.
 */
public record AgentRequestIntent(UUID requestId, Operation operation, PrivateInput input,
                                 String publicRepository, String publicBaseCommit) {
    public record PrivateInput(String repository, String commit, String path, String blob, String sha256) {
        public PrivateInput {
            check(repo(repository) && hex(commit,40) && hex(blob,40) && hex(sha256,64),"Invalid private input pin");
            check(path!=null && path.matches("(?:requests|results)/[A-Za-z0-9_-]{1,100}\\.json"),"Invalid private input path");
        }
    }
    public AgentRequestIntent {
        Objects.requireNonNull(requestId);Objects.requireNonNull(operation);Objects.requireNonNull(input);
        check(repo(publicRepository) && hex(publicBaseCommit,40),"Invalid public trigger target");
        check(!publicRepository.equalsIgnoreCase(input.repository()),"Private and public repositories must differ");
    }
    public void verifyPlan(Plan plan) {
        Objects.requireNonNull(plan);
        check(requestId.equals(plan.requestId()) && operation==plan.operation() && plan.attempt()==1
            && input.sha256().equals(plan.inputSha256()) && input.repository().equals(plan.target().repository())
            && !input.path().equals(plan.target().path()),"Dispatch intent does not bind to plan");
    }
    public String publicBranch(){return "agent-requests/"+requestId;}
    public String publicPath(){return "docs/engineering/agent-requests/"+requestId+".json";}
    public String publicTitle(){return "MEDIAOS-AGENT "+requestId;}
    public byte[] publicMarker(){
        return publicMarker(requestId, operation).getBytes(StandardCharsets.UTF_8);
    }
    static String publicMarker(UUID requestId, Operation operation) {
        return "{\"requestId\":\"" + requestId + "\",\"operation\":\"" + operation.name() + "\"}\n";
    }
    private static boolean repo(String s){return s!=null && s.length()<=256 && s.matches("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$");}
    private static boolean hex(String s,int size){return s!=null&&s.length()==size&&s.matches("[0-9a-f]+");}
    private static void check(boolean ok,String message){if(!ok)throw new IllegalArgumentException(message);}
}
