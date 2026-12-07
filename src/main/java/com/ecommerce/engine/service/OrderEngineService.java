package com.ecommerce.engine.service;

import com.ecommerce.engine.model.OrderEntity;
import com.ecommerce.engine.repository.OrderJpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

@Service
public class OrderEngineService {

    // --- STRUCTURAL: DECORATOR & COMPOSITE ---
    public interface Product {
        String getDescription();
        double getCost();
    }

    public static class BaseProduct implements Product {
        private final String name;
        private final double price;
        public BaseProduct(String name, double price) { this.name = name; this.price = price; }
        public String getDescription() { return name; }
        public double getCost() { return price; }
    }

    public static class ProductBundle implements Product {
        private final String name;
        private final double discount;
        private final List<Product> items = new ArrayList<>();
        public ProductBundle(String name, double discount) { this.name = name; this.discount = discount; }
        public void add(Product p) { items.add(p); }
        public String getDescription() {
            return name + " [" + items.stream().map(Product::getDescription).collect(Collectors.joining(" + ")) + "]";
        }
        public double getCost() {
            return Math.max(0, items.stream().mapToDouble(Product::getCost).sum() - discount);
        }
    }

    public static class GiftWrapDecorator implements Product {
        private final Product product;
        public GiftWrapDecorator(Product p) { this.product = p; }
        public String getDescription() { return product.getDescription() + " + Gift Wrap"; }
        public double getCost() { return product.getCost() + 50.0; }
    }

    public static class ExpressShippingDecorator implements Product {
        private final Product product;
        public ExpressShippingDecorator(Product p) { this.product = p; }
        public String getDescription() { return product.getDescription() + " + Express Shipping"; }
        public double getCost() { return product.getCost() + 120.0; }
    }

    // --- BEHAVIORAL: COMMAND PATTERN (CART UNDO) ---
    private final Map<String, List<Product>> userCarts = new ConcurrentHashMap<>();
    private final Map<String, Deque<Product>> undoStacks = new ConcurrentHashMap<>();

    public List<Map<String, Object>> addToCart(String user, String name, double price, boolean giftWrap, boolean express) {
        Product p;
        if ("WFH Combo Bundle".equals(name)) {
            ProductBundle b = new ProductBundle("WFH Combo Bundle", 500.0);
            b.add(new BaseProduct("Mechanical Keyboard", 3000.0));
            b.add(new BaseProduct("Wireless Mouse", 1500.0));
            p = b;
        } else {
            p = new BaseProduct(name, price);
        }
        if (giftWrap) p = new GiftWrapDecorator(p);
        if (express) p = new ExpressShippingDecorator(p);

        userCarts.computeIfAbsent(user, k -> Collections.synchronizedList(new ArrayList<>())).add(p);
        undoStacks.computeIfAbsent(user, k -> new ArrayDeque<>()).push(p);
        return getCartView(user);
    }

    public List<Map<String, Object>> undoCart(String user) {
        Deque<Product> stack = undoStacks.get(user);
        List<Product> cart = userCarts.get(user);
        if (stack != null && !stack.isEmpty() && cart != null) {
            cart.remove(stack.pop());
        }
        return getCartView(user);
    }

    public List<Map<String, Object>> getCartView(String user) {
        return userCarts.getOrDefault(user, List.of()).stream()
                .map(i -> Map.<String, Object>of("desc", i.getDescription(), "cost", i.getCost()))
                .toList();
    }

    // --- STRUCTURAL: ADAPTER PATTERN (PAYMENT GATEWAYS) ---
    public interface PaymentGateway {
        String charge(double amount);
    }

    private PaymentGateway resolveGateway(String gateway) {
        return switch (gateway == null ? "razorpay" : gateway.toLowerCase()) {
            case "stripe" -> amt -> String.format("[Adapter -> Stripe] Charged ₹%.2f via Card", amt);
            case "cod" -> amt -> String.format("[Adapter -> COD] ₹%.2f scheduled for Cash on Delivery", amt);
            default -> amt -> String.format("[Adapter -> Razorpay] Charged ₹%.2f via UPI", amt);
        };
    }

    // --- REAL-TIME SSE & STATE + OBSERVER ---
    private final OrderJpaRepository repo;
    private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    private final AtomicInteger counter = new AtomicInteger(1000);

    public OrderEngineService(OrderJpaRepository repo) {
        this.repo = repo;
    }

    public SseEmitter subscribe() {
        SseEmitter emitter = new SseEmitter(0L);
        emitters.add(emitter);
        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> emitters.remove(emitter));
        broadcast("CONNECTED", "Spring Boot Real-Time SSE stream connected.");
        return emitter;
    }

    private void broadcast(String type, String message) {
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().data(Map.of("type", type, "message", message)));
            } catch (IOException e) {
                emitters.remove(emitter);
            }
        }
    }

    // --- FAÇADE + CHAIN OF RESPONSIBILITY + STRATEGY ---
    public Map<String, Object> checkout(String customer, String gateway, boolean festive, boolean autoFulfill) {
        String user = (customer == null || customer.isBlank()) ? "Guest" : customer;
        List<Product> cart = userCarts.getOrDefault(user, List.of());
        List<String> logs = new ArrayList<>();

        // Chain of Responsibility: Stock Check -> Fraud Check
        if (cart.isEmpty()) {
            logs.add("[Chain of Responsibility] Validation Failed: Cart is empty.");
            return Map.of("success", false, "logs", logs);
        }
        double subtotal = cart.stream().mapToDouble(Product::getCost).sum();
        double total = Math.round((festive ? subtotal * 0.90 : subtotal) * 100.0) / 100.0;

        if (total > 100000.0) {
            logs.add("[Chain of Responsibility] Validation Failed: High-value order (> ₹1,00,000) flagged for review.");
            return Map.of("success", false, "logs", logs);
        }
        logs.add("[Chain of Responsibility] Stock & Fraud validations passed.");

        // Adapter Payment
        logs.add(resolveGateway(gateway).charge(total));

        // Persist to SQL Database via Spring Data JPA
        String orderId = "ORD-" + counter.incrementAndGet();
        String itemsSummary = cart.stream().map(Product::getDescription).collect(Collectors.joining(" | "));
        OrderEntity entity = new OrderEntity(orderId, user, itemsSummary, total, gateway.toUpperCase(), "SHIPPED");
        repo.save(entity);

        logs.add("[JPA Repository] Saved " + orderId + " to H2 SQL database.");
        logs.add("[Observer -> Email] Order #" + orderId + " transitioned to SHIPPED.");
        broadcast("ORDER_UPDATE", "Order #" + orderId + " is now SHIPPED.");

        cart.clear();
        if (undoStacks.containsKey(user)) undoStacks.get(user).clear();

        if (autoFulfill) {
            scheduler.schedule(() -> transitionOrder(orderId, "ADVANCE"), 12, TimeUnit.SECONDS);
        }

        return Map.of("success", true, "order_id", orderId, "status", "SHIPPED", "logs", logs);
    }

    public Map<String, Object> transitionOrder(String orderId, String action) {
        OrderEntity order = repo.findById(orderId).orElse(null);
        if (order == null) return Map.of("error", "Order not found");

        List<String> logs = new ArrayList<>();
        String current = order.getStatus();

        if ("CANCEL".equals(action)) {
            if ("DELIVERED".equals(current) || "CANCELLED".equals(current)) {
                logs.add("[State] Cannot cancel order in " + current + " state.");
            } else {
                order.setStatus("CANCELLED");
                repo.save(order);
                logs.add("[Refund] Initiated refund of ₹" + order.getTotalAmount() + " via " + order.getPaymentGateway());
                logs.add("[Observer -> Email] Order #" + orderId + " CANCELLED.");
                broadcast("ORDER_UPDATE", "Order #" + orderId + " transitioned to CANCELLED.");
            }
        } else {
            if ("SHIPPED".equals(current)) {
                order.setStatus("DELIVERED");
                repo.save(order);
                logs.add("[Observer -> Email] Order #" + orderId + " transitioned to DELIVERED.");
                broadcast("ORDER_UPDATE", "Order #" + orderId + " transitioned to DELIVERED.");
            } else {
                logs.add("[State] Order is already " + current + ".");
            }
        }
        return Map.of("order_id", orderId, "status", order.getStatus(), "logs", logs);
    }

    public List<OrderEntity> getAllOrders() {
        return repo.findAllByOrderByCreatedAtDesc();
    }
}
