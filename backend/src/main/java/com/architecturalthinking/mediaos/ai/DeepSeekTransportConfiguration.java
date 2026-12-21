package com.architecturalthinking.mediaos.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;

@Configuration(proxyBeanMethods=false)
class DeepSeekTransportConfiguration {
    @Bean
    @ConditionalOnMissingBean(ProviderAdapters.Transport.class)
    ProviderAdapters.Transport deepSeekTransport(ObjectMapper mapper) {
        return new JacksonHttpTransport(mapper);
    }
}
