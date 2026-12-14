package com.Telemetry;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.Clock;

@Configuration
@EnableScheduling
public class TelemetryConfig {
    /** All telemetry hours, days and months are UTC. */
    @Bean
    public Clock telemetryClock() {
        return Clock.systemUTC();
    }
}
