package com.pharmasync.hq.config;

import com.pharmasync.domain.batch.BatchPickingStrategy;
import com.pharmasync.domain.batch.FefoPickingStrategy;
import com.pharmasync.domain.sync.ConflictResolutionStrategy;
import com.pharmasync.domain.sync.DeterministicConflictResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class DomainBeanConfig {

    @Bean
    public ConflictResolutionStrategy conflictResolutionStrategy() {
        return new DeterministicConflictResolver();
    }

    @Bean
    public BatchPickingStrategy batchPickingStrategy() {
        return new FefoPickingStrategy();
    }

    @Bean
    public Clock systemClock() {
        return Clock.systemUTC();
    }
}
