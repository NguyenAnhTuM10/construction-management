# Construction Management System

A full-stack business management platform for construction material companies, covering order processing, inventory control, HR & payroll, task tracking, and financial reporting.

**Live API:** https://construction-management-production-2769.up.railway.app/construction/swagger-ui.html

---

## Tech Stack

**Backend**
- Java 21 · Spring Boot 4.2 · Spring Security 7 (stateless JWT)
- Spring Data JPA · MySQL 8 · MapStruct · Springdoc OpenAPI

**Frontend**
- React 18 · Vite · Ant Design 5 · Recharts · React Router 6 · Axios

**Infrastructure**
- Docker / Docker Compose
- Railway (backend + DB) · Nginx (frontend serving)

---

## Features

| Module | Highlights |
|---|---|
| **Authentication** | JWT access + refresh token, role-based access (ADMIN / SALE / ACCOUNTANT / WAREHOUSE / USER), BCrypt passwords |
| **Orders** | Full order lifecycle (PENDING → CONFIRMED → PROCESSING → SHIPPING → COMPLETED / CANCELLED), stock reserved on create and released on cancel, shipping only after the warehouse has issued everything |
| **Payments** | Partial & full payment tracking, real-time debt calculation per customer, support for CASH / BANK\_TRANSFER / CHEQUE |
| **Inventory** | Multi-warehouse stock management, stock reserved per order, IN/OUT vouchers with weighted-average cost (WAC), append-only movement log |
| **HR & Payroll** | Employee & department management, monthly salary with overtime calculation (1.5× rate), pay status workflow |
| **Task Management** | Task assignment per employee, priority levels (LOW → URGENT), status machine with auto-complete timestamp |
| **Dashboard** | Aggregated KPIs: revenue, customer debt, low-stock alerts, overdue tasks, unpaid salaries |
| **Products & Categories** | Product catalog with unique codes, buy/sell price, stock protected from direct edits |
| **Customers & Suppliers** | Customer debt lifecycle tied to orders & payments; supplier lookup for inbound transactions |

---

## Architecture

```
React (Ant Design) ──[Axios / REST]──► Spring Boot ──► MySQL
                                           │
                                    Spring Security
                                    (JWT filter, RBAC)
                                           │
                            ┌──────────────┼──────────────┐
                         Service      MapStruct         JPA
                         layer         mappers        repositories
```

**Request flow:** `Controller → Service → Repository → MySQL`  
**Security:** `JwtAuthenticationFilter` authenticates every request and reloads the account from the database, so a role change, lock or deletion applies at once. Roles are checked in one place, `EndpointAccessInterceptor`, from the annotation on each API. An API without one is refused.

**Domain rules worth noting:**
- One source of stock per product: `product_stock` holds `on_hand` and `reserved`; what can be sold is the difference. Only `StockLedger` writes it, reserving with a conditional `UPDATE` so two orders cannot take the same goods.
- `Order.paidAmount` / `remainingDebt` are derived from the `Payment` list, not stored independently.
- `Customer.debt` updates automatically on every payment create/delete.

---

## Domain Model

```
User ──── Employee ──── Department
 │             │
 └── Role      ├── Salary ── SalaryConfig
               └── Task

Order ──── OrderItem ──── Product ──── Category
  │                           │
  ├── Payment                 └── InventoryBalance ── Warehouse
  └── Customer

InventoryTransaction ── InventoryTransactionItem ── Product
        └── Supplier
```

---

## Running Locally

### With Docker Compose (recommended)

```bash
docker compose up --build
```

Docker Compose runs the backend with the `dev` profile. Use it on a development machine only.

| Service | URL |
|---|---|
| Frontend | http://localhost:3000 |
| Backend API | http://localhost:8080/construction |
| Swagger UI | http://localhost:8080/construction/swagger-ui.html |

### Manual setup

**Prerequisites:** Java 21, Maven, MySQL 8 running on `localhost:3306`

```bash
# 1. Create the database
mysql -u root -p -e "CREATE DATABASE construction_db;"

# 2. Start backend (spring-boot:run turns on the dev profile)
cd backend
./mvnw spring-boot:run

# 3. Start frontend (separate terminal)
cd frontend
npm install
npm run dev
```

A packaged jar does not turn on `dev` by itself: `SPRING_PROFILES_ACTIVE=dev java -jar target/*.jar`.

Accounts created on startup in `dev` only (a changed password is never reset):

| Username | Password | Role |
|---|---|---|
| `admin1` | `admin123` | ADMIN |
| `sale1` | `sale123` | SALE |
| `accountant1` | `accountant123` | ACCOUNTANT |
| `warehouse1` | `warehouse123` | WAREHOUSE |

## Roles

| Role | Can do |
|---|---|
| `ADMIN` | Everything |
| `SALE` | Orders and customers (view, create, edit, cancel), view products, stock and payments by order or customer, staff names only |
| `ACCOUNTANT` | Payments (view, record), salaries, reports, view orders, customers, products, stock and staff |
| `WAREHOUSE` | Warehouses, stock vouchers, suppliers, inventory reports and forecasts, view orders (without payment data) and products |
| `USER` | Own profile and own tasks only |

Every signed-in role can also see and work on the tasks assigned to them.

---

## Database

Flyway owns the schema. It runs on startup; Hibernate only checks that the entities match the tables (`ddl-auto: validate`).

To change the schema, add a new file `backend/src/main/resources/db/migration/V<n>__name.sql`. Never edit a file that has already run.

### Back up before upgrading an existing database

MySQL cannot roll back table changes. If a migration fails halfway, a backup is the way back. Stop the backend, then back up.

MySQL in Docker (`mysql_container` is the name used by `docker-compose.yaml`):

```bash
docker exec mysql_container sh -c 'mysqldump -uroot -p"$MYSQL_ROOT_PASSWORD" --single-transaction --add-drop-database --databases construction_db --result-file=/tmp/backup.sql'
docker cp mysql_container:/tmp/backup.sql backup.sql
```

MySQL installed on the machine:

```bash
mysqldump -u root -p --single-transaction --add-drop-database --databases construction_db --result-file=backup.sql
```

Keep `backup.sql` out of git: it holds real data.

### Restore

Restoring **drops `construction_db`** and rebuilds it from the backup. Stop the backend first. Run the old version of the application afterwards, or fix the problem before upgrading again.

Docker:

```bash
docker cp backup.sql mysql_container:/tmp/backup.sql
docker exec mysql_container sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" < /tmp/backup.sql'
```

Installed MySQL:

```bash
mysql -u root -p -e "source backup.sql"
```

### Startup stops with `Duplicate entry ... for key 'roles.uk_roles_name'`

Migration V2 makes role names unique. It stops if the `roles` table has the same name twice, and changes no data. Open a MySQL shell on the database (`docker exec -it mysql_container mysql -uroot -p construction_db`), then:

```sql
-- 1. Find the duplicated names and their ids
SELECT name, COUNT(*) AS total, GROUP_CONCAT(id ORDER BY id) AS ids FROM roles GROUP BY name HAVING COUNT(*) > 1;

-- 2. Pick one id to keep. Replace 2 (kept) and 50 (extra) with your ids.
UPDATE users SET role_id = 2 WHERE role_id = 50;
DELETE FROM roles WHERE id = 50;

-- 3. Remove the failed run from the Flyway history
DELETE FROM flyway_schema_history WHERE success = 0;
```

Start the backend again. V2 runs once more.

### Startup stops with `Không nâng cấp được: có ... dòng tồn kho đang âm`

Migration V4 runs before the stock tables change. It stops if a warehouse holds a negative quantity, lists the first 20 rows (warehouse code, product code, quantity) with the total count, and changes no data. Open a MySQL shell on the database (`docker exec -it mysql_container mysql -uroot -p construction_db`), then:

```sql
-- 1. Find every negative row
SELECT w.code AS warehouse, p.code AS product, b.quantity
FROM inventory_balances b
         JOIN warehouses w ON w.id = b.warehouse_id
         JOIN products p ON p.id = b.product_id
WHERE b.quantity < 0;

-- 2. Set each one to the quantity you counted in the warehouse (0 or more).
--    Replace 12, 'KHO001' and 'XM001' with your values.
UPDATE inventory_balances b
         JOIN warehouses w ON w.id = b.warehouse_id
         JOIN products p ON p.id = b.product_id
SET b.quantity = 12
WHERE w.code = 'KHO001' AND p.code = 'XM001';

-- 3. Remove the failed run from the Flyway history
DELETE FROM flyway_schema_history WHERE success = 0;
```

Start the backend again. V4 runs once more.

### Stock data of an upgraded database

The stock in the warehouses (`inventory_balances`) is kept as it is. The old `products.stock` column is renamed to `legacy_stock` and no longer used. Open orders reserve stock, oldest first; an order that cannot be fully reserved gets `stockStatus = REJECTED`. Delivered orders without enough completed stock-out vouchers are listed by `GET /inventory/reconciliation`. The old user interface never saved which order a sale voucher was for, so those vouchers are listed there too: link each one to its order, otherwise the goods would leave the stock twice. `GET /inventory/sync/check` returns an empty list when the stock tables agree.

### Sample data

Start the backend first so that Flyway creates the schema, then load the scripts in `scripts/`. `seed_data.sql` **deletes the current data**.

| Order | Script | What it adds |
|---|---|---|
| 1 | `seed_data.sql` | Catalog, staff, orders, payments, stock vouchers and stock |
| 2 (optional) | `seed_supplement.sql` | Low stock scenarios for the forecast warnings. Run once, right after step 1. |
| 3 (optional) | `python seed_historical_data.py` | Sales history for forecasting. History only: it does not change stock. |
| 4 (optional) | `python seed_forecast_history.py` | Past forecast runs for the products that already have a forecast |

With Docker Compose (the Python scripts default to port 3307; install them with `pip install -r requirements-scripts.txt`):

```bash
docker exec -i mysql_container sh -c 'mysql --default-character-set=utf8mb4 -uroot -p"$MYSQL_ROOT_PASSWORD" construction_db' < scripts/seed_data.sql
```

### Tests

`./mvnw verify` (in `backend/`) needs Docker running. Tests start their own MySQL container, so MySQL does not have to be installed.

---

## API Documentation

Interactive docs (JWT auth supported) available via Swagger UI at `/construction/swagger-ui.html`.

Key endpoint groups:

| Prefix | Description |
|---|---|
| `POST /construction/auth/**` | Login, register, refresh token, logout |
| `/construction/orders/**` | Order CRUD & status transitions |
| `/construction/inventory/**` | Warehouse transactions & balance queries |
| `/construction/employees/**` | HR management |
| `/construction/salaries/**` | Payroll (ADMIN / ACCOUNTANT) |
| `/construction/dashboard/**` | Aggregated KPIs |

All responses follow a unified envelope:
```json
{
  "code": 200,
  "message": "Success",
  "result": { ... }
}
```

---

## Project Structure

```
construction-management/
├── backend/                   # Spring Boot application
│   └── src/main/java/
│       └── .../
│           ├── identity/      # Accounts and login: api, application, domain, infrastructure
│           ├── shared/        # Role annotations and the access check
│           ├── config/        # OpenAPI, scheduling, HTTP client
│           ├── controller/    # REST controllers
│           ├── service/       # Business logic
│           ├── repository/    # Spring Data JPA
│           ├── entity/        # JPA entities
│           ├── dto/           # Request / Response DTOs
│           ├── mapper/        # MapStruct mappers
│           ├── enums/         # Domain enums
│           └── exception/     # BusinessException + ErrorCode
├── frontend/                  # React + Vite application
│   └── src/
├── docker-compose.yaml
└── README.md
```

---

## Environment Variables

| Variable | Description |
|---|---|
| `SPRING_PROFILES_ACTIVE` | Only `dev` turns on development mode. Unset means production rules. |
| `SPRING_DATASOURCE_URL` | JDBC URL for MySQL |
| `SPRING_DATASOURCE_USERNAME` | DB username |
| `SPRING_DATASOURCE_PASSWORD` | DB password |
| `JWT_SECRET` | Key for signing JWTs. Required outside `dev`, at least 32 bytes. The application does not start with a missing, short or publicly known key. |
| `CORS_ALLOWED_ORIGINS` | Comma separated origins allowed to call the API from a browser, matched exactly. Empty: none. `*` stops the startup. `dev` defaults to `http://localhost:5173,http://localhost:3000`. |
| `BOOTSTRAP_ADMIN_USERNAME`, `BOOTSTRAP_ADMIN_PASSWORD`, `BOOTSTRAP_ADMIN_EMAIL` | Create the first ADMIN. See below. |
| `SWAGGER_ENABLED` | `true` to serve Swagger UI. Off by default, on in `dev`. |

### Create the first ADMIN

Outside `dev` no account is created by default. While the database has no ADMIN, set `BOOTSTRAP_ADMIN_USERNAME` and `BOOTSTRAP_ADMIN_PASSWORD` (at least 8 characters; `BOOTSTRAP_ADMIN_EMAIL` is optional and defaults to `<username>@localhost`) and start the application. Once an ADMIN exists these variables are ignored, so remove them. Only an ADMIN can create other accounts (`POST /auth/register`).

An upgraded database may still hold `admin1`, `sale1`, `accountant1` or `warehouse1` with the default password. The log warns about each; change the password or lock the account.

Before this version anyone could register as `ADMIN`. After upgrading, review the accounts that hold the role and demote the ones you do not know:

```sql
SELECT u.id, u.username, u.email FROM users u JOIN roles r ON r.id = u.role_id WHERE r.name = 'ADMIN';
```
