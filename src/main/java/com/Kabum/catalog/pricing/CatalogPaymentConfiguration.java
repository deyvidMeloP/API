package com.Kabum.catalog.pricing;

import java.math.BigDecimal;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

@Configuration(proxyBeanMethods = false)
public class CatalogPaymentConfiguration {
    @Bean
    public CatalogPaymentPolicy catalogPaymentPolicy(Environment environment) {
        String prefix = "kabum.catalog.payment.";
        return new CatalogPaymentPolicy(new CatalogPaymentPolicy.Settings(
            environment.getProperty(prefix + "pix-enabled", Boolean.class, true),
            environment.getProperty(prefix + "card-enabled", Boolean.class, true),
            environment.getProperty(prefix + "pix-discount-percent", BigDecimal.class, new BigDecimal("5")),
            environment.getProperty(prefix + "max-installments", Integer.class, 10),
            environment.getProperty(prefix + "minimum-installment", BigDecimal.class, new BigDecimal("5.00"))));
    }
}
