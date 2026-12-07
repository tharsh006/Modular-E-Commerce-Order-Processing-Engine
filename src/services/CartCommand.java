package services;

import models.Product;
import java.util.List;
import java.util.Stack;

public interface CartCommand {
    void execute();
    void undo();

    class AddToCartCommand implements CartCommand {
        private final List<Product> cart;
        private final Product item;
        public AddToCartCommand(List<Product> cart, Product item) {
            this.cart = cart;
            this.item = item;
        }
        public void execute() { cart.add(item); }
        public void undo() { cart.remove(item); }
    }

    class CartInvoker {
        private final Stack<CartCommand> history = new Stack<>();
        public void run(CartCommand cmd) {
            cmd.execute();
            history.push(cmd);
        }
        public boolean undoLast() {
            if (!history.isEmpty()) {
                history.pop().undo();
                return true;
            }
            return false;
        }
        public void clearHistory() { history.clear(); }
    }
}

