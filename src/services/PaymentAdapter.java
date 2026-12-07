package services;

public interface PaymentAdapter {
    String pay(double amount);

    class RazorpaySDK {
        public String processUpi(double amount) {
            return String.format("[Adapter -> Razorpay] Charged ₹%.2f via UPI", amount);
        }
    }

    class RazorpayAdapter implements PaymentAdapter {
        private final RazorpaySDK sdk;
        public RazorpayAdapter(RazorpaySDK sdk) { this.sdk = sdk; }
        public String pay(double amount) { return sdk.processUpi(amount); }
    }
}

