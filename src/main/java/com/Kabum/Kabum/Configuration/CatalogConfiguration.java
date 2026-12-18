package com.Kabum.Kabum.Configuration;

import com.Kabum.catalog.api.*;
import com.Kabum.catalog.query.*;
import com.Kabum.catalog.home.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Configuration(proxyBeanMethods = false) @ConditionalOnProperty(name = "kabum.catalog.enabled", havingValue = "true") @EntityScan(basePackages = {
    "com.Kabum.Kabum.Entity", "com.Kabum.catalog.model"
}) @Import( {
    CatalogController.class, CatalogQueryService.class, CatalogQueryRepository.class, CatalogFilterParser.class, CatalogExceptionHandler.class,
    CatalogHomeController.class, CatalogHomeService.class, CatalogHomeRepository.class, com.Kabum.catalog.cart.CartController.class, com.Kabum.catalog.cart.CartService.class, com.Kabum.catalog.pricing.CatalogPaymentConfiguration.class
}) public class CatalogConfiguration {
}
