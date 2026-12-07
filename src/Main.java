import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpExchange;
import controllers.CheckoutFacade;
import models.*;
import services.*;

import java.io.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

public class Main {
    private static final Map<String, List<Product>> userCarts = new ConcurrentHashMap<>();
    private static final Map<String, CartCommand.CartInvoker> userInvokers = new ConcurrentHashMap<>();
    private static final Map<String, Order> ordersDb = new ConcurrentHashMap<>();
    private static final List<OutputStream> sseClients = new CopyOnWriteArrayList<>();
    private static final AtomicInteger orderCounter = new AtomicInteger(100);
    private static final ScheduledExecutorService fulfillmentWorker = Executors.newSingleThreadScheduledExecutor();

    public static void main(String[] args) throws IOException {
        User.AppConfigSingleton.getInstance();
        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);

        server.createContext("/", exchange -> sendHtml(exchange, getDashboardHtml()));
        server.createContext("/api/events", Main::handleSseStream);
        server.createContext("/api/cart/add", Main::handleAddCart);
        server.createContext("/api/cart/undo", Main::handleUndoCart);
        server.createContext("/api/checkout", Main::handleCheckout);
        server.createContext("/api/orders/advance", Main::handleAdvance);
        server.createContext("/api/orders/cancel", Main::handleCancel);
        server.createContext("/api/orders", Main::handleListOrders);

        // Multi-threaded request handling for concurrent users
        server.setExecutor(Executors.newFixedThreadPool(10));
        server.start();
        System.out.println("Modular E-Commerce Engine v2.0 (Real-Time SSE) running at http://localhost:8080");
    }

    private static List<Product> getCart(String user) {
        return userCarts.computeIfAbsent(user, k -> Collections.synchronizedList(new ArrayList<>()));
    }

    private static CartCommand.CartInvoker getInvoker(String user) {
        return userInvokers.computeIfAbsent(user, k -> new CartCommand.CartInvoker());
    }

    private static void handleSseStream(HttpExchange ex) throws IOException {
        ex.getResponseHeaders().set("Content-Type", "text/event-stream; charset=UTF-8");
        ex.getResponseHeaders().set("Cache-Control", "no-cache");
        ex.getResponseHeaders().set("Connection", "keep-alive");
        ex.sendResponseHeaders(200, 0);

        OutputStream os = ex.getResponseBody();
        sseClients.add(os);
        broadcastEvent("CONNECTED", "Real-time event stream active.");
    }

    private static void broadcastEvent(String type, String message) {
        String payload = String.format("data: {\"type\":\"%s\",\"message\":\"%s\"}\n\n",
                escape(type), escape(message));
        byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);
        for (OutputStream client : sseClients) {
            try {
                client.write(bytes);
                client.flush();
            } catch (IOException e) {
                sseClients.remove(client);
            }
        }
    }

    private static void handleAddCart(HttpExchange ex) throws IOException {
        Map<String, String> body = parseSimpleJson(readBody(ex));
        String cust = body.getOrDefault("customer_name", "Guest");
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

        getInvoker(cust).run(new CartCommand.AddToCartCommand(getCart(cust), p));
        sendJson(ex, "{\"cart\":" + cartToJson(getCart(cust)) + "}");
    }

    private static void handleUndoCart(HttpExchange ex) throws IOException {
        Map<String, String> body = parseSimpleJson(readBody(ex));
        String cust = body.getOrDefault("customer_name", "Guest");
        getInvoker(cust).undoLast();
        sendJson(ex, "{\"cart\":" + cartToJson(getCart(cust)) + "}");
    }

    private static void handleCheckout(HttpExchange ex) throws IOException {
        Map<String, String> body = parseSimpleJson(readBody(ex));
        int idNum = orderCounter.incrementAndGet();
        String custName = body.getOrDefault("customer_name", "Guest");
        if (custName.isEmpty()) custName = "Guest";

        User user = User.UserFactory.createUser("customer", custName);
        DiscountStrategy strategy = "true".equals(body.get("festive_discount"))
                ? new DiscountStrategy.FestiveDiscount() : new DiscountStrategy.NoDiscount();

        PaymentAdapter adapter = switch (body.getOrDefault("gateway", "razorpay")) {
            case "stripe" -> new PaymentAdapter.StripeAdapter(new PaymentAdapter.StripeSDK());
            case "cod" -> new PaymentAdapter.CashOnDeliveryAdapter();
            default -> new PaymentAdapter.RazorpayAdapter(new PaymentAdapter.RazorpaySDK());
        };

        List<Product> cart = getCart(custName);
        Order order = new Order.OrderBuilder("ORD-" + idNum, user)
                .setItems(cart)
                .withDiscount(strategy)
                .withObserver(new OrderObserver.EmailNotifier())
                .withObserver((orderId, status, logs) ->
                        broadcastEvent("ORDER_UPDATE", "Order #" + orderId + " transitioned to " + status))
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
            getInvoker(custName).clearHistory();

            // Background auto-delivery simulation after 12 seconds if not cancelled
            if ("true".equals(body.get("auto_fulfill"))) {
                fulfillmentWorker.schedule(() -> {
                    if ("SHIPPED".equals(order.getStatus())) {
                        order.advanceStatus();
                        OrderRepository.saveAll(ordersDb.values());
                    }
                }, 12, TimeUnit.SECONDS);
            }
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

    private static String cartToJson(List<Product> cart) {
        synchronized (cart) {
            return cart.stream()
                    .map(i -> String.format("{\"desc\":\"%s\",\"cost\":%.2f}", escape(i.getDescription()), i.getCost()))
                    .collect(Collectors.joining(",", "[", "]"));
        }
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
    private static String escape(String s) { return s.replace("\\", "\\\\").replace("\"", "\\\""); }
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
}private static String getDashboardHtml() {
return """



Modular E-Commerce Engine v2.0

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
.live-dot { display: inline-block; width: 10px; height: 10px; background: #16a34a; border-radius: 50%; margin-right: 6px; }
table { width: 100%; border-collapse: collapse; margin-top: 10px; font-size: 0.9rem; }
th, td { text-align: left; padding: 8px; border-bottom: 1px solid #e2e8f0; }



Modular E-Commerce Engine Live SSE Stream


1. Session Cart & Product Customizer


Mechanical Keyboard (₹3000)
Wireless Mouse (₹1500)
WFH Combo Bundle: Keyboard + Mouse (₹4000 - Save ₹500)
Gaming Monitor (₹25000)
Luxury Workstation (₹120000 - Fraud Check)
 + Gift Wrap (₹50)
 + Express Shipping (₹120)
Add to Cart
Undo Last
2. Checkout & Automated Fulfillment

Razorpay (UPI)
Stripe (Card)
Cash on Delivery
 Apply Festive 10% Discount
 Auto-Deliver in 12s (Background Worker)
Place Order

Order:  | Status: 

Advance Now
Cancel & Refund


3. Real-Time Event & Execution Stream
Connecting to live SSE event stream...
4. Persistent Order History

Order ID	Customer	Items	Total (₹)	Status
No orders placed yet.

let currentOrderId = null;
function init() {
loadHistory();
const evtSource = new EventSource('/api/events');
evtSource.onmessage = function(e) {
const data = JSON.parse(e.data);
const logBox = document.getElementById('logs');
logBox.innerHTML += <br>[SSE ${data.type}] ${data.message};
if (data.type === 'ORDER_UPDATE') {
loadHistory();
if (currentOrderId && data.message.includes(currentOrderId)) {
const parts = data.message.split(' ');
document.getElementById('orderStatus').innerText = parts[parts.length - 1];
}
}
};
}
function renderCart(items) {
document.getElementById('cartList').innerHTML = items.map(i => <li>${i.desc} — <b>₹${i.cost}</b></li>).join('');
}
async function addItem() {
const [name, price] = document.getElementById('prodSelect').value.split('|');
const res = await fetch('/api/cart/add', {
method: 'POST', body: JSON.stringify({
customer_name: document.getElementById('custName').value,
name, price: parseFloat(price),
gift_wrap: document.getElementById('giftWrap').checked,
express_shipping: document.getElementById('expressShip').checked
})
});
renderCart((await res.json()).cart);
}
async function undoCart() {
const res = await fetch('/api/cart/undo', {
method: 'POST', body: JSON.stringify({ customer_name: document.getElementById('custName').value })
});
renderCart((await res.json()).cart);
}
async function placeOrder() {
const res = await fetch('/api/checkout', {
method: 'POST', body: JSON.stringify({
customer_name: document.getElementById('custName').value,
gateway: document.getElementById('gatewaySelect').value,
festive_discount: document.getElementById('festive').checked,
auto_fulfill: document.getElementById('autoFulfill').checked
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

