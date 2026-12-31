package com.architecturalthinking.mediaos.ai;

import java.nio.charset.StandardCharsets;
import java.util.Set;
import static com.architecturalthinking.mediaos.ai.UniversalAiGateway.*;

public final class EngineeringDailyPolicy {
    private EngineeringDailyPolicy() {}
    public static final String FLASH="deepseek-flash", PRO="deepseek-v4-pro";
    public static final String FLASH_ROUTE="control-engineering-daily-flash", PRO_ROUTE="control-engineering-daily-pro";
    public static final int MAX_CONTEXT_BYTES=96000, MAX_OUTPUT=24576, MAX_FILE_BYTES=24000;
    public record Selection(String model,String route,int output,long cap) {}
    public static boolean route(String route){return FLASH_ROUTE.equals(route)||PRO_ROUTE.equals(route);}
    public static long inputRate(String model){return switch(model){case FLASH->300000L;case PRO->1320000L;default->throw new IllegalArgumentException("Unsupported model");};}
    public static long outputRate(String model){return switch(model){case FLASH->1200000L;case PRO->3960000L;default->throw new IllegalArgumentException("Unsupported model");};}
    public static long cap(String model,int output){
        if(output<1||output>MAX_OUTPUT)throw new IllegalArgumentException("Invalid engineering output limit");
        return inputRate(model)+(outputRate(model)*output+999999)/1000000;
    }
    /** Video production uses Flash regardless of context size. PRO requires an explicit owner instruction. */
    public static Selection selectScene(String prompt,String instruction){
        return select(prompt,instruction,false);
    }
    public static Selection select(String prompt,String instruction){
        return select(prompt,instruction,true);
    }
    private static Selection select(String prompt,String instruction,boolean promoteLargeContext){
        int size=prompt.getBytes(StandardCharsets.UTF_8).length;
        if(size>MAX_CONTEXT_BYTES)throw new IllegalArgumentException("Engineering context too large");
        boolean pro=(promoteLargeContext&&size>24000)||instruction.lines().anyMatch("MODEL: PRO"::equals);
        String model=pro?PRO:FLASH;
        int output=size>24000?MAX_OUTPUT:size>6000?12288:4096;
        return new Selection(model,pro?PRO_ROUTE:FLASH_ROUTE,output,cap(model,output));
    }
    public static Route routeFor(String model,String secret){
        return new Route("deepseek",model,Protocol.CHAT_COMPLETIONS,secret,model.equals(FLASH)?Set.of(Capability.TEXT,Capability.JSON_OBJECT,Capability.TOOLS,Capability.THINKING):Set.of(Capability.TEXT,Capability.JSON_OBJECT),true,cap(model,MAX_OUTPUT));
    }
    public static boolean fileFits(String content){return content.getBytes(StandardCharsets.UTF_8).length<=MAX_FILE_BYTES;}
}
