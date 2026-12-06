package com.architecturalthinking.mediaos.orchestration;

import com.architecturalthinking.mediaos.system.WorkloadCredentialService;
import com.architecturalthinking.mediaos.system.WorkloadIdentityFilter;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AgentWorkExecutionControllerTest {
    @Test void onlyExactRequestCredentialMayClaimAndAuthorizeResult() throws Exception {
        var service=mock(AgentDispatchService.class);
        var controller=new AgentWorkController(service);
        UUID id=UUID.randomUUID(), credential=UUID.randomUUID(), execution=UUID.randomUUID();
        var input=new AgentWorkController.ClaimInput(42,execution);
        var request=new MockHttpServletRequest();
        assertEquals(403,assertThrows(ResponseStatusException.class,()->controller.claim(id,input,request)).getStatusCode().value());
        request.setAttribute(WorkloadIdentityFilter.VERIFIED_WORKER,
                new WorkloadCredentialService.Identity(credential,"fixture","AGENT_WORK",UUID.randomUUID()));
        assertEquals(403,assertThrows(ResponseStatusException.class,()->controller.claim(id,input,request)).getStatusCode().value());
        request.setAttribute(WorkloadIdentityFilter.VERIFIED_WORKER,
                new WorkloadCredentialService.Identity(credential,"fixture","AGENT_WORK",id));
        assertEquals(409,assertThrows(ResponseStatusException.class,()->controller.claim(id,input,request)).getStatusCode().value());
        verifyNoInteractions(service);
        request.setAttribute("MEDIA_OS_CREATION_PREFLIGHT",Map.of("continuation","AGENT_WORK_RECEIPT_BOUND"));
        when(service.claimWork(id,42,credential,execution))
                .thenReturn(new AgentDispatchService.ExecutionGrant(false,execution,null));
        assertFalse(controller.claim(id,input,request).getBody().acquired());
        assertNull(controller.claim(id,input,request).getBody().work());
        String digest="a".repeat(64);
        when(service.authorizeResult(id,credential,execution,digest)).thenReturn(true,false);
        var result=new AgentWorkController.ResultAuthorizationInput(execution,digest);
        assertEquals(Map.of("authorized",true,"newAuthorization",true),controller.authorizeResult(id,result,request).getBody());
        assertEquals(Map.of("authorized",true,"newAuthorization",false),controller.authorizeResult(id,result,request).getBody());
        assertEquals(400,assertThrows(ResponseStatusException.class,()->controller.authorizeResult(id,
                new AgentWorkController.ResultAuthorizationInput(execution,"bad"),request)).getStatusCode().value());
    }
}
