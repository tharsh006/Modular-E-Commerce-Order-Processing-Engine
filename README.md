# Modular E-Commerce & Order Processing Engine

A production-grade backend and order-processing dashboard built with **Java 17**, **Spring Boot 3**, **Spring Security (JWT RBAC)**, **Spring Data JPA (PostgreSQL / H2)**, **Server-Sent Events (SSE)**, and **Docker Compose**, leveraging MVC design and 11 GoF design patterns for extensible workflows.

---

## Architecture & Engineering Highlights

- **Stateless Security & RBAC:** JWT authentication (`JwtService`) with role-based protection (`ROLE_CUSTOMER` vs. `ROLE_ADMIN`).
- **Real-Time Event Streaming (SSE):** Persistent `/api/events` stream (`SseEmitter`) broadcasting live order status transitions.
- **Automated Background Fulfillment:** Non-blocking `ScheduledExecutorService` simulating asynchronous delivery.
- **Dual SQL Persistence:** Embedded **H2** for local development and **PostgreSQL 16** via Docker Compose.
- **Extensible Domain Core:** Utilizes Façade, Builder, Decorator, Composite, Strategy, Chain of Responsibility, Command, State, Observer, Adapter, and Factory patterns.
- **Observability & API Docs:** Swagger / OpenAPI UI (`/swagger-ui.html`), Actuator health probes, and JUnit 5 + `MockMvc` tests.

---

## Project Structure

```text
Modular-E-Commerce-Order-Processing-Engine/
├── src/
│   ├── main/java/com/ecommerce/engine/
│   │   ├── controller/      # AuthController & OrderController
│   │   ├── model/           # OrderEntity (JPA)
│   │   ├── repository/      # OrderJpaRepository
│   │   ├── security/        # JwtService & SecurityConfig
│   │   ├── service/         # OrderEngineService (GoF, SSE, Scheduler)
│   │   └── EngineApplication.java
│   └── test/java/com/ecommerce/engine/
│       └── EngineIntegrationTest.java
├── Dockerfile               # Multi-stage Temurin 17 JRE build
├── docker-compose.yml       # App + PostgreSQL 16 stack
└── pom.xml
```

---

## Quick Start & Endpoints

- **Docker Compose Stack:** `docker compose up --build`
- **Local Dev (H2):** `mvn spring-boot:run`
- **Tests:** `mvn test`

| Service / Endpoint | URL | Access |
| :--- | :--- | :--- |
| **Interactive Dashboard** | `http://localhost:8080` | Public |
| **Swagger / OpenAPI UI** | `http://localhost:8080/swagger-ui.html` | Public |
| **Actuator Health Check** | `http://localhost:8080/actuator/health` | Public |
| **H2 Database Console** | `http://localhost:8080/h2-console` | Local Dev |

Core REST endpoints include `/api/auth/login`, `/api/events` (SSE), cart and checkout operations, and admin order advancement/cancellation.
