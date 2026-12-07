package models;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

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

    class ProductBundle implements Product {
        private final String bundleName;
        private final double bundleDiscount;
        private final List<Product> items = new ArrayList<>();

        public ProductBundle(String bundleName, double bundleDiscount) {
            this.bundleName = bundleName;
            this.bundleDiscount = bundleDiscount;
        }

        public void add(Product product) { items.add(product); }

        public String getDescription() {
            String inner = items.stream().map(Product::getDescription).collect(Collectors.joining(" + "));
            return bundleName + " [" + inner + "]";
        }

        public double getCost() {
            double total = items.stream().mapToDouble(Product::getCost).sum();
            return Math.max(0, total - bundleDiscount);
        }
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
