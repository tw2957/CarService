package com.carservice.config;

import com.carservice.pricing.ClientDiscountRule;
import com.carservice.pricing.PricingRule;
import com.carservice.pricing.PricingRuleEngine;
import com.carservice.pricing.UrgentSurchargeRule;
import com.carservice.manager.CarManager;
import com.carservice.manager.ClientManager;
import com.carservice.manager.MechanicManager;
import com.carservice.service.CarService;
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
    public PricingRuleEngine pricingRuleEngine() {
        List<PricingRule> rules = List.of(
                new UrgentSurchargeRule(),
                new ClientDiscountRule()
        );
        return new PricingRuleEngine(rules, new BigDecimal("50.00"));
    }

    @Bean
    public CarService carService(
            ClientManager clientManager,
            CarManager carManager,
            MechanicManager mechanicManager
    ) {
        return new CarService(clientManager, carManager, mechanicManager);
    }
}
