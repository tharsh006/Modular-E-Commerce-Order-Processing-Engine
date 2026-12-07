# Modular E-Commerce & Container Engine

[![Live Demo](https://shields.io)](https://onrender.com)
[![Docker Hub](https://shields.io)](https://docker.com)
[![CI/CD](https://shields.io)](#devops--cicd-pipeline)

An interactive, cloud-deployed **E-Commerce Order Processing Engine** engineered to demonstrate core **Software Design Patterns** in real time, backed by a fully automated **Docker + GitHub Actions + Render** CI/CD delivery pipeline.

**Live Application:** [https://onrender.com](https://onrender.com)  
*(Note: Hosted on Render's Free Tier—if inactive for 15+ minutes, the initial load may take ~30–50 seconds while the container wakes up.)*

---

## Key Features

- **Real-Time Design Pattern Sandbox:** Visualizes how Creational, Structural, and Behavioral patterns interact during a live e-commerce checkout flow.
- **Live Pattern Execution Terminal:** Timestamped console output tracking every command execution, undo operation, discount strategy, and state transition.
- **Interactive Order State Machine:** Step-by-step lifecycle management (`PLACED` → `PACKED` → `SHIPPED` → `DELIVERED`) with instant UI observer updates.
- **Client-Side UI Protection:** Configured with DOM event guards preventing casual text selection, element dragging, and right-click context menus.
- **Zero-Touch Automated Deployment:** Pushing code to GitHub automatically builds a fresh Nginx Alpine container image, publishes it to Docker Hub, and triggers a Render cloud deployment.

---

## Software Design Patterns Implemented

| Pattern | Category | Role in the Application |
| :--- | :--- | :--- |
| **Decorator** | Structural | Dynamically wraps base products (e.g., *Mechanical Keyboard*) with add-ons (`+ Gift Wrap`, `+ Express Shipping`) and recalculates pricing at runtime. |
| **Command** | Behavioral | Encapsulates cart actions (`Add to Cart`) as executable objects, enabling a clean `Undo Last` rollback stack. |
| **Builder** | Creational | Constructs complex order receipts (`Order ID`, customer details, decorated line items, final total, initial state) step-by-step. |
| **Strategy** | Behavioral | Swaps pricing algorithms dynamically at checkout (Standard Pricing vs. `10% Festive Discount`). |
| **Facade** | Structural | Simplifies multi-step checkout validation, discount calculation, order creation, and cart reset behind a single `Place Order via Facade` trigger. |
| **State** | Behavioral | Enforces sequential order lifecycle transitions (`PLACED` → `PACKED` → `SHIPPED` → `DELIVERED`) and locks completed orders. |
| **Observer** | Behavioral | Automatically notifies the execution log terminal and updates the Order History tracker whenever order states change. |

---

## DevOps & CI/CD Pipeline

This project follows a containerized continuous delivery workflow:

```text
Ubuntu Local Dev ──▶ GitHub Push (v3-spring-boot) ──▶ GitHub Actions Runner
                                                             │
                                        ┌────────────────────┴────────────────────┐
                                        ▼                                         ▼
                             Builds Alpine Nginx Image                  Pings Render Deploy Hook
                             & Pushes to Docker Hub                     & Updates Live HTTPS Site
```

### Tech Stack
- **Frontend Engine:** HTML5, CSS3, Vanilla JavaScript (ES6+)
- **Web Server & Container:** Nginx (`nginx:alpine`), Docker
- **Container Registry:** Docker Hub (`tharsh006/my-app:latest`)
- **CI/CD Automation:** GitHub Actions
- **Cloud Hosting:** Render Web Services

---

## 🛠️ Running Locally with Docker

You can pull and run the exact production container on any machine with Docker installed:

```bash
# Pull the latest image from Docker Hub
docker pull tharsh006/my-app:latest

# Run the container on port 8080
docker run -d --name ecommerce-engine -p 8080:80 tharsh006/my-app:latest
```

Then open **`http://localhost:8080`** in your browser.

---

## Project Structure

```text
Modular-E-Commerce-Order-Processing-Engine/
├── .github/
│   └── workflows/
│       └── deploy.yml          # Automated Docker build, push & Render deploy pipeline
├── my-render-app/
│   ├── Dockerfile              # Lightweight Nginx Alpine container definition
│   └── index.html              # Interactive E-Commerce Design Pattern Engine UI
├── src/                        # Core Java / Spring Boot backend architecture
├── pom.xml                     # Maven project configuration
└── README.md                   # Project documentation
```

---

## Author

**Tarrsan Vijay**  
- GitHub: [@tharsh006](https://github.com)  
- Live Deployment: [my-app-latest-6117.onrender.com](https://onrender.com)
