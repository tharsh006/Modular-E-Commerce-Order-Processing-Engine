# Modular E-Commerce & Order Processing Engine

A lightweight, extensible e-commerce backend and interactive order-processing dashboard built in pure **Java** with **zero external dependencies**. Engineered around **MVC architecture** and **Gang of Four (GoF) Design Patterns**, the system decouples product customization, cart operations, fraud validation, dynamic pricing, payment gateways, and order lifecycle notifications so new business rules can be plugged in without modifying core checkout code.

---

## Key Features

- **Dynamic Product Add-Ons:** Stack optional services (Gift Wrap, Express Shipping) onto base products at runtime without subclass explosion.
- **Undoable Shopping Cart:** Encapsulates cart mutations as reversible command objects with a full action history stack.
- **Pluggable Validation Pipeline:** Sequential pre-checkout checks for inventory availability and high-value fraud detection (`> ₹1,00,000`).
- **Runtime Pricing Engine:** Swap promotional discount rules (e.g., Festive 10% Off, Standard Pricing) dynamically at checkout.
- **Gateway-Agnostic Payments:** Unified payment interface backed by an adapter layer for external payment SDKs (Razorpay UPI).
- **Event-Driven Order Lifecycle:** Strict finite-state transitions (`PENDING` → `SHIPPED` → `DELIVERED`) with automated subscriber alerts.
- **Embedded Web Dashboard & Live Execution Console:** Zero-dependency HTTP server (`com.sun.net.httpserver`) serving an interactive UI and real-time event logs.

---

## Architecture & Design Overview

```text
Modular-E-Commerce-Order-Processing-Engine/
├── src/
│   ├── models/
│   │   ├── Product.java          # Decorator pattern for composable product add-ons
│   │   ├── User.java             # Factory Method & Singleton app configuration
│   │   └── Order.java            # Builder pattern & State-driven order lifecycle
│   ├── services/
│   │   ├── CartCommand.java      # Command pattern with undo stack for cart operations
│   │   ├── Validator.java        # Chain of Responsibility for pre-checkout checks
│   │   ├── DiscountStrategy.java # Strategy pattern for runtime discount algorithms
│   │   ├── OrderObserver.java    # Observer pattern for automated status notifications
│   │   └── PaymentAdapter.java   # Adapter pattern isolating third-party payment SDKs
│   ├── controllers/
│   │   └── CheckoutFacade.java   # Façade orchestrating validation, billing & state updates
│   └── Main.java                 # Lightweight HTTP server, REST endpoints & web dashboard
└── .gitignore
```

| Pattern | Component | Engineering Purpose |
| :--- | :--- | :--- |
| **Façade** | `CheckoutFacade` | Exposes a single `placeOrder()` entry point over multi-step checkout logic. |
| **Builder** | `Order.OrderBuilder` | Constructs complex `Order` instances cleanly without telescoping constructors. |
| **Decorator** | `ProductDecorator` | Wraps `BaseProduct` instances dynamically to compute stacked costs and descriptions. |
| **Strategy** | `DiscountStrategy` | Decouples pricing calculations from order models for easy promo expansion. |
| **Chain of Responsibility** | `Validator` | Chains independent validation handlers (`StockValidator` → `FraudValidator`). |
| **Command** | `CartCommand` | Turns cart actions into objects to support `undoLast()` state rollback. |
| **State** | `Order.OrderState` | Enforces valid order status transitions without conditional branching. |
| **Observer** | `OrderObserver` | Broadcasts order status changes to decoupled notification channels. |
| **Adapter** | `PaymentAdapter` | Standardizes third-party gateway APIs behind a uniform `pay()` contract. |
| **Factory & Singleton** | `UserFactory`, `AppConfigSingleton` | Centralizes user instantiation and global store configuration. |

---

## Quick Start

### Prerequisites
- **Java Development Kit (JDK) 17+**

### Build & Run
```bash
mkdir -p bin
javac -d bin src/models/*.java src/services/*.java src/controllers/*.java src/Main.java
java -cp bin Main
```
Open **`http://localhost:8080`** in your browser.

---

## REST API Endpoints

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `GET` | `/` | Serves the interactive order-processing dashboard |
| `POST` | `/api/cart/add` | Adds a base or decorated product to the cart |
| `POST` | `/api/cart/undo` | Reverts the most recent cart addition |
| `POST` | `/api/checkout` | Validates, processes payment, and initializes an order |
| `POST` | `/api/orders/advance` | Transitions an active order to its next lifecycle state |

---

## Future Roadmap

- [ ] **Database Persistence:** Migrate in-memory storage to PostgreSQL / MySQL using JDBC or Spring Data JPA.
- [ ] **Spring Boot Migration:** Port the embedded `HttpServer` to Spring Boot for production-grade dependency injection, validation, and OpenAPI docs.
- [ ] **Multi-Gateway & Refund Support:** Add Stripe and Cash-on-Delivery adapters alongside a `CancelledState` refund workflow.
- [ ] **Product Bundles:** Introduce a Composite pattern catalog for bundled combo deals.
- [ ] **Authentication & RBAC:** Add JWT authentication and a Protection Proxy for admin-only fulfillment actions.
- [ ] **Automated Test Suite:** Add JUnit 5 unit and integration tests for all service pipelines.
