import controllers.CheckoutFacade;
import models.*;
import services.*;
import java.util.ArrayList;
import java.util.List;

public class EngineTest {
    public static void main(String[] args) {
        testDecoratorPricing();
        testCompositeBundle();
        testCommandUndo();
        testFraudValidationChain();
        testCheckoutAndCancellationFlow();
        System.out.println("ALL 5 ENGINE TESTS PASSED SUCCESSFULLY!");
    }

    private static void testDecoratorPricing() {
        Product p = new Product.BaseProduct("Keyboard", 3000.0);
        p = new Product.GiftWrapDecorator(p);
        p = new Product.ExpressShippingDecorator(p);

        assert p.getCost() == 3170.0 : "Expected 3170.0, got " + p.getCost();
        System.out.println("[PASS] Decorator Pricing & Description");
    }

    private static void testCompositeBundle() {
        Product.ProductBundle bundle = new Product.ProductBundle("WFH Combo", 500.0);
        bundle.add(new Product.BaseProduct("Keyboard", 3000.0));
        bundle.add(new Product.BaseProduct("Mouse", 1500.0));

        assert bundle.getCost() == 4000.0 : "Expected 4000.0 after bundle discount, got " + bundle.getCost();
        System.out.println("[PASS] Composite Product Bundle Pricing");
    }

    private static void testCommandUndo() {
        List<Product> cart = new ArrayList<>();
        CartCommand.CartInvoker invoker = new CartCommand.CartInvoker();
        Product mouse = new Product.BaseProduct("Mouse", 1500.0);

        invoker.run(new CartCommand.AddToCartCommand(cart, mouse));
        assert cart.size() == 1;
        invoker.undoLast();
        assert cart.isEmpty();
        System.out.println("[PASS] Command Pattern Undo");
    }

    private static void testFraudValidationChain() {
        User user = User.UserFactory.createUser("customer", "TestUser");
        List<Product> items = List.of(new Product.BaseProduct("Workstation", 120000.0));
        Order order = new Order.OrderBuilder("ORD-999", user).setItems(items).build();

        CheckoutFacade facade = new CheckoutFacade(
                new PaymentAdapter.StripeAdapter(new PaymentAdapter.StripeSDK()),
                new Validator.StockValidator(new Validator.FraudValidator(null))
        );

        assert !facade.placeOrder(order) : "High-value order must be blocked";
        System.out.println("[PASS] Chain of Responsibility Fraud Block");
    }

    private static void testCheckoutAndCancellationFlow() {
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

        assert facade.placeOrder(order);
        assert "SHIPPED".equals(order.getStatus());

        order.cancelOrder();
        assert "CANCELLED".equals(order.getStatus()) : "Order should transition to CANCELLED";
        assert order.logs.stream().anyMatch(l -> l.contains("[Refund]"));
        System.out.println("[PASS] Checkout, State Transition & Cancellation Refund");
    }
}
