# Construction Management System

A full-stack business management platform for construction material companies, covering order processing, inventory control, HR & payroll, task tracking, and financial reporting.

**Live API:** https://construction-management-production-2769.up.railway.app/construction/swagger-ui.html

---

## Tech Stack

**Backend**
- Java 21 · Spring Boot 3.5 · Spring Security 6 (stateless JWT)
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
| **Authentication** | JWT access + refresh token, role-based access (ADMIN / SALE / ACCOUNTANT / USER), BCrypt passwords |
| **Orders** | Full order lifecycle (PENDING → CONFIRMED → PROCESSING → SHIPPING → COMPLETED / CANCELLED), stock auto-deduction on create, stock restore on cancel |
| **Payments** | Partial & full payment tracking, real-time debt calculation per customer, support for CASH / BANK\_TRANSFER / CHEQUE |
| **Inventory** | Multi-warehouse stock management, IN/OUT transactions with weighted-average cost (WAC), audit log on every mutation |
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
**Security:** Every request passes through `JwtAuthenticationFilter` before reaching business logic. Role enforcement is applied both at route level (`SecurityConfig`) and method level (`@PreAuthorize`).

**Domain rules worth noting:**
- `Product.stock` is a cache — source of truth is `InventoryBalance` per (warehouse, product).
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

# 2. Start backend
cd backend
./mvnw spring-boot:run

# 3. Start frontend (separate terminal)
cd frontend
npm install
npm run dev
```

Default credentials seeded on first startup:

| Username | Password | Role |
|---|---|---|
| `admin1` | `admin123` | ADMIN |
| `sale1` | `sale123` | SALE |
| `accountant1` | `accountant123` | ACCOUNTANT |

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
│           ├── config/        # Security, OpenAPI, JWT config
│           ├── controller/    # REST controllers
│           ├── service/       # Business logic
│           ├── repository/    # Spring Data JPA
│           ├── entity/        # JPA entities
│           ├── dto/           # Request / Response DTOs
│           ├── mapper/        # MapStruct mappers
│           ├── enums/         # Domain enums
│           ├── exception/     # BusinessException + ErrorCode
│           └── security/      # JWT filter, UserDetailsService
├── frontend/                  # React + Vite application
│   └── src/
├── docker-compose.yaml
└── README.md
```

---

## Environment Variables (Production)

| Variable | Description |
|---|---|
| `SPRING_DATASOURCE_URL` | JDBC URL for MySQL |
| `SPRING_DATASOURCE_USERNAME` | DB username |
| `SPRING_DATASOURCE_PASSWORD` | DB password |
| `JWT_SECRET` | Secret key for signing JWTs |
