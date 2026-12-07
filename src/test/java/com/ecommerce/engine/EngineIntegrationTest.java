package com.ecommerce.engine;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class EngineIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper mapper;

    private String getToken(String user, String role) throws Exception {
        String res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("username", user, "role", role))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(res).get("token").asText();
    }

    @Test
    void testEndToEndCheckoutAndRbacSecurity() throws Exception {
        String customerToken = getToken("Aarav", "CUSTOMER");
        String adminToken = getToken("AdminUser", "ADMIN");

        // 1. Add decorated combo bundle to cart
        mockMvc.perform(post("/api/cart/add")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "name", "WFH Combo Bundle",
                                "price", 4000,
                                "gift_wrap", true,
                                "express_shipping", false
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cart[0].cost").value(4050.0));

        // 2. Checkout order
        String checkoutRes = mockMvc.perform(post("/api/checkout")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "gateway", "stripe",
                                "festive_discount", true,
                                "auto_fulfill", false
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.status").value("SHIPPED"))
                .andReturn().getResponse().getContentAsString();

        String orderId = mapper.readTree(checkoutRes).get("order_id").asText();

        // 3. Customer must be blocked (403) from manual admin delivery advance
        mockMvc.perform(post("/api/orders/advance")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("order_id", orderId))))
                .andExpect(status().isForbidden());

        // 4. Admin must succeed (200) in advancing order to DELIVERED
        mockMvc.perform(post("/api/orders/advance")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("order_id", orderId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DELIVERED"));
    }
}
