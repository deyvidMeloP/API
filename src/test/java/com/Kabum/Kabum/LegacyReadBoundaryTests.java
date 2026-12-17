package com.Kabum.Kabum;

import com.Kabum.Kabum.Controller.ProductController;
import com.Kabum.Kabum.Controller.ProductVisitController;
import com.Kabum.Kabum.Repository.ProductRepo;
import com.Kabum.Kabum.Repository.ProductVisitRepository;
import com.Kabum.Kabum.Service.ProductService;
import com.Kabum.Kabum.Service.ProductVisitService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockServletContext;
import org.springframework.test.context.support.TestPropertySourceUtils;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class LegacyReadBoundaryTests {
    @Configuration
    @EnableWebMvc
    @Import({ProductController.class, ProductService.class, ProductVisitController.class, ProductVisitService.class})
    static class LocalConfiguration {
        @Bean ProductRepo productRepo() { return mock(ProductRepo.class); }
        @Bean ProductVisitRepository visits() { return mock(ProductVisitRepository.class); }
    }

    @Configuration
    @Import(LocalConfiguration.class)
    static class CompatibilityConfiguration {
        @Bean com.Kabum.Kabum.Repository.ImagesRepo imagesRepo() { return mock(com.Kabum.Kabum.Repository.ImagesRepo.class); }
        @Bean com.Kabum.Kabum.Repository.BrandsRepo brandsRepo() { return mock(com.Kabum.Kabum.Repository.BrandsRepo.class); }
        @Bean com.Kabum.Kabum.Repository.DepartmentsRepo departmentsRepo() { return mock(com.Kabum.Kabum.Repository.DepartmentsRepo.class); }
        @Bean com.Kabum.Kabum.Repository.SectionRepo sectionRepo() { return mock(com.Kabum.Kabum.Repository.SectionRepo.class); }
        @Bean com.Kabum.Kabum.Repository.SubsectionRepo subsectionRepo() { return mock(com.Kabum.Kabum.Repository.SubsectionRepo.class); }
        @Bean com.Kabum.Kabum.Repository.CategoriesRepo categoriesRepo() { return mock(com.Kabum.Kabum.Repository.CategoriesRepo.class); }
        @Bean com.Kabum.Kabum.Repository.ProductCategoryRepo productCategoryRepo() { return mock(com.Kabum.Kabum.Repository.ProductCategoryRepo.class); }
    }

    @Test
    void explicitCompatibilityRestoresAllEightReads() throws Exception {
        verifyCompatibility("kabum.legacy.reads-enabled=true");
    }

    @Test
    void defaultCompatibilityProtectsPublishedConsumers() throws Exception {
        verifyCompatibility(null);
    }

    private void verifyCompatibility(String property) throws Exception {
        try (var context = new AnnotationConfigWebApplicationContext()) {
            context.setServletContext(new MockServletContext());
            if (property != null) TestPropertySourceUtils.addInlinedPropertiesToEnvironment(context, property);
            context.register(CompatibilityConfiguration.class);
            context.refresh();
            assertEquals(1, context.getBeansOfType(ProductController.class).size());
            assertEquals(1, context.getBeansOfType(ProductService.class).size());
            var mvc = MockMvcBuilders.webAppContextSetup(context).build();
            for (String endpoint : new String[]{"products", "images", "brands", "departments", "section", "subsection", "categories", "productCategory"}) {
                mvc.perform(get("/api/" + endpoint)).andExpect(status().isOk()).andExpect(content().json("[]"));
            }
            when(context.getBean(ProductVisitRepository.class).incrementVisits(7)).thenReturn(1);
            mvc.perform(post("/api/products/7/visits")).andExpect(status().isNoContent());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"products", "images", "brands", "departments", "section", "subsection", "categories", "productCategory"})
    void localReadCutDoesNotCreateLegacyConsumers(String endpoint) throws Exception {
        try (var context = new AnnotationConfigWebApplicationContext()) {
            context.setServletContext(new MockServletContext());
            TestPropertySourceUtils.addInlinedPropertiesToEnvironment(context, "kabum.legacy.reads-enabled=false");
            context.register(LocalConfiguration.class);
            context.refresh();
            assertTrue(context.getBeansOfType(ProductController.class).isEmpty());
            assertTrue(context.getBeansOfType(ProductService.class).isEmpty());
            var repository = context.getBean(ProductVisitRepository.class);
            var reads = context.getBean(ProductRepo.class);
            var mvc = MockMvcBuilders.webAppContextSetup(context).build();
            mvc.perform(get("/api/" + endpoint)).andExpect(status().isNotFound());
            verifyNoInteractions(repository);
            when(repository.incrementVisits(7)).thenReturn(1);
            mvc.perform(post("/api/products/7/visits")).andExpect(status().isNoContent()).andExpect(content().string(""));
            verify(repository).incrementVisits(7);
            verifyNoMoreInteractions(repository);
            verifyNoInteractions(reads);
        }
    }

    @Test
    void publishedCompatibilityRemainsExplicitlyReversible() {
        var annotation = ProductController.class.getAnnotation(org.springframework.boot.autoconfigure.condition.ConditionalOnProperty.class);
        assertEquals("kabum.legacy.reads-enabled", annotation.name()[0]);
        assertEquals("true", annotation.havingValue());
        assertTrue(annotation.matchIfMissing());
        assertTrue(ProductService.class.getAnnotation(org.springframework.boot.autoconfigure.condition.ConditionalOnProperty.class).matchIfMissing());
    }
}
