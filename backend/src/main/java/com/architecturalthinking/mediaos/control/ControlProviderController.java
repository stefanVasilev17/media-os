package com.architecturalthinking.mediaos.control;

import com.architecturalthinking.mediaos.system.DirectorIdentity;
import org.springframework.core.env.Environment;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/control/provider")
public class ControlProviderController {
    private final Environment env;
    public ControlProviderController(Environment env){this.env=env;}
    @GetMapping
    public Object status(){
        DirectorIdentity.requireDirector();
        String key=System.getenv("DEEPSEEK_API_KEY");
        return Map.of("provider","deepseek","model",env.getProperty("mediaos.ai.director-gateway.model","deepseek-v4-pro"),
            "secretPresent",key!=null&&!key.isBlank(),"gatewayEnabled",env.getProperty("mediaos.ai.director-gateway.enabled",Boolean.class,false),
            "toolWorkflowEnabled",env.getProperty("mediaos.ai.tool-workflow.enabled",Boolean.class,false),
            "engineeringEnabled",env.getProperty("mediaos.ai.control-engineering.enabled",Boolean.class,false),
            "selectedEpisodePin",env.getProperty("mediaos.ai.tool-workflow.episode-id",""),
            "maxChargeMicros",env.getProperty("mediaos.ai.director-gateway.max-charge-micros",Long.class,0L),
            "inputRate",env.getProperty("mediaos.ai.director-gateway.input-micros-per-million",Long.class,0L),
            "outputRate",env.getProperty("mediaos.ai.director-gateway.output-micros-per-million",Long.class,0L));
    }
}
