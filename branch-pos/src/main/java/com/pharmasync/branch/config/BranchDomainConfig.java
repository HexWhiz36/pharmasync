package com.pharmasync.branch.config;

import com.pharmasync.domain.batch.BatchPickingStrategy;
import com.pharmasync.domain.batch.FefoPickingStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

import java.time.Clock;

@Configuration
public class BranchDomainConfig {

    @Bean
    public BatchPickingStrategy batchPickingStrategy() {
        return new FefoPickingStrategy();
    }

    @Bean
    public Clock systemClock() {
        return Clock.systemUTC();
    }

    @Bean
    public RestClient hqRestClient(RestClient.Builder builder, BranchProperties properties) {
        return builder
                .baseUrl(properties.getHqBaseUrl())
                .build();
    }
}
