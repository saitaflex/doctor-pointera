package com.doctorpointera.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class TimeConfig {
    /** Injected everywhere "now" is needed, so business rules on dates are testable. */
    @Bean
    Clock clock() {
        return Clock.systemDefaultZone();
    }
}
