# Modular E-Commerce & Order Processing Engine (v3.0)

An enterprise-grade, real-time e-commerce backend and order-processing dashboard built with **Spring Boot 3**, **Spring Data JPA (H2/PostgreSQL)**, and **Server-Sent Events (SSE)**. Engineered around **MVC architecture** and **Gang of Four (GoF) Design Patterns**, the system decouples product customization, undoable carts, fraud validation, multi-gateway payments, and event-driven fulfillment.

## Key Capabilities
- **Spring Boot 3 & RESTful API:** Clean dependency injection (`@Service`, `@RestController`), Jackson JSON serialization, and concurrent session management.
- **SQL Persistence (Spring Data JPA):** ACID-compliant order storage backed by an embedded H2 SQL database (`/h2-console`) and ready for PostgreSQL.
- **Real-Time Live Event Stream (SSE):** Pushes live order transitions (`SHIPPED` → `DELIVERED` / `CANCELLED`) to connected clients via `/api/events`.
- **Automated Fulfillment Scheduler:** Background worker automatically advances shipped orders to delivered status in real time.
- **Design Pattern Core:** Façade, Builder, Decorator, Composite, Strategy, Chain of Responsibility, Command, State, Observer, Adapter, and Factory.

## Quick Start

### Run Locally with Maven
```bash
mvn spring-boot:run
```
- **Dashboard:** `http://localhost:8080`
- **H2 Database Console:** `http://localhost:8080/h2-console` (JDBC URL: `jdbc:h2:file:./data/ecommercedb`, User: `sa`, Password: *(blank)*)

### Run with Docker
```bash
docker build -t ecommerce-engine:3.0 .
docker run -p 8080:8080 ecommerce-engine:3.0
```
