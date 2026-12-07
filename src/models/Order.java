package models;

import services.DiscountStrategy;
import services.OrderObserver;
import java.util.ArrayList;
import java.util.List;

public class Order {
    public interface OrderState {
        void next(Order order);
        void cancel(Order order);
    }

    public static class PendingState implements OrderState {
        public void next(Order order) { order.setState(new ShippedState(), "SHIPPED"); }
        public void cancel(Order order) {
            order.logs.add("[Refund] Initiated full refund of ₹" + order.calculateTotal());
            order.setState(new CancelledState(), "CANCELLED");
        }
    }

    public static class ShippedState implements OrderState {
        public void next(Order order) { order.setState(new DeliveredState(), "DELIVERED"); }
        public void cancel(Order order) {
            order.logs.add("[Refund] Return pickup scheduled & refund of ₹" + order.calculateTotal() + " initiated.");
            order.setState(new CancelledState(), "CANCELLED");
        }
    }

    public static class DeliveredState implements OrderState {
        public void next(Order order) { order.logs.add("[State] Order already delivered."); }
        public void cancel(Order order) { order.logs.add("[State] Cannot cancel a delivered order."); }
    }

    public static class CancelledState implements OrderState {
        public void next(Order order) { order.logs.add("[State] Cannot advance a cancelled order."); }
        public void cancel(Order order) { order.logs.add("[State] Order is already cancelled."); }
    }

    private final String orderId;
    private final User user;
    private List<Product> items = new ArrayList<>();
    private DiscountStrategy discountStrategy = new DiscountStrategy.NoDiscount();
    private final List<OrderObserver> observers = new ArrayList<>();
    private OrderState state = new PendingState();
    private String status = "PENDING";
    public final List<String> logs = new ArrayList<>();

    private Order(String orderId, User user) {
        this.orderId = orderId;
        this.user = user;
    }

    public String getOrderId() { return orderId; }
    public User getUser() { return user; }
    public List<Product> getItems() { return items; }
    public String getStatus() { return status; }

    public void setState(OrderState state, String status) {
        this.state = state;
        this.status = status;
        for (OrderObserver obs : observers) {
            obs.update(orderId, status, logs);
        }
    }

    public void advanceStatus() { state.next(this); }
    public void cancelOrder() { state.cancel(this); }

    public double calculateTotal() {
        double subtotal = items.stream().mapToDouble(Product::getCost).sum();
        return Math.round(discountStrategy.applyDiscount(subtotal) * 100.0) / 100.0;
    }

    public static class OrderBuilder {
        private final Order order;
        public OrderBuilder(String orderId, User user) { this.order = new Order(orderId, user); }
        public OrderBuilder setItems(List<Product> items) { order.items = new ArrayList<>(items); return this; }
        public OrderBuilder withDiscount(DiscountStrategy strategy) { order.discountStrategy = strategy; return this; }
        public OrderBuilder withObserver(OrderObserver observer) { order.observers.add(observer); return this; }
        public Order build() { return order; }
    }
}
