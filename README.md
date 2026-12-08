<div align="center">

# 📦 inventory-service

**A Spring Boot microservice that keeps product stock and tells [order-service](https://github.com/rohan-2702/order-service) whether an order can be filled.**

![Java](https://img.shields.io/badge/Java-21-orange?logo=openjdk)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2.0-6DB33F?logo=springboot&logoColor=white)
![Maven](https://img.shields.io/badge/build-Maven-C71A36?logo=apachemaven)
![Port](https://img.shields.io/badge/port-8082-blue)
![Architecture](https://img.shields.io/badge/architecture-microservices-purple)

[Architecture](#-architecture) •
[Quick start](#-quick-start) •
[API](#-api) •
[Stock data](#-stock-data) •
[Try it](#-try-it-yourself) •
[Configuration](#-configuration) •
[Project layout](#-project-layout) •
[Contributing](#-contributing)

</div>

---

## 📖 What is this?

`inventory-service` is one of the services in a small **distributed backend system** built as microservices. Each service:

- is its own Spring Boot app with its **own repository, build and port**
- owns **one business capability**
- talks to the other services over **HTTP/REST**, never through a shared database or shared code

This service owns **stock**. No other service reads or changes stock directly. They ask this service over HTTP.

| Service | Responsibility | Port | Repo |
|---|---|---|---|
| 🛒 **order-service** | Takes order requests and decides `ACCEPTED` / `REJECTED` | `8081` | [order-service](https://github.com/rohan-2702/order-service) |
| 📦 **inventory-service** *(this repo)* | Knows how much stock each product has | `8082` | [inventory-service](https://github.com/rohan-2702/inventory-service) |

---

## 🏗 Architecture

```mermaid
flowchart LR
    C([👤 Client<br/>curl / Postman / browser])

    subgraph OS["🛒 order-service :8081"]
        direction TB
        OC[OrderController<br/><code>POST /api/orders</code>]
        IC[InventoryClient<br/><i>RestClient</i>]
        OC --> IC
    end

    subgraph IS["📦 inventory-service :8082"]
        direction TB
        IVC[InventoryController<br/><code>GET /api/inventory/check</code>]
        IVS[InventoryService<br/><i>business rule</i>]
        DB[("🗃 In-memory stock<br/>HashMap&lt;productId, units&gt;")]
        IVC --> IVS --> DB
    end

    C -- "place order" --> OC
    IC -- "HTTP GET<br/>is it in stock?" --> IVC
    C -. "can also call directly" .-> IVC
```

### 🔄 What happens on a stock check

```mermaid
sequenceDiagram
    autonumber
    participant Order as 🛒 order-service
    participant Ctrl as 📦 InventoryController
    participant Svc as 📦 InventoryService

    Order->>Ctrl: GET /api/inventory/check?productId=101&quantity=2
    Ctrl->>Svc: isInStock(101, 2)
    Svc->>Svc: stock for 101 = 10
    Svc-->>Ctrl: true
    Ctrl-->>Order: 200 true

    Note over Order,Svc: order-service turns true into ACCEPTED<br/>and false into REJECTED
```

### 🧠 Decision logic

```mermaid
flowchart TD
    A[Request: productId, quantity] --> P{Both params present<br/>and numeric?}
    P -- No --> X[💥 400 Bad Request]
    P -- Yes --> B{quantity > 0?}
    B -- No --> F[❌ false]
    B -- Yes --> K{Product known?}
    K -- No, counts as 0 stock --> F
    K -- Yes --> D{stock ≥ quantity?}
    D -- Yes --> T[✅ true]
    D -- No --> F
```

<details>
<summary><b>🔍 The code behind it</b></summary>

```java
public boolean isInStock(Long productId, int quantity) {
    int availablestock = inventory.getOrDefault(productId, 0);
    return quantity > 0 && availablestock >= quantity;
}
```
</details>

---

## 🚀 Quick start

### Prerequisites

- **Java 21**
- Nothing else: the Maven wrapper (`./mvnw`) downloads Maven for you

### 1. Start inventory-service (port 8082)

```bash
git clone https://github.com/rohan-2702/inventory-service.git
cd inventory-service
./mvnw spring-boot:run
```

When the log shows `Tomcat started on port 8082`, it's ready.

### 2. (Optional) Start order-service (port 8081)

inventory-service runs fine by itself. Start order-service too if you want to place orders end to end:

```bash
git clone https://github.com/rohan-2702/order-service.git
cd order-service
./mvnw spring-boot:run
```

> [!IMPORTANT]
> Start inventory-service **first**. order-service calls it on every order, and every order fails with a `500` if it isn't running.

<details>
<summary><b>🪟 On Windows?</b></summary>

Use `mvnw.cmd` instead of `./mvnw`:

```bat
mvnw.cmd spring-boot:run
```
</details>

<details>
<summary><b>📦 Build a runnable JAR instead</b></summary>

```bash
./mvnw clean package
java -jar target/inventory-service-0.0.1-SNAPSHOT.jar
```
</details>

<details>
<summary><b>🧪 Run the tests</b></summary>

```bash
./mvnw test
```
</details>

---

## 📡 API

### `GET /api/inventory/check`

Checks whether the requested quantity of one product is available.

**Query parameters**

| Param | Type | Required | Description |
|---|---|:---:|---|
| `productId` | `number` | ✅ | ID of the product to check |
| `quantity` | `number` | ✅ | How many units are wanted |

```http
GET /api/inventory/check?productId=101&quantity=2
```

**Response**

A bare JSON boolean with status `200 OK`:

| Body | Meaning |
|---|---|
| `true` | `quantity > 0` **and** stock ≥ `quantity` |
| `false` | Not enough stock, unknown product, or `quantity ≤ 0` |

<details>
<summary><b>✅ Example: in stock</b></summary>

```bash
curl -s "http://localhost:8082/api/inventory/check?productId=101&quantity=2"
```
```json
true
```
</details>

<details>
<summary><b>❌ Example: out of stock</b></summary>

```bash
curl -s "http://localhost:8082/api/inventory/check?productId=104&quantity=1"
```
```json
false
```
</details>

<details>
<summary><b>💥 Example: missing parameter</b></summary>

```bash
curl -i "http://localhost:8082/api/inventory/check?productId=101"
```
```text
HTTP/1.1 400
```
</details>

---

## 🗃 Stock data

The service starts with this stock. It is set in the constructor of [`InventoryService`](src/main/java/com/example/inventory_service/service/InventoryService.java) and held in memory.

| Product ID | Units in stock | Status | Stock level |
|:---:|:---:|:---:|---|
| `101` | 10 | 🟢 In stock | `█░░░░░░░░░` |
| `102` | 20 | 🟢 In stock | `██░░░░░░░░` |
| `103` | 50 | 🟢 In stock | `█████░░░░░` |
| `104` | 0 | 🔴 Out of stock | `░░░░░░░░░░` |
| `105` | 100 | 🟢 In stock | `██████████` |
| any other ID | 0 | ⚪ Unknown | `░░░░░░░░░░` |

**Total:** 5 products, 180 units, 4 in stock.

```java
inventory.put(101L, 10);
inventory.put(102L, 20);
inventory.put(103L, 50);
inventory.put(104L, 0);
inventory.put(105L, 100);
```

> [!NOTE]
> Stock is **reset on every restart** and checking stock does **not** reduce it. Ordering 5 units of `101` twice still leaves 10. There is no database yet.

<details>
<summary><b>✏️ Change the demo stock</b></summary>

Edit the `inventory.put(...)` lines in `InventoryService`'s constructor and restart the service. With `spring-boot-devtools` on the classpath, `./mvnw spring-boot:run` restarts automatically when the class is recompiled.
</details>

---

## 🧪 Try it yourself

Pick a row, paste the command and check you get the expected answer:

| Product ID | Stock | Ask for… | Expected | Why |
|:---:|:---:|:---:|:---:|---|
| `101` | 10 | 2 | ✅ `true` | Enough stock |
| `101` | 10 | 10 | ✅ `true` | Exactly all of it |
| `101` | 10 | 11 | ❌ `false` | Not enough |
| `103` | 50 | 25 | ✅ `true` | Enough stock |
| `104` | 0 | 1 | ❌ `false` | Out of stock |
| `105` | 100 | 0 | ❌ `false` | Quantity must be > 0 |
| `999` | — | 1 | ❌ `false` | Unknown product |

```bash
# ✅ true: enough stock
curl -s "http://localhost:8082/api/inventory/check?productId=101&quantity=2"

# ✅ true: exactly all of it
curl -s "http://localhost:8082/api/inventory/check?productId=101&quantity=10"

# ❌ false: asking for one too many
curl -s "http://localhost:8082/api/inventory/check?productId=101&quantity=11"

# ❌ false: out of stock
curl -s "http://localhost:8082/api/inventory/check?productId=104&quantity=1"

# ❌ false: unknown product
curl -s "http://localhost:8082/api/inventory/check?productId=999&quantity=1"
```

<details>
<summary><b>🌐 Prefer a browser?</b></summary>

GET requests work straight from the address bar:

- http://localhost:8082/api/inventory/check?productId=103&quantity=25 → `true`
- http://localhost:8082/api/inventory/check?productId=104&quantity=1 → `false`
</details>

<details>
<summary><b>🔗 End to end through order-service</b></summary>

With both services running:

```bash
# ✅ ACCEPTED
curl -s -X POST http://localhost:8081/api/orders \
  -H "Content-Type: application/json" \
  -d '{"productId": 102, "quantity": 3}'

# ❌ REJECTED
curl -s -X POST http://localhost:8081/api/orders \
  -H "Content-Type: application/json" \
  -d '{"productId": 104, "quantity": 1}'
```

```json
{ "productId": 102, "quantity": 3, "status": "ACCEPTED", "message": "Order accepted successfully" }
```
</details>

<details>
<summary><b>🧯 Troubleshooting</b></summary>

| Symptom | Likely cause | Fix |
|---|---|---|
| `400 Bad Request` | `productId` or `quantity` missing or not a number | Send both, as numbers |
| Always `false` for a product | Product ID isn't in the stock table, or stock is 0 | Check [Stock data](#-stock-data) |
| order-service returns `500` | inventory-service is down or not on `8082` | Start it, or fix `inventory.service.base-url` in order-service |
| `Port 8082 already in use` | Another app is using the port | Stop it, or set `server.port` |
</details>

---

## 🔧 Configuration

Set in [`src/main/resources/application.properties`](src/main/resources/application.properties):

| Property | Default | What it does |
|---|---|---|
| `spring.application.name` | `inventory-service` | Service name in logs |
| `server.port` | `8082` | Port inventory-service listens on |

> [!WARNING]
> order-service expects inventory-service at `http://localhost:8082`. If you change the port here, change `inventory.service.base-url` in order-service too.

<details>
<summary><b>Override without editing files</b></summary>

Spring Boot reads environment variables and command-line arguments:

```bash
# environment variable
SERVER_PORT=9092 ./mvnw spring-boot:run

# command-line argument
./mvnw spring-boot:run -Dspring-boot.run.arguments="--server.port=9092"
```
</details>

---

## 🗂 Project layout

```text
src/main/java/com/example/inventory_service/
├── InventoryServiceApplication.java   # Spring Boot entry point
├── controller/
│   └── InventoryController.java       # REST endpoint: GET /api/inventory/check
└── service/
    └── InventoryService.java          # Stock data + in-stock rule

src/main/resources/
└── application.properties             # Name and port (8082)

src/test/java/com/example/inventory_service/
└── InventoryServiceApplicationTests.java  # Checks the Spring context starts
```

Layers depend in one direction only: **controller → service → stock data**.

---

## 🛠 Tech stack

| | |
|---|---|
| **Language** | Java 21 |
| **Framework** | Spring Boot 4.2 (Spring MVC) |
| **Data store** | In-memory `HashMap` (demo data) |
| **Dev tooling** | Spring Boot DevTools (auto restart) |
| **Build** | Maven, through the wrapper |
| **CI** | GitHub Actions: [PR source check](.github/workflows/pr-source-check.yml) |

---

## 🤝 Contributing

1. Create a branch from `main` (for example `dev` or a ticket name). **Don't open a PR from `main` itself.**
2. Push the branch to this repo. PRs from forks are rejected.
3. Open a pull request into `main`.
4. The **PR source check** workflow validates where the PR comes from, and [CODEOWNERS](.github/CODEOWNERS) requests the review.

```mermaid
gitGraph
    commit id: "main"
    branch dev
    checkout dev
    commit id: "your change"
    commit id: "more work"
    checkout main
    merge dev id: "PR merged ✅"
```

---

## 🗺 Roadmap ideas

- [ ] Persist stock in a database owned by this service
- [ ] Endpoints to add, update and list stock
- [ ] Reserve or deduct stock when an order is accepted
- [ ] Return available units as JSON (e.g. `{ "productId": 101, "available": 10 }`), not a bare boolean
- [ ] Validate input (`quantity > 0`) with Bean Validation and clear error messages
- [ ] Unit tests for `InventoryService` and controller tests
- [ ] Health checks through Spring Boot Actuator
- [ ] Service discovery + API gateway
- [ ] Docker Compose to start all services with one command
- [ ] OpenAPI / Swagger UI for the API
