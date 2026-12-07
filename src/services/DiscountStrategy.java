package services;

public interface DiscountStrategy {
    double applyDiscount(double amount);

    class NoDiscount implements DiscountStrategy {
        public double applyDiscount(double amount) { return amount; }
    }

    class FestiveDiscount implements DiscountStrategy {
        public double applyDiscount(double amount) { return amount * 0.90; } // 10% off
    }
}

