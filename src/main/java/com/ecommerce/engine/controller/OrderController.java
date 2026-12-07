package com.ecommerce.engine.controller;

import com.ecommerce.engine.model.OrderEntity;
import com.ecommerce.engine.service.OrderEngineService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@Tag(name = "Order Processing Engine", description = "JWT-secured cart, checkout, fulfillment & SSE endpoints")
public class OrderController {

    private final OrderEngineService engine;

    public OrderController(OrderEngineService engine) {
        this.engine = engine;
    }

    @Operation(summary = "Subscribe to real-time SSE order status updates")
    @GetMapping(value = "/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamEvents() {
        return engine.subscribe();
    }

    @Operation(summary = "Add base or decorated product/bundle to authenticated user's cart")
    @PostMapping("/cart/add")
    public Map<String, Object> addCart(@RequestBody Map<String, Object> body, Authentication auth) {
        String name = String.valueOf(body.get("name"));
        double price = Double.parseDouble(String.valueOf(body.get("price")));
        boolean gift = Boolean.parseBoolean(String.valueOf(body.getOrDefault("gift_wrap", false)));
        boolean express = Boolean.parseBoolean(String.valueOf(body.getOrDefault("express_shipping", false)));
        return Map.of("cart", engine.addToCart(auth.getName(), name, price, gift, express));
    }

    @Operation(summary = "Undo last cart addition (Command Pattern)")
    @PostMapping("/cart/undo")
    public Map<String, Object> undoCart(Authentication auth) {
        return Map.of("cart", engine.undoCart(auth.getName()));
    }

    @Operation(summary = "Validate, charge gateway, and place order via Façade")
    @PostMapping("/checkout")
    public Map<String, Object> checkout(@RequestBody Map<String, Object> body, Authentication auth) {
        String gateway = String.valueOf(body.getOrDefault("gateway", "razorpay"));
        boolean festive = Boolean.parseBoolean(String.valueOf(body.getOrDefault("festive_discount", false)));
        boolean autoFulfill = Boolean.parseBoolean(String.valueOf(body.getOrDefault("auto_fulfill", true)));
        return engine.checkout(auth.getName(), gateway, festive, autoFulfill);
    }

    @Operation(summary = "Admin-only: Manually advance order delivery state")
    @PostMapping("/orders/advance")
    public Map<String, Object> advance(@RequestBody Map<String, Object> body) {
        return engine.transitionOrder(String.valueOf(body.get("order_id")), "ADVANCE");
    }

    @Operation(summary = "Cancel active order and initiate gateway refund")
    @PostMapping("/orders/cancel")
    public Map<String, Object> cancel(@RequestBody Map<String, Object> body) {
        return engine.transitionOrder(String.valueOf(body.get("order_id")), "CANCEL");
    }

    @Operation(summary = "Fetch persistent SQL order history")
    @GetMapping("/orders")
    public Map<String, List<OrderEntity>> listOrders() {
        return Map.of("orders", engine.getAllOrders());
    }
}
