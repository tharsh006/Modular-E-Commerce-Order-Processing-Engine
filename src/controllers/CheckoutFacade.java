package controllers;

import models.Order;
import services.PaymentAdapter;
import services.Validator;

public class CheckoutFacade {
    private final PaymentAdapter payment;
    private final Validator validator;

    public CheckoutFacade(PaymentAdapter payment, Validator validator) {
        this.payment = payment;
        this.validator = validator;
    }

    public boolean placeOrder(Order order) {
        String res = validator.handle(order);
        boolean valid = res.startsWith("OK:");
        order.logs.add("[Chain of Responsibility] " + res.substring(res.indexOf(':') + 1));
        if (!valid) return false;

        double total = order.calculateTotal();
        order.logs.add(payment.pay(total));
        order.advanceStatus();
        return true;
    }
}

