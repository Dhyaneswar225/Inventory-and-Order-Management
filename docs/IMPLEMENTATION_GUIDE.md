# Implementation Guide

This guide identifies the candidate implementation surface and the expected behaviour of each method. Supporting DTOs, entities, exceptions, configuration, and test classes are predefined and read-only.

## 1. Architecture

- **Controllers:** bind HTTP inputs, invoke one service method, and map results to response DTOs.
- **Services:** implement validation, transactions, inventory/order workflows, stock locking, audit writes, and resource checks.
- **Repositories:** implement the required JPQL queries, entity relationship fetch joins, pessimistic locks, pagination, and deterministic ordering.
- **GlobalExceptionHandler:** map domain and request exceptions to the common `ApiError` structure.
- **DTOs/entities:** predefined contracts; candidates do not modify them.

## 2. Controller methods

- `ProductController.create`: delegate to `ProductService.create`; return HTTP 201 with `ProductResponse`.
- `ProductController.get`: delegate by product ID; return HTTP 200 with `ProductResponse`.
- `ProductController.list`: pass page/size to service and return `PageResponse<ProductResponse>`.
- `OrderController.place`: delegate the validated request; return HTTP 201 with `OrderResponse`.
- `OrderController.get`: delegate by order ID and return `OrderResponse`.
- `OrderController.cancel`: delegate by order ID and return the updated cancelled `OrderResponse`.
- `InventoryAdjustmentController.adjust`: delegate SKU and validated body; return HTTP 201 with `InventoryAdjustmentResponse`.
- `InventoryAdjustmentController.history`: delegate SKU/page/size and return `PageResponse<InventoryAdjustmentResponse>`.

Controller tests cover delegation, parameter values, response construction, and HTTP status only. Business rules and exception mappings are tested separately.

## 3. Service methods

### ProductService
- `create`: trim and uppercase SKU using `Locale.ROOT`, reject duplicates, trim name, persist, and return the product.
- `get`: retrieve by ID or throw `ResourceNotFoundException`.
- `list`: reject page < 0 or size outside 1–100; return records sorted by ID ascending.

### OrderService
- `place`: normalize and aggregate duplicate SKU lines; detect integer overflow; reject more than 20 distinct normalised SKUs; lock products in deterministic SKU order; reject missing products/insufficient stock; calculate totals from price × aggregated quantity; deduct stock; persist one order and its items; write `ORDER_PLACED` audit rows linked to the saved order ID.
- `get`: retrieve order with items or throw `ResourceNotFoundException`.
- `cancel`: lock order; prevent repeat cancellation; restore stock while protecting against integer overflow; mark cancelled; write `ORDER_CANCELLED` audit rows with the original order ID.

Write operations must be transactional. Any failure must roll back order, stock, and audit changes.

### InventoryAdjustmentService
- `adjust`: normalize SKU; reject null/zero delta; reject absolute delta > 10,000 using `Math.abs((long) delta)`; lock product; use `Math.addExact`; reject negative resulting stock/overflow; require a nonblank reason; update stock and write an audit row with `orderId = null`.
- `historyBySku`: validate page >= 0 and size 1–100; normalize SKU; return 404 if product does not exist; return a page ordered newest-first for an existing SKU.

An existing SKU with no history returns HTTP 200 and an empty page. An unknown SKU returns HTTP 404.


## 4. Repository query requirements

Candidates implement three custom JPQL workflows. Each query condition must support a documented endpoint requirement; artificial filters and unrelated data-integrity conditions are not required.

### ProductRepository.findBySkuForUpdate

- Match the supplied SKU case-insensitively using `UPPER`.
- Apply `@Lock(LockModeType.PESSIMISTIC_WRITE)` because order placement and manual inventory adjustments update the selected product's stock.
- Return `Optional.empty()` when the SKU does not exist.
- Do not add a minimum-ID subquery or stock-eligibility predicate. SKU uniqueness and non-negative stock are enforced elsewhere in the application.

### CustomerOrderRepository.findWithItemsById

- Retrieve an order by ID.
- Use `LEFT JOIN FETCH` for the order's items and associated products.
- Use `DISTINCT` to avoid duplicate root orders when multiple items are fetched.
- Preserve orders with empty item collections so the repository reflects the requested ID lookup rather than imposing an unrelated item-count restriction.

### CustomerOrderRepository.findByIdForUpdate

- Retrieve an order by ID and apply `@Lock(LockModeType.PESSIMISTIC_WRITE)`.
- The lock protects the cancellation workflow, which changes order status and restores product stock.
- Do not require an `EXISTS` condition or exclude orders based on item count. Cancellation eligibility is enforced by `OrderService`.

### InventoryAdjustmentRepository.findHistoryForSku

- Join `InventoryAdjustment` to its associated `Product`.
- Filter using a case-insensitive comparison against the associated product SKU.
- Order by `createdAt DESC` and then `id DESC` for deterministic newest-first pagination.
- Accept `Pageable` and return `Page<InventoryAdjustment>`.

### Repository test expectations

Tests must execute repository methods and assert actual results, not inspect JPQL aliases, keywords, or query-string fragments. Cover:

- Case-insensitive product lookup, missing SKU, and pessimistic-lock annotation.
- Order retrieval with multiple items and products, empty item collections, missing IDs, and locked retrieval independent of item count.
- Inventory history SKU isolation, case-insensitive matching, deterministic ordering, pagination, and empty results.
- Pessimistic write-lock annotations where explicitly required.

Different valid JPQL implementations must pass when they produce the required behavior. H2 tests validate query execution and mapping; they do not prove PostgreSQL concurrency guarantees, so the required lock annotations must remain.

## 5. GlobalExceptionHandler

Return `ApiError(timestamp, status, error, messages)` consistently.

- `ResourceNotFoundException` → 404.
- `OrderConflictException` and `InsufficientStockException` → 409.
- `InvalidInventoryAdjustmentException` (including service policy violations) → 400.
- Bean validation, malformed JSON, invalid path/query types, missing parameters, constraint violations, illegal arguments, and invalid pagination → 400.
- `DataIntegrityViolationException` → 409.
- Unexpected exceptions → 500 with no SQL, credentials, stack traces, or internal details exposed.

## 6. Candidate scope

The editable files are the three controllers, three services, three repositories, and `GlobalExceptionHandler`. The DTOs, entities, exception classes, application configuration, build files, and test classes are predefined and read-only. There is no AOP component in the final assessment.

## 7. Hard-level business rules

- An order can contain at most **20 distinct normalised SKUs**. Duplicate lines differing only by case or surrounding whitespace count as one SKU and are aggregated before stock checks.
- A single inventory adjustment can change stock by at most **10,000 units** in either direction. The magnitude calculation must safely handle `Integer.MIN_VALUE`.
- These rules must be implemented directly in `OrderService.place()` and `InventoryAdjustmentService.adjust()`.

## 8. Test expectations

- Product service: creation, normalisation, duplicates, retrieval, and pagination.
- Order service: multi-product placement, duplicate aggregation, totals, stock deduction, missing products, insufficient stock, overflow, 20/21 distinct-SKU boundary, cancellation, stock restoration, repeated cancellation, and audit linkage.
- Inventory service: positive/negative/zero deltas, missing SKU, insufficient stock, arithmetic overflow, reason validation, 10,000/10,001 boundaries, history pagination, ordering, and unknown SKU.
- Controllers: one independent test per operation for delegation, status, and response body.
- Repositories: the JPQL semantics and relationship fetches described above.
- Exception handler: independent 400, 404, 409, and 500 cases with exact envelope assertions.

Run `./gradlew clean test`. Only the ten candidate-scope test classes contribute to assessment scoring.
