import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpExchange;
import controllers.CheckoutFacade;
import models.*;
import services.*;

import java.io.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;

public class Main {
    private static final List<Product> cart = new ArrayList<>();
    private static final CartCommand.CartInvoker invoker = new CartCommand.CartInvoker();
    private static final Map<String, Order> ordersDb = new LinkedHashMap<>();
    private static int orderCounter = 100;

    public static void main(String[] args) throws IOException {
        User.AppConfigSingleton.getInstance();
        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);

        server.createContext("/", exchange -> sendHtml(exchange, getDashboardHtml()));
        server.createContext("/api/cart/add", Main::handleAddCart);
        server.createContext("/api/cart/undo", Main::handleUndoCart);
        server.createContext("/api/checkout", Main::handleCheckout);
        server.createContext("/api/orders/advance", Main::handleAdvance);
        server.createContext("/api/orders/cancel", Main::handleCancel);
        server.createContext("/api/orders", Main::handleListOrders);

        server.setExecutor(null);
        server.start();
        System.out.println("Modular E-Commerce Engine running at http://localhost:8080");
    }

    private static void handleAddCart(HttpExchange ex) throws IOException {
        Map<String, String> body = parseSimpleJson(readBody(ex));
        String name = body.get("name");
        double price = Double.parseDouble(body.get("price"));

        Product p;
        if ("WFH Combo Bundle".equals(name)) {
            Product.ProductBundle bundle = new Product.ProductBundle("WFH Combo Bundle", 500.0);
            bundle.add(new Product.BaseProduct("Mechanical Keyboard", 3000.0));
            bundle.add(new Product.BaseProduct("Wireless Mouse", 1500.0));
            p = bundle;
        } else {
            p = new Product.BaseProduct(name, price);
        }

        if ("true".equals(body.get("gift_wrap"))) p = new Product.GiftWrapDecorator(p);
        if ("true".equals(body.get("express_shipping"))) p = new Product.ExpressShippingDecorator(p);

        invoker.run(new CartCommand.AddToCartCommand(cart, p));
        sendJson(ex, "{\"cart\":" + cartToJson() + "}");
    }

    private static void handleUndoCart(HttpExchange ex) throws IOException {
        invoker.undoLast();
        sendJson(ex, "{\"cart\":" + cartToJson() + "}");
    }

    private static void handleCheckout(HttpExchange ex) throws IOException {
        Map<String, String> body = parseSimpleJson(readBody(ex));
        orderCounter++;
        String custName = body.getOrDefault("customer_name", "Guest");
        User user = User.UserFactory.createUser("customer", custName.isEmpty() ? "Guest" : custName);
        DiscountStrategy strategy = "true".equals(body.get("festive_discount"))
                ? new DiscountStrategy.FestiveDiscount() : new DiscountStrategy.NoDiscount();

        PaymentAdapter adapter = switch (body.getOrDefault("gateway", "razorpay")) {
            case "stripe" -> new PaymentAdapter.StripeAdapter(new PaymentAdapter.StripeSDK());
            case "cod" -> new PaymentAdapter.CashOnDeliveryAdapter();
            default -> new PaymentAdapter.RazorpayAdapter(new PaymentAdapter.RazorpaySDK());
        };

        Order order = new Order.OrderBuilder("ORD-" + orderCounter, user)
                .setItems(cart)
                .withDiscount(strategy)
                .withObserver(new OrderObserver.EmailNotifier())
                .build();

        CheckoutFacade facade = new CheckoutFacade(
                adapter,
                new Validator.StockValidator(new Validator.FraudValidator(null))
        );

        boolean success = facade.placeOrder(order);
        if (success) {
            ordersDb.put(order.getOrderId(), order);
            OrderRepository.saveAll(ordersDb.values());
            cart.clear();
            invoker.clearHistory();
        }
        String logsJson = order.logs.stream().map(s -> "\"" + escape(s) + "\"").collect(Collectors.joining(",", "[", "]"));
        sendJson(ex, String.format("{\"success\":%b,\"order_id\":\"%s\",\"status\":\"%s\",\"logs\":%s}",
                success, order.getOrderId(), order.getStatus(), logsJson));
    }

    private static void handleAdvance(HttpExchange ex) throws IOException {
        Map<String, String> body = parseSimpleJson(readBody(ex));
        Order order = ordersDb.get(body.get("order_id"));
        if (order == null) { sendJson(ex, "{\"error\":\"Not found\"}"); return; }
        order.advanceStatus();
        OrderRepository.saveAll(ordersDb.values());
        String logsJson = order.logs.stream().map(s -> "\"" + escape(s) + "\"").collect(Collectors.joining(",", "[", "]"));
        sendJson(ex, String.format("{\"order_id\":\"%s\",\"status\":\"%s\",\"logs\":%s}",
                order.getOrderId(), order.getStatus(), logsJson));
    }

    private static void handleCancel(HttpExchange ex) throws IOException {
        Map<String, String> body = parseSimpleJson(readBody(ex));
        Order order = ordersDb.get(body.get("order_id"));
        if (order == null) { sendJson(ex, "{\"error\":\"Not found\"}"); return; }
        order.cancelOrder();
        OrderRepository.saveAll(ordersDb.values());
        String logsJson = order.logs.stream().map(s -> "\"" + escape(s) + "\"").collect(Collectors.joining(",", "[", "]"));
        sendJson(ex, String.format("{\"order_id\":\"%s\",\"status\":\"%s\",\"logs\":%s}",
                order.getOrderId(), order.getStatus(), logsJson));
    }

    private static void handleListOrders(HttpExchange ex) throws IOException {
        List<Map<String, String>> rows = OrderRepository.loadHistory();
        String json = rows.stream()
                .map(r -> String.format("{\"order_id\":\"%s\",\"customer\":\"%s\",\"total\":\"%s\",\"status\":\"%s\",\"items\":\"%s\"}",
                        escape(r.get("order_id")), escape(r.get("customer")), escape(r.get("total")),
                        escape(r.get("status")), escape(r.get("items"))))
                .collect(Collectors.joining(",", "[", "]"));
        sendJson(ex, "{\"orders\":" + json + "}");
    }

    private static String cartToJson() {
        return cart.stream()
                .map(i -> String.format("{\"desc\":\"%s\",\"cost\":%.2f}", escape(i.getDescription()), i.getCost()))
                .collect(Collectors.joining(",", "[", "]"));
    }

    private static String readBody(HttpExchange ex) throws IOException {
        return new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    }

    private static Map<String, String> parseSimpleJson(String json) {
        Map<String, String> map = new HashMap<>();
        json = json.replaceAll("[{}\"]", "");
        for (String pair : json.split(",")) {
            String[] kv = pair.split(":", 2);
            if (kv.length == 2) map.put(kv[0].trim(), kv[1].trim());
        }
        return map;
    }

    private static String escape(String s) { return s.replace("\"", "\\\""); }

    private static void sendJson(HttpExchange ex, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        ex.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(bytes); }
    }

    private static void sendHtml(HttpExchange ex, String html) throws IOException {
        byte[] bytes = html.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
        ex.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(bytes); }
    }

    private static String getDashboardHtml() {
        return """
        <!DOCTYPE html>
        <html>
        <head>
            <title>Modular E-Commerce Engine</title>
            <style>
                body { font-family: system-ui, sans-serif; max-width: 960px; margin: 30px auto; padding: 0 20px; background: #f8fafc; color: #1e293b; }
                .grid { display: grid; grid-template-columns: 1fr 1fr; gap: 20px; }
                .card { background: white; padding: 20px; border-radius: 10px; box-shadow: 0 2px 6px rgba(0,0,0,0.08); }
                h2 { margin-top: 0; font-size: 1.1rem; color: #0f172a; border-bottom: 1px solid #e2e8f0; padding-bottom: 8px; }
                button { background: #2563eb; color: white; border: none; padding: 8px 14px; border-radius: 6px; cursor: pointer; margin-top: 8px; margin-right: 4px; }
                button.secondary { background: #64748b; }
                button.success { background: #16a34a; }
                button.danger { background: #dc2626; }
                input, select { width: 100%; padding: 8px; margin: 6px 0; border: 1px solid #cbd5e1; border-radius: 6px; box-sizing: border-box; }
                .log-box { background: #0f172a; color: #38bdf8; padding: 14px; border-radius: 8px; font-family: monospace; font-size: 0.9rem; min-height: 110px; }
                .badge { display: inline-block; padding: 3px 8px; border-radius: 12px; font-size: 0.8rem; font-weight: bold; background: #dbeafe; color: #1e40af; }
                table { width: 100%; border-collapse: collapse; margin-top: 10px; font-size: 0.9rem; }
                th, td { text-align: left; padding: 8px; border-bottom: 1px solid #e2e8f0; }
            </style>
        </head>
        <body onload="loadHistory()">
            <h1>Modular E-Commerce & Order Processing Engine</h1>
            <div class="grid">
                <div class="card">
Use code with caution.
1. Product Customizer & Cart

Mechanical Keyboard (₹3000)

let currentOrderId = null;
function renderCart(items) {
document.getElementById('cartList').innerHTML = items.map(i => <li>${i.desc} — <b>₹${i.cost}</b></li>).join('');
}
async function addItem() {
const [name, price] = document.getElementById('prodSelect').value.split('|');
const res = await fetch('/api/cart/add', {
method: 'POST', body: JSON.stringify({
name, price: parseFloat(price),
gift_wrap: document.getElementById('giftWrap').checked,
express_shipping: document.getElementById('expressShip').checked
})
});
renderCart((await res.json()).cart);
}
async function undoCart() {
const res = await fetch('/api/cart/undo', { method: 'POST' });
renderCart((await res.json()).cart);
}
async function placeOrder() {
const res = await fetch('/api/checkout', {
method: 'POST', body: JSON.stringify({
customer_name: document.getElementById('custName').value,
gateway: document.getElementById('gatewaySelect').value,
festive_discount: document.getElementById('festive').checked
})
});
const data = await res.json();
document.getElementById('logs').innerHTML = data.logs.join('
');
if (data.success) {
currentOrderId = data.order_id;
document.getElementById('orderControl').style.display = 'block';
document.getElementById('activeOrderId').innerText = data.order_id;
document.getElementById('orderStatus').innerText = data.status;
renderCart([]);
loadHistory();
}
}
async function advanceOrder() {
const res = await fetch('/api/orders/advance', {
method: 'POST', body: JSON.stringify({ order_id: currentOrderId })
});
const data = await res.json();
document.getElementById('orderStatus').innerText = data.status;
document.getElementById('logs').innerHTML = data.logs.join('
');
loadHistory();
}
async function cancelOrder() {
const res = await fetch('/api/orders/cancel', {
method: 'POST', body: JSON.stringify({ order_id: currentOrderId })
});
const data = await res.json();
document.getElementById('orderStatus').innerText = data.status;
document.getElementById('logs').innerHTML = data.logs.join('
');
loadHistory();
}
async function loadHistory() {
const res = await fetch('/api/orders');
const data = await res.json();
if (!data.orders.length) return;
document.getElementById('historyBody').innerHTML = data.orders.map(o =>
<tr><td><b>${o.order_id}</b></td><td>${o.customer}</td><td>${o.items}</td><td>₹${o.total}</td><td><span class="badge">${o.status}</span></td></tr>
).join('');
}



""";
}
}
