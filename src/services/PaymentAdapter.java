package services;

public interface PaymentAdapter {
    String pay(double amount);

    class RazorpaySDK {
        public String processUpi(double amount) {
            return String.format("[Adapter -> Razorpay] Charged ₹%.2f via UPI", amount);
        }
    }

    class StripeSDK {
        public String chargeCard(double amount) {
            return String.format("[Adapter -> Stripe] Charged ₹%.2f via International Card", amount);
        }
    }

    class RazorpayAdapter implements PaymentAdapter {
        private final RazorpaySDK sdk;
        public RazorpayAdapter(RazorpaySDK sdk) { this.sdk = sdk; }
        public String pay(double amount) { return sdk.processUpi(amount); }
    }

    class StripeAdapter implements PaymentAdapter {
        private final StripeSDK sdk;
        public StripeAdapter(StripeSDK sdk) { this.sdk = sdk; }
        public String pay(double amount) { return sdk.chargeCard(amount); }
    }

    class CashOnDeliveryAdapter implements PaymentAdapter {
        public String pay(double amount) {
            return String.format("[Adapter -> COD] ₹%.2f scheduled for collection upon delivery", amount);
        }
    }
}
