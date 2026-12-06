package com.architecturalthinking.mediaos.orchestration;

import com.architecturalthinking.mediaos.system.WorkloadCredentialService;
import com.architecturalthinking.mediaos.system.WorkloadIdentityFilter;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AgentWorkControllerTest {
    @Test
    void rejectsSignalCredentialForeignRequestAndMissingIdentityBeforeReadingWork() {
        var service=mock(AgentDispatchService.class);
        var controller=new AgentWorkController(service);
        UUID id=UUID.randomUUID(),credential=UUID.randomUUID();
        var request=new MockHttpServletRequest();
        assertEquals(HttpStatus.FORBIDDEN,assertThrows(ResponseStatusException.class,
                ()->controller.work(id,42,request)).getStatusCode());
        request.setAttribute(WorkloadIdentityFilter.VERIFIED_WORKER,
                new WorkloadCredentialService.Identity(credential,"synthetic","AGENT_RESULT",null));
        assertEquals(HttpStatus.FORBIDDEN,assertThrows(ResponseStatusException.class,
                ()->controller.work(id,42,request)).getStatusCode());
        request.setAttribute(WorkloadIdentityFilter.VERIFIED_WORKER,
                new WorkloadCredentialService.Identity(credential,"synthetic","AGENT_WORK",UUID.randomUUID()));
        assertEquals(HttpStatus.FORBIDDEN,assertThrows(ResponseStatusException.class,
                ()->controller.work(id,42,request)).getStatusCode());
        verifyNoInteractions(service);
    }

    @Test
    void exactScopeStillRequiresVerifiedReceipt() throws Exception {
        var service=mock(AgentDispatchService.class);
        var controller=new AgentWorkController(service);
        UUID id=UUID.randomUUID();
        var request=new MockHttpServletRequest();
        request.setAttribute(WorkloadIdentityFilter.VERIFIED_WORKER,
                new WorkloadCredentialService.Identity(UUID.randomUUID(),"synthetic","AGENT_WORK",id));
        when(service.readWork(id,42)).thenThrow(new AgentTaskLedger.Conflict("Synthetic missing receipt"));
        assertEquals(HttpStatus.CONFLICT,assertThrows(ResponseStatusException.class,
                ()->controller.work(id,42,request)).getStatusCode());
        verify(service).readWork(id,42);
    }
}
