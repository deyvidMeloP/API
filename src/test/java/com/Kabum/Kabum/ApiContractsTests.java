package com.Kabum.Kabum;

import com.Kabum.Kabum.Configuration.ApiCorsConfiguration;
import com.Kabum.Kabum.Controller.ProductController;
import com.Kabum.Kabum.Controller.ProductVisitController;
import com.Kabum.Kabum.Service.ProductVisitService;
import com.Kabum.Kabum.Service.ProductService;
import com.Kabum.Kabum.Entity.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockServletContext;
import org.springframework.test.context.support.TestPropertySourceUtils;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ApiContractsTests {
    private AnnotationConfigWebApplicationContext context;
    private MockMvc mvc;
    private ProductService service;
    private ProductVisitService visitService;
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Map<String, JsonNode> CONTRACTS = new LinkedHashMap<>();

    @TestConfiguration
    @EnableWebMvc
    @Import(ApiCorsConfiguration.class)
    static class MvcConfiguration {
        @Bean
        ProductController productController() { return new ProductController(); }
        @Bean
        ProductVisitController productVisitController(ProductVisitService service) { return new ProductVisitController(service); }
    }

    @BeforeEach
    void setUp() { configure("http://localhost:4200,http://127.0.0.1:4200"); }

    private void configure(String origins) {
        if (context != null) { context.close(); }
        context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        if (origins == null) {
            context.getEnvironment().getPropertySources().addFirst(new org.springframework.core.env.SystemEnvironmentPropertySource("corsVariables", Map.of("KABUM_CORS_ALLOWED_ORIGINS", "https://alternate.test.invalid,https://deyvidmelop.github.io")));
        } else {
            TestPropertySourceUtils.addInlinedPropertiesToEnvironment(context, "kabum.cors.allowed-origins=" + origins);
        }
        ProductService mockService = mock(ProductService.class);
        context.addBeanFactoryPostProcessor(factory -> {
            factory.registerSingleton("productService", mockService);
            factory.registerSingleton("productVisitService", mock(ProductVisitService.class));
        });
        context.register(MvcConfiguration.class);
        context.refresh();
        service = context.getBean(ProductService.class);
        visitService = context.getBean(ProductVisitService.class);
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @AfterEach
    void closeContext() { context.close(); }

    @AfterAll
    static void exportContracts() throws Exception {
        String output = System.getProperty("kabum.contract.output");
        if (output != null) {
            assertEquals(8, CONTRACTS.size());
            Path path = Path.of(output);
            Files.createDirectories(path.getParent());
            JSON.writerWithDefaultPrettyPrinter().writeValue(path.toFile(), CONTRACTS);
        }
    }

    private static <T> T fixture(Class<T> type, Object... fields) throws Exception {
        T value = type.getDeclaredConstructor().newInstance();
        for (int i = 0; i < fields.length; i += 2) {
            ReflectionTestUtils.setField(value, (String) fields[i], fields[i + 1]);
        }
        return value;
    }

    static Stream<Arguments> resources() throws Exception {
        String image = "https://images.test.invalid/product.png";
        return Stream.of(
            Arguments.of("products", "getAllProducts", fixture(Product.class, "id_Product", 7, "name_Product", "Produto de contrato", "price", new java.math.BigDecimal("123.45"), "stock_Quantity", 9, "discount", new java.math.BigDecimal("10.0"), "maker", "AMD", "delivery", "Entrega simulada", "imageUrl", image, "visits", 3L, "scId", 10, "sbcId", 100), Map.of("idProduct", 7, "name_Product", "Produto de contrato", "price", new java.math.BigDecimal("123.45"), "stock_Quantity", 9, "discount", new java.math.BigDecimal("10.0"), "imageUrl", image, "visits", 3, "scId", 10, "sbcId", 100)),
            Arguments.of("images", "getAllImages", fixture(Images.class, "image_id", 1, "product_id", 7, "image_url", image), Map.of("imageId", 1, "productId", 7, "imageUrl", image)),
            Arguments.of("brands", "getAllBrands", fixture(Brands.class, "br_id", 1, "br_name", "Marca de contrato", "br_imageurl1", image), Map.of("brId", 1, "brName", "Marca de contrato", "imageUrl1", image)),
            Arguments.of("departments", "getAllDepartments", fixture(Departments.class, "dt_id", 1, "id_product", 7, "dt_name", "HARDWARE", "dt_category1", "HARDWARE", "dt_category2", "Processadores", "dt_category3", "AMD"), Map.of("dtId", 1, "productId", 7, "dtName", "HARDWARE", "dtCategory2", "Processadores")),
            Arguments.of("section", "getAllSection", fixture(Section.class, "scId", 10, "scName", "HARDWARE", "scUrl", image), Map.of("id", 10, "name", "HARDWARE", "url", image)),
            Arguments.of("subsection", "getAllSubsection", fixture(Subsection.class, "sbcId", 100, "sbcName", "Processadores", "scId", 10, "parentId", 0), Map.of("id", 100, "name", "Processadores", "scId", 10, "parentId", 0)),
            Arguments.of("categories", "getAllCategories", fixture(Categories.class, "ctId", 1001, "ctName", "AMD", "scId", 10, "sbcId", 100, "parentId", 0), Map.of("id", 1001, "name", "AMD", "scId", 10, "sbcId", 100, "parentId", 0)),
            Arguments.of("productCategory", "getAllProductCategory", fixture(ProductCategory.class, "pcId", 1, "idProduct", 7, "ctId", 1001), Map.of("pcId", 1, "idProduct", 7, "ctId", 1001))
        );
    }

    @ParameterizedTest
    @MethodSource("resources")
    void returnsConsumerFieldsWithTheirActualJsonTypes(String resource, String method, Object entity, Map<String, Object> fields) throws Exception {
        when(ProductService.class.getMethod(method).invoke(service)).thenReturn(List.of(entity));
        String body = mvc.perform(get("/api/" + resource)).andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON)).andExpect(jsonPath("$").isArray())
            .andReturn().getResponse().getContentAsString();
        JsonNode array = JSON.readTree(body);
        assertEquals(1, array.size());
        for (Map.Entry<String, Object> field : fields.entrySet()) {
            JsonNode actual = array.get(0).get(field.getKey());
            assertNotNull(actual, field.getKey());
            if (field.getValue() instanceof Number) {
                assertTrue(actual.isNumber(), field.getKey());
                assertEquals(0, new java.math.BigDecimal(field.getValue().toString()).compareTo(actual.decimalValue()));
            } else {
                assertTrue(actual.isTextual(), field.getKey());
                assertEquals(field.getValue(), actual.textValue());
            }
        }
        ProductService.class.getMethod(method).invoke(verify(service));
        verifyNoMoreInteractions(service);
        CONTRACTS.put(resource, array);
    }

    @ParameterizedTest
    @MethodSource("resources")
    void emptyCollectionsRemainArrays(String resource, String method, Object entity, Map<String, Object> fields) throws Exception {
        mvc.perform(get("/api/" + resource)).andExpect(status().isOk()).andExpect(content().json("[]"));
        ProductService.class.getMethod(method).invoke(verify(service));
    }

    @ParameterizedTest
    @MethodSource("resources")
    void readEndpointsRejectWrites(String resource, String method, Object entity, Map<String, Object> fields) throws Exception {
        mvc.perform(post("/api/" + resource)).andExpect(status().isMethodNotAllowed());
        verifyNoInteractions(service);
    }

    @Test
    void nullableProductFieldsStayNullable() throws Exception {
        when(service.getAllProducts()).thenReturn(List.of(new Product()));
        String body = mvc.perform(get("/api/products")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode product = JSON.readTree(body).get(0);
        assertTrue(product.get("price").isNull());
        assertTrue(product.get("imageUrl").isNull());
    }

    @Test
    void preservesVisitStatusAndRejectsOldMethods() throws Exception {
        mvc.perform(post("/api/products/7/visits")).andExpect(status().isNoContent()).andExpect(content().string(""));
        verify(visitService).registerProductVisit(7);
        doThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found")).when(visitService).registerProductVisit(999);
        mvc.perform(post("/api/products/999/visits")).andExpect(status().isNotFound());
        mvc.perform(get("/api/products/7/visits")).andExpect(status().isMethodNotAllowed());
        mvc.perform(put("/api/products/7/visits")).andExpect(status().isMethodNotAllowed());
        mvc.perform(post("/api/products/invalid/visits")).andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {"http://localhost:4200", "http://127.0.0.1:4200"})
    void localCorsAllowsReadAndVisitPreflight(String origin) throws Exception {
        mvc.perform(get("/api/products").header("Origin", origin)).andExpect(status().isOk())
            .andExpect(header().string("Access-Control-Allow-Origin", origin)).andExpect(header().doesNotExist("Access-Control-Allow-Credentials"));
        mvc.perform(options("/api/products/7/visits").header("Origin", origin).header("Access-Control-Request-Method", "POST")
            .header("Access-Control-Request-Headers", "content-type")).andExpect(status().isOk())
            .andExpect(header().string("Access-Control-Allow-Origin", origin));
    }

    @Test
    void rejectsUnlistedOriginsAndUnapprovedPreflightMethods() throws Exception {
        mvc.perform(get("/api/products").header("Origin", "https://unlisted.test.invalid")).andExpect(status().isForbidden());
        mvc.perform(options("/api/products/7/visits").header("Origin", "http://localhost:4200")
            .header("Access-Control-Request-Method", "PUT")).andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test
    void publishedCorsUsesItsExplicitOrigin() throws Exception {
        configure("https://deyvidmelop.github.io");
        mvc.perform(get("/api/products").header("Origin", "https://deyvidmelop.github.io")).andExpect(status().isOk())
            .andExpect(header().string("Access-Control-Allow-Origin", "https://deyvidmelop.github.io"));
        mvc.perform(get("/api/products").header("Origin", "http://localhost:4200")).andExpect(status().isForbidden());
    }

    @Test
    void environmentOverrideAllowsOnlyItsExplicitOrigins() throws Exception {
        configure(null);
        for (String origin : List.of("https://alternate.test.invalid", "https://deyvidmelop.github.io")) {
            mvc.perform(get("/api/products").header("Origin", origin)).andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", origin));
            mvc.perform(options("/api/products/7/visits").header("Origin", origin).header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "content-type")).andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", origin)).andExpect(header().doesNotExist("Access-Control-Allow-Credentials"));
            mvc.perform(post("/api/products/7/visits").header("Origin", origin)).andExpect(status().isNoContent());
        }
        mvc.perform(options("/api/products").header("Origin", "http://localhost:4200").header("Access-Control-Request-Method", "GET"))
            .andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @ValueSource(strings = {"*", "https://*.example.invalid", "https://example.invalid/path", "https://user:dummy@example.invalid", "file:///tmp", ""})
    void refusesBroadOrMalformedCorsConfiguration(String value) {
        assertThrows(IllegalArgumentException.class, () -> new ApiCorsConfiguration(value));
    }
}
