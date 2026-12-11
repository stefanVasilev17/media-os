package com.architecturalthinking.mediaos;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
public class MediaOsApplication {
    /** Railway release startup is validation-only; migration is a separate authorized operation. */
    @org.springframework.context.annotation.Bean
    @org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(
            name="mediaos.release.schema-validation-only",havingValue="true")
    org.springframework.boot.autoconfigure.flyway.FlywayMigrationStrategy releaseSchemaValidation(
            @org.springframework.beans.factory.annotation.Value("${mediaos.release.expected-schema-version:}") String expected) {
        if (!"139".equals(expected) && !"140".equals(expected)) {
            throw new IllegalStateException("EXPLICIT_RELEASE_SCHEMA_VERSION_REQUIRED");
        }
        return flyway -> {
            // No migrate(), repair(), baseline() or clean() here. Ignore only pending versioned
            // migrations (set by the pinned Railway entrypoint); validate applied checksums.
            flyway.validate();
            var info=flyway.info();
            var current=info.current();
            if(current==null||current.getVersion()==null||!expected.equals(current.getVersion().getVersion()))
                throw new IllegalStateException("RELEASE_SCHEMA_VERSION_MISMATCH");
            var versions=new java.util.HashSet<String>();
            for(var applied:info.applied()) {
                if(applied.getVersion()==null||!"SUCCESS".equals(applied.getState().name())
                        ||!versions.add(applied.getVersion().getVersion()))
                    throw new IllegalStateException("RELEASE_SCHEMA_HISTORY_MISMATCH");
            }
            int count=Integer.parseInt(expected);
            if(versions.size()!=count)throw new IllegalStateException("RELEASE_SCHEMA_COUNT_MISMATCH");
            for(int i=1;i<=count;i++)if(!versions.contains(Integer.toString(i)))
                throw new IllegalStateException("RELEASE_SCHEMA_HISTORY_GAP");
        };
    }

    public static void main(String[] args) {
        SpringApplication.run(MediaOsApplication.class, args);
    }
}
