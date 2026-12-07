package models;

public interface Product {
    String getDescription();
    double getCost();

    class BaseProduct implements Product {
        private final String name;
        private final double price;

        public BaseProduct(String name, double price) {
            this.name = name;
            this.price = price;
        }
        public String getDescription() { return name; }
        public double getCost() { return price; }
    }

    abstract class ProductDecorator implements Product {
        protected final Product product;
        public ProductDecorator(Product product) { this.product = product; }
    }

    class GiftWrapDecorator extends ProductDecorator {
        public GiftWrapDecorator(Product product) { super(product); }
        public String getDescription() { return product.getDescription() + " + Gift Wrap"; }
        public double getCost() { return product.getCost() + 50.0; }
    }

    class ExpressShippingDecorator extends ProductDecorator {
        public ExpressShippingDecorator(Product product) { super(product); }
        public String getDescription() { return product.getDescription() + " + Express Shipping"; }
        public double getCost() { return product.getCost() + 120.0; }
    }
}

