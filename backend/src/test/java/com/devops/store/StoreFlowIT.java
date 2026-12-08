package com.devops.store;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.testcontainers.mysql.MySQLContainer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(StoreFlowIT.LocalMySqlConfig.class)
class StoreFlowIT {

    @TestConfiguration(proxyBeanMethods = false)
    @ConditionalOnProperty(
            name = "store.it.external",
            havingValue = "false",
            matchIfMissing = true
    )
    static class LocalMySqlConfig {

        @Bean
        @ServiceConnection
        MySQLContainer mysql() {
            return new MySQLContainer("mysql:8.4")
                    .withDatabaseName("devops_store_test")
                    .withUsername("test_user")
                    .withPassword("test_pass");
        }
    }

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.cache.type", () -> "simple");
        registry.add("management.health.redis.enabled", () -> "false");
        registry.add("app.jwt.secret", () -> "integration-test-jwt-secret-key-at-least-32-bytes");
        registry.add("app.seed.enabled", () -> "true");
        registry.add("app.seed.admin-email", () -> "admin@devopsstore.local");
        registry.add("app.seed.admin-password", () -> "AdminTestPass123!");
        registry.add("app.seed.customer-email", () -> "customer@devopsstore.local");
        registry.add("app.seed.customer-password", () -> "CustomerTestPass123!");
    }

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void endToEndStorefrontCartCheckoutAndAdminFlow() throws Exception {
        // 1. Actuator health & public catalog seeded by Flyway V2
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/api/v1/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4));

        MvcResult productsRes = mockMvc.perform(get("/api/v1/products").param("q", "Keyboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].sku").value("DEV-MECH-75"))
                .andReturn();

        JsonNode productsJson = objectMapper.readTree(productsRes.getResponse().getContentAsString());
        long productId = productsJson.get(0).get("id").asLong();
        int initialStock = productsJson.get(0).get("stockQuantity").asInt();

        // 2. Register a new customer and verify /auth/me
        MvcResult registerRes = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Grace Hopper\",\"email\":\"grace@devopsstore.local\",\"password\":\"GracePass123!\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.role").value("CUSTOMER"))
                .andReturn();

        String customerToken = objectMapper.readTree(registerRes.getResponse().getContentAsString())
                .get("token").asText();

        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("grace@devopsstore.local"));

        // 3. Customer cannot access admin endpoints
        mockMvc.perform(get("/api/v1/admin/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isForbidden());

        // 4. Add to cart and checkout
        mockMvc.perform(post("/api/v1/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + productId + ",\"quantity\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(2));

        MvcResult checkoutRes = mockMvc.perform(post("/api/v1/orders/checkout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"shippingAddress\":\"42 DevOps Way, Moratuwa\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PAID"))
                .andReturn();

        JsonNode orderJson = objectMapper.readTree(checkoutRes.getResponse().getContentAsString());
        long orderId = orderJson.get("id").asLong();
        String orderNumber = orderJson.get("orderNumber").asText();
        assertThat(orderNumber).startsWith("ORD-");

        // Verify stock decremented in MySQL
        mockMvc.perform(get("/api/v1/products/" + productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stockQuantity").value(initialStock - 2));

        // Track order as customer
        mockMvc.perform(get("/api/v1/orders/track/" + orderNumber)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderNumber").value(orderNumber));

        // 5. Login as seeded Admin, update order status, and restock product
        MvcResult adminLoginRes = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@devopsstore.local\",\"password\":\"AdminTestPass123!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("ADMIN"))
                .andReturn();

        String adminToken = objectMapper.readTree(adminLoginRes.getResponse().getContentAsString())
                .get("token").asText();

        mockMvc.perform(patch("/api/v1/admin/orders/" + orderId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SHIPPED\",\"trackingNumber\":\"TRK-MY-9988\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SHIPPED"))
                .andExpect(jsonPath("$.trackingNumber").value("TRK-MY-9988"));

        mockMvc.perform(patch("/api/v1/admin/products/" + productId + "/stock")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"stockQuantity\":50}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stockQuantity").value(50));
    }
}
