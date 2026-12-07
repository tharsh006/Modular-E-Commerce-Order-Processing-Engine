package tests;

import controllers.CheckoutFacade;
import models.*;
import services.*;
import java.util.ArrayList;
import java.util.List;

public class EngineTest {
    public static void main(String[] args) {
        testDecoratorPricing();
        testCommandUndo();
        testFraudValidationChain();
        testCheckoutStateAndObserver();
        System.out.println("ALL 4 ENGINE TESTS PASSED SUCCESSFULLY!");
    }

    private static void testDecoratorPricing() {
        Product p = new Product.BaseProduct("Keyboard", 3000.0);
        p = new Product.GiftWrapDecorator(p);
        p = new Product.ExpressShippingDecorator(p);

        assert p.getCost() == 3170.0 : "Expected 3170.0, got " + p.getCost();
        assert p.getDescription().contains("Gift Wrap") && p.getDescription().contains("Express Shipping");
        System.out.println("[PASS] Decorator Pricing & Description");
    }

    private static void testCommandUndo() {
        List<Product> cart = new ArrayList<>();
        CartCommand.CartInvoker invoker = new CartCommand.CartInvoker();
        Product mouse = new Product.BaseProduct("Mouse", 1500.0);

        invoker.run(new CartCommand.AddToCartCommand(cart, mouse));
        assert cart.size() == 1 : "Cart should have 1 item";

        invoker.undoLast();
        assert cart.isEmpty() : "Cart should be empty after undo";
        System.out.println("[PASS] Command Pattern Undo");
    }

    private static void testFraudValidationChain() {
        User user = User.UserFactory.createUser("customer", "TestUser");
        List<Product> items = List.of(new Product.BaseProduct("Workstation", 120000.0));

        Order order = new Order.OrderBuilder("ORD-999", user)
                .setItems(items)
                .build();

        CheckoutFacade facade = new CheckoutFacade(
                new PaymentAdapter.RazorpayAdapter(new PaymentAdapter.RazorpaySDK()),
                new Validator.StockValidator(new Validator.FraudValidator(null))
        );

        boolean result = facade.placeOrder(order);
        assert !result : "High-value order (>100,000) must be blocked by FraudValidator";
        System.out.println("[PASS] Chain of Responsibility Fraud Block");
    }

    private static void testCheckoutStateAndObserver() {
        User user = User.UserFactory.createUser("customer", "Aarav");
        List<Product> items = List.of(new Product.BaseProduct("Monitor", 10000.0));

        Order order = new Order.OrderBuilder("ORD-1000", user)
                .setItems(items)
                .withDiscount(new DiscountStrategy.FestiveDiscount())
                .withObserver(new OrderObserver.EmailNotifier())
                .build();

        CheckoutFacade facade = new CheckoutFacade(
                new PaymentAdapter.RazorpayAdapter(new PaymentAdapter.RazorpaySDK()),
                new Validator.StockValidator(new Validator.FraudValidator(null))
        );

        assert facade.placeOrder(order) : "Valid checkout should succeed";
        assert order.calculateTotal() == 9000.0 : "10% Festive discount should bring 10000 to 9000";
        assert "SHIPPED".equals(order.getStatus()) : "Status should advance to SHIPPED after checkout";

        order.advanceStatus();
        assert "DELIVERED".equals(order.getStatus()) : "Status should advance to DELIVERED";
        assert order.logs.stream().anyMatch(l -> l.contains("[Observer -> Email]")) : "Observer should log email alert";
        System.out.println("[PASS] Checkout Facade, Strategy, State & Observer");
    }
}
