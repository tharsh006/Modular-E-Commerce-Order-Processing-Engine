package services;

import models.Order;

public abstract class Validator {
    protected Validator next;
    public Validator(Validator next) { this.next = next; }

    public String handle(Order order) {
        if (next != null) return next.handle(order);
        return "OK:All validations passed.";
    }

    public static class StockValidator extends Validator {
        public StockValidator(Validator next) { super(next); }
        @Override
        public String handle(Order order) {
            if (order.getItems().isEmpty()) return "FAIL:Validation Failed: Cart is empty.";
            return super.handle(order);
        }
    }

    public static class FraudValidator extends Validator {
        public FraudValidator(Validator next) { super(next); }
        @Override
        public String handle(Order order) {
            if (order.calculateTotal() > 100000) {
                return "FAIL:Validation Failed: High-value order (> ₹1,00,000) flagged.";
            }
            return super.handle(order);
        }
    }
}

