package com.carservice.config;

import com.carservice.pricing.PricingRule;
import com.carservice.pricing.PricingRuleEngine;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;

@Configuration
public class CarServiceConfiguration {
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public PricingRuleEngine pricingRuleEngine(List<PricingRule> rules) {
        return new PricingRuleEngine(rules, new BigDecimal("50.00"));
    }
}
