# Inventory and Order Management API

A Java-based Inventory and Order Management REST API for product catalog management, customer order placement and cancellation, stock adjustments, and inventory audit history. It includes transactional workflows, pessimistic locking, validation, repository queries, and audit consistency.

## Documentation

- [API Documentation](docs/API.md) — contracts for all eight endpoints, DTOs, examples, status codes, pagination, and errors.
- [Implementation Guide](docs/IMPLEMENTATION_GUIDE.md) — candidate implementation scope, method responsibilities, and predefined versus candidate-owned code.
- [Business Logic](docs/BUSINESS_LOGIC.md) — order, inventory, audit, locking, and hard-level policy rules.

## Technology stack
- Java 11
- Spring Boot 2.6.3
- Spring Framework 5.3.14
- Spring Data JPA and Hibernate
- PostgreSQL
- Gradle 7.x
- JUnit 5 and Mockito
- REST APIs and JSON
- Spring service-layer business validation and transactional workflows

## Architecture

```text
HTTP request
    |
    v
Controller + Bean Validation
    |
    v
Service (@Transactional)
    |
    +--> Business validation
    |       - Order SKU limit
    |       - Inventory adjustment limit
    |       - Stock and order validation
    |
    v
Spring Data JPA repository
    |
    v
PostgreSQL
```

Controllers handle HTTP requests, validate request inputs, and delegate operations to the appropriate services. Services own business validation, transaction boundaries, and order and inventory workflows, including the maximum distinct-SKU and inventory-adjustment policies. Repository methods use custom JPQL queries, entity relationship fetch joins, pessimistic write locks, and deterministic pagination to support the existing business workflows. Inventory movements are recorded in `InventoryAdjustment`. `GlobalExceptionHandler` returns a consistent `ApiError` response.

## Repository Query Requirements — Hard Difficulty

The repository layer evaluates practical Spring Data JPA skills through three custom JPQL workflows and pessimistic locking. Query complexity must come from the API's actual requirements rather than artificial filters or data conditions.

### 1. ProductRepository.findBySkuForUpdate()

- Match the product SKU case-insensitively using `UPPER`.
- Apply `@Lock(LockModeType.PESSIMISTIC_WRITE)` because order placement and manual adjustments modify stock after retrieving the product.
- Return an empty `Optional` when no matching SKU exists.
- SKU uniqueness is enforced by the product creation workflow and database constraint; do not add minimum-ID selection or stock-eligibility filters.

### 2. CustomerOrderRepository.findWithItemsById()

- Retrieve the order by ID.
- Use `LEFT JOIN FETCH` for the order's items and their associated products.
- Use `DISTINCT` to avoid duplicate root orders when multiple items are fetched.
- Preserve an existing order even when its item collection is empty.

This supports the GET order endpoint by loading the order response's required relationships in the repository query.

### 3. CustomerOrderRepository.findByIdForUpdate()

- Retrieve the order by its ID.
- Apply `@Lock(LockModeType.PESSIMISTIC_WRITE)` because cancellation changes order status and restores product stock.
- Do not filter by item count. The service layer owns cancellation eligibility and repeat-cancellation rules.

### 4. InventoryAdjustmentRepository.findHistoryForSku()

- Join `InventoryAdjustment` to its associated `Product`.
- Filter by the associated product SKU using a case-insensitive comparison.
- Order by `createdAt DESC`, followed by `id DESC` as a deterministic tie-breaker.
- Support Spring Data `Pageable` and return total-result metadata.

The query supports the inventory-history endpoint and ensures stable newest-first pagination.

### Repository Test Expectations

Repository tests execute the methods against persisted test data and assert returned results. They cover:

- Case-insensitive product SKU lookup, missing SKUs, and pessimistic-lock metadata.
- Fetching multiple order items and associated products, preserving empty item collections, and returning no result for an unknown order.
- Finding existing orders for cancellation regardless of item count, missing order IDs, and pessimistic-lock metadata.
- Inventory history isolation by product SKU, case-insensitive matching, deterministic ordering, pagination, and empty results for unknown SKUs.

Tests must not require a particular JPQL alias, keyword arrangement, or query-string fragment. Multiple valid JPQL implementations should pass when they satisfy the documented behavior. Lock annotation checks remain because pessimistic write locking is an explicit requirement.

## Eight REST APIs

| # | Method | Endpoint | Responsibility | Success |
|---:|---|---|---|---:|
| 1 | POST | `/api/products` | Create a product | 201 |
| 2 | GET | `/api/products/{id}` | Retrieve a product | 200 |
| 3 | GET | `/api/products?page=0&size=20` | List products | 200 |
| 4 | POST | `/api/orders` | Place an order | 201 |
| 5 | GET | `/api/orders/{id}` | Retrieve an order and its items | 200 |
| 6 | POST | `/api/orders/{id}/cancel` | Cancel an order and restore stock | 200 |
| 7 | POST | `/api/inventory/{sku}/adjustments` | Adjust product stock | 201 |
| 8 | GET | `/api/inventory/{sku}/adjustments?page=0&size=20` | Retrieve inventory audit history | 200 |

See [API Documentation](docs/API.md) for complete contracts and JSON examples.

## Requirements
Ensure the following are installed or available in the execution environment:

- Java JDK 11
- Gradle 7.x or the included Gradle Wrapper
- PostgreSQL
- A PostgreSQL database named `storedb`

The application uses port `8080` by default.

## Database setup

The supplied `init.sql` creates `storedb` when necessary, connects to it, creates the tables and indexes, and inserts no sample products by default.

### Database configuration
The application connects to PostgreSQL using the following default local configuration:

```properties
spring.datasource.url=${DATABASE_URL:jdbc:postgresql://localhost:5432/storedb}
spring.datasource.username=${DB_USERNAME:coder}
spring.datasource.password=${DB_PASSWORD:coder}
spring.datasource.driver-class-name=org.postgresql.Driver
```

## Build and Run

### Linux / Unix

Build the project without running tests:

```bash
chmod +x ./gradlew
./gradlew clean build -x test
./gradlew build -x test
```

Run unit tests:

```bash
./gradlew test
```

Start the application:

```bash
./gradlew bootRun
```

If the Gradle Wrapper is unavailable, use the platform-installed Gradle command:

```bash
gradle build -x test
gradle test
gradle bootRun
```

### Windows

Build the project:

```powershell
.\gradlew.bat build -x test
```

Run tests:

```powershell
.\gradlew.bat test
```

Start the application:

```powershell
.\gradlew.bat bootRun
```

## Shared API conventions

- SKUs are trimmed and normalized to uppercase using `Locale.ROOT` in product creation, order placement, and inventory operations.
- Product stock is an integer. Omitted stock defaults to `0`; negative values are rejected.
- Pagination defaults to `page=0` and `size=20`; page must be at least `0`, and size must be from `1` through `100`.
- Product pages are sorted by product `id` ascending.
- Inventory history is sorted by `createdAt DESC`, followed by `id DESC` as a deterministic tie-breaker when multiple records have the same timestamp.
- Paginated responses use `items`, `page`, `size`, `totalElements`, and `totalPages`.
- Unknown product IDs, order IDs, or inventory SKUs return 404 where the corresponding lookup is performed.
- A known SKU with no inventory history returns 200 with an empty `items` array.
- Errors use `timestamp`, `status`, `error`, and `messages`.

## Additional assessment policies

The service layer enforces two hard-level business rules directly:

- An order may contain at most 20 distinct normalised SKUs. Duplicate lines differing only by case or surrounding whitespace count once and are aggregated.
- A single inventory adjustment may change stock by at most 10,000 units in either direction. Magnitude is calculated using `long` arithmetic to handle `Integer.MIN_VALUE` safely.

`OrderService.place()` and `InventoryAdjustmentService.adjust()` perform these checks as part of their normal service logic. Violations map to HTTP 400 through `InvalidInventoryAdjustmentException`.

## Test suite

Tests are organized by package under `src/test/java/com/example/store`:

- `controller` — controller delegation, response construction, and HTTP status tests
- `service` — product, order, and inventory business logic
- `repository` — JPQL queries, entity relationship fetching, locking, SKU filtering, ordering, and pagination
- `exception` — GlobalExceptionHandler HTTP mapping and error response tests

The assessment scoring configuration references only the ten test classes
that evaluate the ten candidate-editable implementation files.

Additional supporting tests may execute during the full Gradle test suite,
but they do not contribute to the configured assessment scoring.

## Assessment Guidelines

- Implement only the designated candidate TODO sections.
- Preserve existing public method signatures and API contracts.
- Do not modify protected files or disable automated tests.
- Keep entities, DTOs, database configuration, supporting utilities, and tests read-only where specified.
- Ensure the project builds successfully and the required tests pass.
