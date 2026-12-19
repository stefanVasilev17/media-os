package com.architecturalthinking.mediaos.control;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ControlGitHubRecoveryTest {
    private static final String BRANCH="mediaos/m03-task-test", BASE="a".repeat(40), SHA="b".repeat(64);

    private ControlGitHubService.Published row(String state,String commit,Integer pr) {
        return new ControlGitHubService.Published(state,BRANCH,BASE,SHA,commit,pr);
    }

    @Test void onlyExactEmptyUnknownIsRecoverable() {
        var old=row("UNKNOWN",null,null);
        assertTrue(ControlGitHubService.emptyRecoveryCandidate(old,BRANCH,BASE,SHA));
        assertFalse(ControlGitHubService.emptyRecoveryCandidate(old,BRANCH+"-other",BASE,SHA));
        assertFalse(ControlGitHubService.emptyRecoveryCandidate(old,BRANCH,"c".repeat(40),SHA));
        assertFalse(ControlGitHubService.emptyRecoveryCandidate(old,BRANCH,BASE,"c".repeat(64)));
        for(String state:new String[]{"STARTED","COMMITTED","BRANCH_CREATED","PR_OPEN"})
            assertFalse(ControlGitHubService.emptyRecoveryCandidate(row(state,null,null),BRANCH,BASE,SHA));
        assertFalse(ControlGitHubService.emptyRecoveryCandidate(row("UNKNOWN","d".repeat(40),null),BRANCH,BASE,SHA));
        assertFalse(ControlGitHubService.emptyRecoveryCandidate(row("UNKNOWN",null,1),BRANCH,BASE,SHA));
    }

    @Test void remoteAbsenceFailsClosed() throws Exception {
        var json=new ObjectMapper();
        var empty=json.readTree("[]");
        assertTrue(ControlGitHubService.remoteAbsenceConfirmed(404,empty));
        for(int code:new int[]{200,401,403,429,500})
            assertFalse(ControlGitHubService.remoteAbsenceConfirmed(code,empty));
        for(String body:new String[]{"[{}]","{}","null"})
            assertFalse(ControlGitHubService.remoteAbsenceConfirmed(404,json.readTree(body)));
        assertFalse(ControlGitHubService.remoteAbsenceConfirmed(404,null));
    }
}
