package com.architecturalthinking.mediaos.ai;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.architecturalthinking.mediaos.ai.UniversalAiGateway.*;

class OngoingGatewayTest {
    private final EngineeringDailyPolicy.Selection selection=EngineeringDailyPolicy.select("short","short");
    private final Route route=EngineeringDailyPolicy.routeFor(selection.model(),"DEEPSEEK_API_KEY");
    private final Request request=new Request(UUID.randomUUID(),new Scope("director","ENGINEERING","CONTROL_ENGINEERING_ONGOING","preview"),
        selection.route(),List.of(new Message("user","short")),Set.of(Capability.JSON_OBJECT),List.of(),selection.output());
    private final Budget budget=mock(Budget.class);
    private final Adapter adapter=mock(Adapter.class);

    private UniversalAiGateway gateway(boolean permitted) {
        return new UniversalAiGateway(id->route,(q,r)->permitted,k->Optional.of("fake"),budget,
            new TokenPricing(Map.of("deepseek/"+selection.model(),new TokenPricing.Rates(300000,300000,1200000))),
            Map.of(Protocol.CHAT_COMPLETIONS,adapter),(r,q)->selection.cap());
    }

    @Test void defaultFlashAndExplicitOrLargePro() {
        assertEquals(EngineeringDailyPolicy.FLASH,selection.model());
        assertEquals(EngineeringDailyPolicy.PRO,EngineeringDailyPolicy.select("short","MODEL: PRO").model());
        assertEquals(EngineeringDailyPolicy.PRO,EngineeringDailyPolicy.select("é".repeat(12001),"short").model());
        assertThrows(IllegalArgumentException.class,()->EngineeringDailyPolicy.select("x".repeat(96001),"short"));
    }

    @Test void policyAndBudgetDenyBeforeProvider() {
        assertEquals("ROUTE_DENIED",assertThrows(Rejected.class,()->gateway(false).execute(request)).getMessage());
        verifyNoInteractions(budget,adapter);
        assertEquals("BUDGET_OR_DUPLICATE",assertThrows(Rejected.class,()->gateway(true).execute(request)).getMessage());
        verifyNoInteractions(adapter);
    }

    @Test void reservesBeforeDispatchAndSettlesUsage() throws Exception {
        when(budget.reserve(request.id(),request.scope(),"deepseek",selection.cap())).thenReturn(true);
        when(adapter.execute(eq(route),eq(request),eq("fake"),any())).thenReturn(new Result("id","{}",List.of(),new Usage(100,10),"stop"));
        gateway(true).execute(request);
        var order=inOrder(budget,adapter);
        order.verify(budget).reserve(request.id(),request.scope(),"deepseek",selection.cap());
        order.verify(adapter).execute(eq(route),eq(request),eq("fake"),any());
        order.verify(budget).settle(request.id(),42);
    }

    @Test void absentUsageKeepsHoldAndNeverRetries() throws Exception {
        when(budget.reserve(request.id(),request.scope(),"deepseek",selection.cap())).thenReturn(true);
        when(adapter.execute(eq(route),eq(request),eq("fake"),any())).thenReturn(new Result("id","{}",List.of(),null,"stop"));
        assertThrows(Rejected.class,()->gateway(true).execute(request));
        verify(adapter,times(1)).execute(eq(route),eq(request),eq("fake"),any());
        verify(budget).uncertain(request.id());
        verify(budget,never()).release(any());
    }
}
