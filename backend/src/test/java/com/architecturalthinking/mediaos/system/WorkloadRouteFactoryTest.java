package com.architecturalthinking.mediaos.system;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class WorkloadRouteFactoryTest {
    private static final String PREFIX = "/api/v1/remotion/renders/worker/";
    private static final String RENDER = "12345678-1234-4123-8123-123456789abc";
    private static final String SOURCE = "87654321-4321-4432-8432-cba987654321";
    private static final WorkloadRoute CPU = new WorkloadRoute("REMOTION_CPU", null);

    @Test
    void verificationWorkerHasOnlyExactClaimAndResultSubmissionRoutes() {
        var verification=new WorkloadRoute("VERIFICATION",null);
        var run="12345678-1234-4123-8123-123456789abc";
        var claim="/api/v1/worker/verification/claim";
        var complete="/api/v1/worker/verification/"+run+"/complete";
        assertEquals(verification,WorkloadRoute.resolve("POST",claim));
        assertEquals(verification,WorkloadRoute.resolve("POST",complete));
        assertNull(WorkloadRoute.resolve("GET",claim));
        assertNull(WorkloadRoute.resolve("GET",complete));
        assertNull(WorkloadRoute.resolve("PUT",complete));
        assertNull(WorkloadRoute.resolve("POST",complete+"/extra"));
        assertNull(WorkloadRoute.resolve("POST",
                "/api/v1/worker/verification/invalid/complete"));
        assertNull(WorkloadRoute.resolve("POST",
                "/api/v1/worker/verification/"+run+"/cancel"));
    }

    @Test
    void factoryCapabilityRequiresPostAndScopedCpuWorkerIdentity() {
        assertEquals(CPU, WorkloadRoute.resolve("POST", PREFIX + "factory-capability"));
        assertEquals(CPU, WorkloadRoute.resolve(PREFIX + "factory-capability"));
        assertNull(WorkloadRoute.resolve("GET", PREFIX + "factory-capability"));
        assertNull(WorkloadRoute.resolve("PUT", PREFIX + "factory-capability"));
        assertNull(WorkloadRoute.resolve("POST", PREFIX + "factory-capability/extra"));
    }

    @Test
    void selectedVoiceAllowsOnlyExactRenderGet() {
        String path = PREFIX + RENDER + "/factory-selected-voice";
        assertEquals(CPU, WorkloadRoute.resolve("GET", path));
        assertEquals(CPU, WorkloadRoute.resolve(path));
        assertNull(WorkloadRoute.resolve("POST", path));
        assertNull(WorkloadRoute.resolve("DELETE", path));
        assertNull(WorkloadRoute.resolve("GET", PREFIX + "not-a-uuid/factory-selected-voice"));
        assertNull(WorkloadRoute.resolve("GET", path + "/extra"));
    }

    @Test
    void approvedFactorySourceRequiresTwoValidUuidSegmentsAndGet() {
        String path = PREFIX + RENDER + "/factory-source/" + SOURCE;
        assertEquals(CPU, WorkloadRoute.resolve("GET", path));
        assertEquals(CPU, WorkloadRoute.resolve(path));
        assertEquals(CPU, WorkloadRoute.resolve("GET",
                PREFIX + RENDER + "/factory-source/" + SOURCE.toUpperCase()));
        assertNull(WorkloadRoute.resolve("POST", path));
        assertNull(WorkloadRoute.resolve("PUT", path));
        assertNull(WorkloadRoute.resolve("GET", PREFIX + RENDER + "/factory-source/"));
        assertNull(WorkloadRoute.resolve("GET", PREFIX + RENDER + "/factory-source/invalid"));
        assertNull(WorkloadRoute.resolve("GET", PREFIX + RENDER + "/factory-source/" + SOURCE + "/extra"));
        assertNull(WorkloadRoute.resolve("GET", PREFIX + "invalid/factory-source/" + SOURCE));
        assertNull(WorkloadRoute.resolve("GET", PREFIX + RENDER + "/factory-source/" + SOURCE + "%2Fextra"));
    }

    @Test
    void ep002DirectorMasterSourceRequiresExactGetAndTwoUuids() {
        String target=PREFIX+RENDER+"/ep002-master-source/"+SOURCE;
        assertEquals(CPU,WorkloadRoute.resolve("GET",target));
        assertEquals(CPU,WorkloadRoute.resolve(target));
        assertNull(WorkloadRoute.resolve("POST",target));
        assertNull(WorkloadRoute.resolve("PUT",target));
        assertNull(WorkloadRoute.resolve("DELETE",target));
        assertNull(WorkloadRoute.resolve("GET",PREFIX+RENDER+"/ep002-master-source/not-uuid"));
        assertNull(WorkloadRoute.resolve("GET",PREFIX+RENDER+"/ep002-master-source/"));
        assertNull(WorkloadRoute.resolve("GET",target+"/extra"));
        assertNull(WorkloadRoute.resolve("GET",PREFIX+"invalid/ep002-master-source/"+SOURCE));
        assertNull(WorkloadRoute.resolve("GET",target+"%2Fextra"));
    }

    @Test
    void ep004ApprovedVoiceRequiresExactWorkerGetAndCannotChangeScope() {
        String approved=PREFIX+RENDER+"/ep004-shot01-selected-voice";
        assertEquals(CPU,WorkloadRoute.resolve("GET",approved));
        assertEquals(CPU,WorkloadRoute.resolve(approved));
        assertNull(WorkloadRoute.resolve("POST",approved));
        assertNull(WorkloadRoute.resolve("PUT",approved));
        assertNull(WorkloadRoute.resolve("DELETE",approved));
        assertNull(WorkloadRoute.resolve("GET",approved+"/extra"));
        assertNull(WorkloadRoute.resolve("GET",
                PREFIX+"not-a-uuid/ep004-shot01-selected-voice"));
        String shot02=PREFIX+RENDER+"/ep004-shot02-selected-voice";
        assertEquals(CPU,WorkloadRoute.resolve("GET",shot02));
        assertEquals(CPU,WorkloadRoute.resolve(shot02));
        assertNull(WorkloadRoute.resolve("POST",shot02));
        assertNull(WorkloadRoute.resolve("PUT",shot02));
        assertNull(WorkloadRoute.resolve("DELETE",shot02));
        assertNull(WorkloadRoute.resolve("HEAD",shot02));
        assertNull(WorkloadRoute.resolve("GET",shot02+"/extra"));
        assertNull(WorkloadRoute.resolve("GET",
                PREFIX+"not-a-uuid/ep004-shot02-selected-voice"));
        for(String op:java.util.List.of("/ep004-shot03-selected-voice",
                "/ep004-shot03-previous-video")) {
            String scoped=PREFIX+RENDER+op;
            assertEquals(CPU,WorkloadRoute.resolve("GET",scoped));
            assertEquals(CPU,WorkloadRoute.resolve(scoped));
            for(String method:java.util.List.of("POST","PUT","DELETE","HEAD","PATCH"))
                assertNull(WorkloadRoute.resolve(method,scoped));
            assertNull(WorkloadRoute.resolve("GET",scoped+"/extra"));
            assertNull(WorkloadRoute.resolve("GET",scoped+"/../../extra"));
            assertNull(WorkloadRoute.resolve("GET",PREFIX+"not-a-uuid"+op));
        }
        assertNull(WorkloadRoute.resolve("GET",
                PREFIX+RENDER+"/ep004-shot02-selected-voice/../../extra"));
        assertNull(WorkloadRoute.resolve("GET",
                PREFIX+RENDER+"/ep004-shot01-selected-voice/../../extra"));
    }

    @Test
    void ep0072Shot03MediaRoutesRequireExactRenderScopedGet() {
        for (String op : java.util.List.of("/ep0072-shot03-previous-video", "/ep0072-shot03-selected-voice")) {
            String path = PREFIX + RENDER + op;
            assertEquals(CPU, WorkloadRoute.resolve("GET", path));
            assertEquals(CPU, WorkloadRoute.resolve(path));
            for (String method : java.util.List.of("POST", "PUT", "DELETE", "HEAD", "PATCH"))
                assertNull(WorkloadRoute.resolve(method, path));
            assertNull(WorkloadRoute.resolve("GET", PREFIX + "not-a-uuid" + op));
            assertNull(WorkloadRoute.resolve("GET", path + "/extra"));
            assertNull(WorkloadRoute.resolve("GET", path + "%2Fextra"));
            assertNull(WorkloadRoute.resolve(path + "/extra"));
        }
        assertNull(WorkloadRoute.resolve("GET", PREFIX + RENDER + "/ep0072-shot05-previous-video"));
        assertNull(WorkloadRoute.resolve("GET", PREFIX + RENDER + "/ep0072-shot03-other"));
    }

    @Test
    void ep0072Shot04MediaRoutesRequireExactRenderScopedGet() {
        for (String op : java.util.List.of("/ep0072-shot04-previous-video", "/ep0072-shot04-selected-voice")) {
            String path = PREFIX + RENDER + op;
            assertEquals(CPU, WorkloadRoute.resolve("GET", path));
            assertEquals(CPU, WorkloadRoute.resolve(path));
            for (String method : java.util.List.of("POST", "PUT", "DELETE", "HEAD", "PATCH"))
                assertNull(WorkloadRoute.resolve(method, path));
            assertNull(WorkloadRoute.resolve("GET", PREFIX + "not-a-uuid" + op));
            assertNull(WorkloadRoute.resolve("GET", path + "/extra"));
            assertNull(WorkloadRoute.resolve("GET", path + "%2Fextra"));
            assertNull(WorkloadRoute.resolve(path + "/extra"));
        }
        assertNull(WorkloadRoute.resolve("GET", PREFIX + RENDER + "/ep0072-shot04-other"));
        assertNull(WorkloadRoute.resolve("GET", PREFIX + RENDER + "/ep0072-shot05-selected-voice"));
    }

    @Test
    void oldCpuWorkerOperationsKeepTheirExactMethods() {
        assertEquals(CPU, WorkloadRoute.resolve("POST", PREFIX + "claim"));
        assertEquals(CPU, WorkloadRoute.resolve("POST", PREFIX + RENDER + "/progress"));
        assertEquals(CPU, WorkloadRoute.resolve("POST", PREFIX + RENDER + "/fail"));
        assertEquals(CPU, WorkloadRoute.resolve("PUT", PREFIX + RENDER + "/complete"));
        assertEquals(CPU, WorkloadRoute.resolve("GET", PREFIX + RENDER + "/ep002-selected-voice"));
        assertNull(WorkloadRoute.resolve("GET", PREFIX + "claim"));
        assertNull(WorkloadRoute.resolve("POST", PREFIX + RENDER + "/factory-selected-voice"));
        assertNull(WorkloadRoute.resolve("GET", PREFIX + RENDER + "/complete"));
        assertNull(WorkloadRoute.resolve("GET", PREFIX + RENDER + "/unapproved"));
    }
}
