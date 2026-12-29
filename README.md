# Product Management & Order Processing System

A Spring Boot REST API implementing a **Product Management & Order Processing System** with **role-based access control (`USER`, `ADMIN`, `SUPER_ADMIN`)**, **mandatory cart validation before payment**, **transactional inventory deduction**, **DTOs**, **custom exceptions**, **global exception handling**, and **Jakarta Bean Validation**.

Built for college submission using clean layered architecture (`controller` -> `service` -> `repository` -> `entity`) with MySQL 8 and Spring Data JPA / Hibernate.

---

## Tech Stack

| Layer | Technology |
| --- | --- |
| Language | Java 17 |
| Framework | Spring Boot 3.2.5 |
| Persistence | Spring Data JPA, Hibernate |
| Database | MySQL 8.0 |
| Validation | Jakarta Bean Validation (`spring-boot-starter-validation`) |
| Auth & RBAC | Salted `PBKDF2WithHmacSHA256` password hashing + HMAC-SHA256 signed Bearer tokens + `@RequireRole` `HandlerInterceptor` |
| Build Tool | Maven |
| Testing | JUnit 5, Mockito, Spring MockMvc |

> **Design Note:** To keep the project self-contained and easy to run and explain without heavy external dependencies, authentication and RBAC use a lightweight stateless HMAC-SHA256 token service with salted PBKDF2 password hashing and a Spring MVC `HandlerInterceptor` (`@RequireRole`) that reloads the user's current role and enabled status from the database on every protected request.

---

## Architecture

```mermaid
flowchart LR
    Client["Client (Postman / curl / HTTP Client)"]
    Interceptor["AuthInterceptor (@RequireRole)"]
    Controller["Controllers (@Valid DTOs)"]
    Service["Services (@Transactional Business Logic)"]
    Repo["Spring Data JPA Repositories"]
    DB[("MySQL 8.0 (10 Tables)")]
    Advice["GlobalExceptionHandler (@RestControllerAdvice)"]

    Client --> Interceptor
    Interceptor --> Controller
    Controller --> Service
    Service --> Repo
    Repo --> DB
    Interceptor -.->|"401 / 403"| Advice
    Controller -.->|"400 / 404 / 409"| Advice
    Service -.->|"Custom Exceptions"| Advice
```

### Package Structure

```text
src/main/java/com/college/productmanagement/
├── config/          # AuthInterceptor, @RequireRole, CurrentUser, WebMvcConfig, DataSeeder
├── controller/      # REST controllers (Auth, Category, Product, Cart, Address, Order, User)
├── dto/             # Immutable Java record DTOs with validation annotations
│   ├── address/
│   ├── auth/
│   ├── cart/
│   ├── category/
│   ├── common/
│   ├── order/
│   ├── product/
│   └── user/
├── entity/          # Exact 10 JPA entities + enums (RoleName, OrderStatus, PaymentStatus)
├── exception/       # Custom exceptions + GlobalExceptionHandler (@RestControllerAdvice)
├── repository/      # Spring Data JPA repositories (pessimistic write lock on Inventory)
├── security/        # PasswordService (PBKDF2) & TokenService (HMAC-SHA256)
└── service/         # Business logic & transactional checkout flow
```

---

## Role-Based Access Control (RBAC)

| Capability | Public | `USER` | `ADMIN` | `SUPER_ADMIN` |
| --- | :---: | :---: | :---: | :---: |
| Register / Login | Yes | Yes | Yes | Yes |
| View active categories & enabled products (by category / search) | Yes | Yes | Yes | Yes |
| View own profile, manage own addresses | - | Yes | Yes | Yes |
| Manage cart & validate cart before payment | - | Yes | Yes | Yes |
| Checkout & view own orders | - | Yes | Yes | Yes |
| Add / update products | - | - | Yes | Yes |
| Manage product price & inventory | - | - | Yes | Yes |
| Enable / disable products & assign categories | - | - | Yes | Yes |
| Manage users, roles & account status | - | - | - | Yes |
| Manage categories (create / update / activate / deactivate) | - | - | - | Yes |
| View all orders & update order status | - | - | - | Yes |

---

## Database Schema (Exact 10 Required Tables)

Standalone DDL is available at [database/schema.sql](database/schema.sql).

```mermaid
erDiagram
    roles ||--o{ users : "assigns"
    users ||--o{ addresses : "owns"
    users ||--|| cart : "has"
    users ||--o{ orders : "places"
    categories ||--o{ products : "groups"
    products ||--|| inventory : "tracks"
    cart ||--o{ cart_items : "contains"
    products ||--o{ cart_items : "added_to"
    addresses ||--o{ orders : "ships_to"
    orders ||--o{ order_items : "includes"
    products ||--o{ order_items : "ordered_as"

    roles {
        bigint id PK
        varchar name UK
        varchar description
    }
    users {
        bigint id PK
        varchar full_name
        varchar email UK
        varchar password_hash
        varchar phone
        bigint role_id FK
        boolean enabled
    }
    categories {
        bigint id PK
        varchar name UK
        varchar description
        boolean active
    }
    products {
        bigint id PK
        varchar name
        varchar sku UK
        varchar description
        decimal price
        boolean enabled
        bigint category_id FK
    }
    inventory {
        bigint id PK
        bigint product_id FK, UK
        int available_quantity
        bigint version
    }
    addresses {
        bigint id PK
        bigint user_id FK
        varchar recipient_name
        varchar phone
        varchar street_line1
        varchar city
        varchar state
        varchar postal_code
        varchar country
        boolean is_default
    }
    cart {
        bigint id PK
        bigint user_id FK, UK
    }
    cart_items {
        bigint id PK
        bigint cart_id FK
        bigint product_id FK
        int quantity
    }
    orders {
        bigint id PK
        varchar order_number UK
        bigint user_id FK
        bigint address_id FK
        varchar shipping_address_snapshot
        varchar status
        varchar payment_status
        varchar payment_method
        varchar payment_reference
        decimal total_amount
    }
    order_items {
        bigint id PK
        bigint order_id FK
        bigint product_id FK
        varchar product_name
        decimal unit_price
        int quantity
        decimal line_total
    }
```

### Inventory & Checkout Rules Enforced

1. **Mandatory Cart Validation Before Payment:** `POST /api/orders/checkout` calls `CartService.validateCartItemsOrThrow(cart)` before payment. If any product is disabled, has an invalid price, or lacks sufficient stock, `CartValidationException` (`400 Bad Request`) is thrown with itemized `details`.
2. **Checkout Fails on Insufficient Inventory:** Inventory rows are locked deterministically (sorted by `product_id`) using `SELECT ... FOR UPDATE` (`@Lock(LockModeType.PESSIMISTIC_WRITE)`) plus `@Version` optimistic locking. If stock is insufficient, `InsufficientInventoryException` (`409 Conflict`) is thrown and no order is placed.
3. **Inventory Reduces Only After Successful Order:** If payment fails (testable with `"simulatePaymentFailure": true`), the `@Transactional` checkout rolls back so inventory remains untouched. On success, stock is deducted atomically, order items snapshot the product name and unit price, and the cart is cleared.
4. **Cancellation Restores Stock:** When `SUPER_ADMIN` changes a non-delivered order's status to `CANCELLED`, deducted stock is automatically returned to `inventory` and `paymentStatus` becomes `REFUNDED`.

---

## Setup & Running Locally

### Prerequisites
- Java 17+
- Maven 3.8+
- MySQL 8.0+

### 1. Configure Database (Optional)
Hibernate creates/updates the schema automatically on startup (`createDatabaseIfNotExist=true`, `ddl-auto: update`).  
If you prefer creating the tables manually in MySQL Workbench, run [database/schema.sql](database/schema.sql).

Default environment variables in `src/main/resources/application.yml`:

| Variable | Default |
| --- | --- |
| `DB_URL` | `jdbc:mysql://localhost:3306/product_management_db?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC` |
| `DB_USERNAME` | `root` |
| `DB_PASSWORD` | `root` |
| `SERVER_PORT` | `8080` |
| `TOKEN_SECRET` | demo secret key (override in production) |
| `SEED_ENABLED` | `true` |

### 2. Run the Application

PowerShell (Windows):
```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-17"
$env:DB_PASSWORD = "your_mysql_password"
mvn spring-boot:run
```

Bash (Linux / macOS):
```bash
DB_PASSWORD=your_mysql_password mvn spring-boot:run
```

### 3. Seeded Demo Accounts (Created Automatically by `DataSeeder`)

| Role | Email | Password |
| --- | --- | --- |
| `SUPER_ADMIN` | `superadmin@college.edu` | `SuperAdmin@123` |
| `ADMIN` | `admin@college.edu` | `Admin@123` |
| `USER` | `user@college.edu` | `User@123` |

Seeded sample products include `Wireless Headphones` (stock `25`), `Mechanical Keyboard` (stock `15`), `USB-C Hub 7-in-1` (stock `4` — handy for testing insufficient inventory!), `Spring Boot in Action` (stock `40`), `Database Systems Concepts` (stock `20`), and `Spiral Notebook Pack (5)` (stock `60`).

---

## API Endpoints Reference

### Auth & Profile
| Method | Endpoint | Access | Description |
| --- | --- | --- | --- |
| `POST` | `/api/auth/register` | Public | Register a new `USER` account and initialize cart |
| `POST` | `/api/auth/login` | Public | Login and receive Bearer token |
| `GET` | `/api/users/me` | Authenticated | View current user profile |

### Categories
| Method | Endpoint | Access | Description |
| --- | --- | --- | --- |
| `GET` | `/api/categories` | Public | List active categories |
| `GET` | `/api/categories/{id}` | Public | Get category by ID |
| `GET` | `/api/super-admin/categories` | `SUPER_ADMIN` | List all categories (including inactive) |
| `POST` | `/api/super-admin/categories` | `SUPER_ADMIN` | Create category |
| `PUT` | `/api/super-admin/categories/{id}` | `SUPER_ADMIN` | Update category |
| `PATCH` | `/api/super-admin/categories/{id}/status?active=false` | `SUPER_ADMIN` | Activate / deactivate category |
| `DELETE` | `/api/super-admin/categories/{id}` | `SUPER_ADMIN` | Deactivate category |

### Products & Inventory
| Method | Endpoint | Access | Description |
| --- | --- | --- | --- |
| `GET` | `/api/products?categoryId=&search=` | Public | List enabled products (filter by category or search) |
| `GET` | `/api/products/category/{categoryId}` | Public | View enabled products by category |
| `GET` | `/api/products/{id}` | Public | Get enabled product details with stock |
| `GET` | `/api/admin/products?categoryId=` | `ADMIN`, `SUPER_ADMIN` | List all products (including disabled) |
| `GET` | `/api/admin/products/{id}` | `ADMIN`, `SUPER_ADMIN` | Get any product details |
| `POST` | `/api/admin/products` | `ADMIN`, `SUPER_ADMIN` | Create product + initial inventory |
| `PUT` | `/api/admin/products/{id}` | `ADMIN`, `SUPER_ADMIN` | Update product details |
| `PATCH` | `/api/admin/products/{id}/price` | `ADMIN`, `SUPER_ADMIN` | Update product price |
| `PATCH` | `/api/admin/products/{id}/inventory` | `ADMIN`, `SUPER_ADMIN` | Set product available stock |
| `PATCH` | `/api/admin/products/{id}/status` | `ADMIN`, `SUPER_ADMIN` | Enable / disable product |
| `PATCH` | `/api/admin/products/{id}/category` | `ADMIN`, `SUPER_ADMIN` | Assign category to product |

### Cart & Addresses
| Method | Endpoint | Access | Description |
| --- | --- | --- | --- |
| `GET` | `/api/cart` | Authenticated | View cart with live stock and totals |
| `POST` | `/api/cart/items` | Authenticated | Add item to cart (checks enabled & stock) |
| `PUT` | `/api/cart/items/{itemId}` | Authenticated | Update cart item quantity |
| `DELETE` | `/api/cart/items/{itemId}` | Authenticated | Remove item from cart |
| `DELETE` | `/api/cart` | Authenticated | Clear entire cart |
| `POST` | `/api/cart/validate` | Authenticated | Pre-checkout cart validation |
| `GET` | `/api/addresses` | Authenticated | List own addresses |
| `POST` | `/api/addresses` | Authenticated | Add shipping address |
| `PUT` | `/api/addresses/{id}` | Authenticated | Update own shipping address |
| `DELETE` | `/api/addresses/{id}` | Authenticated | Delete own shipping address |

### Orders & Super Admin User Management
| Method | Endpoint | Access | Description |
| --- | --- | --- | --- |
| `POST` | `/api/orders/checkout` | Authenticated | Validate cart -> lock stock -> pay -> place order -> deduct inventory |
| `GET` | `/api/orders` | Authenticated | List own orders |
| `GET` | `/api/orders/{id}` | Authenticated | Get own order details |
| `GET` | `/api/super-admin/orders` | `SUPER_ADMIN` | View all orders across all users |
| `GET` | `/api/super-admin/orders/{id}` | `SUPER_ADMIN` | View any order by ID |
| `PATCH` | `/api/super-admin/orders/{id}/status` | `SUPER_ADMIN` | Update order status (`CANCELLED` restores stock) |
| `GET` | `/api/super-admin/users` | `SUPER_ADMIN` | List all users |
| `GET` | `/api/super-admin/users/{id}` | `SUPER_ADMIN` | Get user by ID |
| `PATCH` | `/api/super-admin/users/{id}/role` | `SUPER_ADMIN` | Change user role (`USER`/`ADMIN`/`SUPER_ADMIN`) |
| `PATCH` | `/api/super-admin/users/{id}/status` | `SUPER_ADMIN` | Enable / disable user account |

---

## Sample API Requests (`curl`)

Ready-to-run collections are also included:
- Postman collection: [postman/Product-Management-Order-Processing.postman_collection.json](postman/Product-Management-Order-Processing.postman_collection.json)
- HTTP Client file (VS Code / IntelliJ): [api-requests.http](api-requests.http)

### 1. Login as USER
```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"user@college.edu","password":"User@123"}'
```

### 2. Browse Products by Category
```bash
curl http://localhost:8080/api/products/category/1
```

### 3. Add Item to Cart
```bash
curl -X POST http://localhost:8080/api/cart/items \
  -H "Authorization: Bearer <USER_TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"productId":1,"quantity":2}'
```

### 4. Add Shipping Address
```bash
curl -X POST http://localhost:8080/api/addresses \
  -H "Authorization: Bearer <USER_TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{
    "recipientName": "Demo Student",
    "phone": "9876543210",
    "streetLine1": "Hostel Block A, Room 204",
    "city": "Bengaluru",
    "state": "Karnataka",
    "postalCode": "560001",
    "country": "India",
    "defaultAddress": true
  }'
```

### 5. Validate Cart Before Payment
```bash
curl -X POST http://localhost:8080/api/cart/validate \
  -H "Authorization: Bearer <USER_TOKEN>"
```

### 6. Checkout & Place Order (Inventory Reduces Atomically)
```bash
curl -X POST http://localhost:8080/api/orders/checkout \
  -H "Authorization: Bearer <USER_TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"addressId":1,"paymentMethod":"UPI","simulatePaymentFailure":false}'
```

### 7. Test Payment Failure Rollback (Inventory Remains Unchanged)
```bash
curl -X POST http://localhost:8080/api/orders/checkout \
  -H "Authorization: Bearer <USER_TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"addressId":1,"paymentMethod":"CARD","simulatePaymentFailure":true}'
```

### 8. Admin: Add Product & Update Inventory
```bash
curl -X POST http://localhost:8080/api/admin/products \
  -H "Authorization: Bearer <ADMIN_TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Gaming Mouse",
    "sku": "ELEC-MS-004",
    "description": "Ergonomic wireless gaming mouse",
    "price": 1599.00,
    "initialStock": 12,
    "categoryId": 1,
    "enabled": true
  }'

curl -X PATCH http://localhost:8080/api/admin/products/1/inventory \
  -H "Authorization: Bearer <ADMIN_TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"availableQuantity":30}'
```

### 9. Super Admin: View All Orders & Manage User Role
```bash
curl http://localhost:8080/api/super-admin/orders \
  -H "Authorization: Bearer <SUPER_ADMIN_TOKEN>"

curl -X PATCH http://localhost:8080/api/super-admin/users/3/role \
  -H "Authorization: Bearer <SUPER_ADMIN_TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"role":"ADMIN"}'
```

---

## Error Response Format

All errors return a consistent JSON body via `GlobalExceptionHandler`:

```json
{
  "timestamp": "2026-12-29T16:10:00.123",
  "status": 400,
  "error": "Bad Request",
  "message": "Request validation failed",
  "path": "/api/auth/register",
  "fieldErrors": {
    "email": "Email must be valid",
    "password": "Password must be between 6 and 100 characters"
  }
}
```

---

## Running Tests

```bash
mvn test
```

Tests verify:
- Password hashing (`PBKDF2WithHmacSHA256`) & token signing / tamper / expiry checks
- `@RequireRole` RBAC interceptor (`401` missing token, `403` wrong role / disabled user, `SUPER_ADMIN` inherits `ADMIN`)
- Auth registration (default `USER` role + empty cart creation), duplicate email rejection, bad password login
- Cart validation (disabled product, insufficient stock, itemized validation issues)
- Checkout flow (inventory deduction, cart clearing, pre-payment validation failure, locked insufficient inventory rejection, payment failure rollback, cancellation stock restoration)
- Bean validation (`@Valid`) and `GlobalExceptionHandler` JSON responses via MockMvc

---

## Submitting to GitHub

```bash
git remote add origin https://github.com/<your-username>/<repo-name>.git
git branch -M main
git push -u origin main
```
