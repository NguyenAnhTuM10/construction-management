# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Build & Run Commands

```bash
# Run the application
./mvnw spring-boot:run

# Build (skip tests)
./mvnw clean package -DskipTests

# Run all tests
./mvnw test

# Run a single test class
./mvnw test -Dtest=ConstructionManagementApplicationTests

# Compile only (useful to catch annotation processor errors)
./mvnw compile
```

**Prerequisites:** MySQL running on `localhost:3306`, database `construction_db`, user `root` / password `1234`.

`spring-boot:run` turns on the `dev` profile; nothing else does (set `SPRING_PROFILES_ACTIVE=dev`). Outside `dev` the application needs `JWT_SECRET`; see "Environment Variables" and "Create the first ADMIN" in `../README.md`.

The app starts on `http://localhost:8080/construction`. Swagger UI (on in `dev`): `http://localhost:8080/construction/swagger-ui.html`.

## Database

Flyway owns the schema; Hibernate runs with `ddl-auto: validate`. To change the schema, add `src/main/resources/db/migration/V<n>__name.sql` and update the entity to match. Never edit a migration that has already run.

Before upgrading an existing database, back it up with `mysqldump`: MySQL cannot roll back table changes if a migration fails halfway. Backup and restore commands, and the fix for V2 stopping on duplicate `roles` names, are in the "Database" section of `../README.md`.

`./mvnw verify` needs Docker (tests start their own MySQL); no local MySQL is needed.

## Architecture Overview

Pure REST API backend (no frontend in this repo). All responses use a shared `ApiResponse<T>` wrapper.

### Layer flow
```
Controller → Service → Repository (Spring Data JPA) → MySQL
                  ↕
              Mapper (MapStruct: Entity ↔ DTO)
```

### Security model
Stateless JWT auth. `identity/infrastructure/JwtAuthenticationFilter` reads the access token and reloads the account on every request. `SecurityConfig` only decides signed in or not (public: login, refresh, logout). Roles are checked only in `shared/web/EndpointAccessInterceptor`; there is no `@PreAuthorize`.

Five roles: `ADMIN`, `SALE`, `ACCOUNTANT`, `WAREHOUSE`, `USER`. Flyway creates them.

**Every new API must declare who may call it** with `@AllowedRoles`, `@AnyAuthenticated` or `@PublicEndpoint` (class level, or method level for exceptions), **and add its line to `src/test/resources/permissions.csv`**. An API with no declaration is refused, even for ADMIN.

Services ask `CurrentUser` (or `identity/application/CurrentAccountService` for the account), never `SecurityContextHolder`. Responses that differ by role default to the reduced DTO (`EmployeeBasicResponse`, `OrderBasicResponse`).

Refresh tokens are stored as SHA-256 hashes, one row per user.

Accounts live in `identity` (`api` → `application` → `domain`; `infrastructure` → `application`, `domain`). `shared` imports no business package.

Dev-only accounts (never created outside `dev`): `admin1`/`admin123`, `sale1`/`sale123`, `accountant1`/`accountant123`, `warehouse1`/`warehouse123`.

### Core domain modules

**Inventory** — Central to the system. `InventoryTransaction` (IN/OUT, with `TransactionReason`: PURCHASE/SALE/RETURN/ADJUST) drives stock changes. `InventoryBalance` is the running balance per product per warehouse. `InventoryAuditLog` records every mutation. When completing a transaction, `InventoryTransactionService` calls `InventoryBalanceService` to update balances atomically.

**Orders** — `Order` → `OrderItem` (line items) → `Payment`. Status lifecycle: `PENDING → CONFIRMED → SHIPPED → DELIVERED` or `CANCELLED`. Orders link to `Customer` and optionally to a `User` (salesperson).

**HR/Payroll** — `Employee` belongs to a `Department`. `Salary` is a monthly record linked to `SalaryConfig` (base pay rules). `Task` has `TaskPriority` enum and status tracking assigned to employees.

**Auth** — `User` holds one `Role`. `RefreshToken` is persisted in DB; logout invalidates it. Token lifetimes live in `application.yaml` (`app.jwt`).

### Annotation processor ordering (important)
`pom.xml` configures annotation processor order deliberately: **Lombok must come before MapStruct**. Do not reorder these in `<annotationProcessorPaths>`. The build uses `--enable-preview` for Java 21 preview features.

### Error handling
All business errors throw `BusinessException(ErrorCode)`. `ErrorCode` enum maps each error to an HTTP status and a numeric code. The global exception handler (`handler/`) converts these to `ApiResponse` error responses. Note: some `ErrorCode` entries share the same numeric code (known technical debt, do not add more duplicates).

### Key conventions
- DTOs are split into `dto/request/` and `dto/response/` packages.
- MapStruct mappers use `@Mapper(componentModel = "spring")` and are injected as Spring beans.
- `@Transactional` is applied at the service method level, not the class level.
- Vietnamese is used in user-facing error messages and some comments; this is intentional.