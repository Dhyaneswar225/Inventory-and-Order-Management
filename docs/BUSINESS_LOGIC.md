# Business Logic and Invariants

This document describes the observable business rules implemented by the Inventory and Order Management API. It is intended to be read alongside [API Documentation](API.md) and [Implementation Guide](IMPLEMENTATION_GUIDE.md).

## 1. SKU normalization

- SKU values are trimmed and converted to uppercase using `Locale.ROOT`.
- Order lines that normalize to the same SKU are treated as the same product.
- Product creation checks uniqueness using the normalized SKU.
- Inventory adjustment and history operations look up the normalized SKU.
- The normalized SKU is used for repository lookups and stored product/audit data.

## 2. Product creation

1. Validate SKU, name, and price.
2. Normalize SKU.
3. Reject an already existing SKU.
4. Trim the product name.
5. Create the product with the supplied initial stock.
6. If `stock` is omitted, Java's primitive `int` default is `0`.
7. Negative stock is invalid.

Database constraints also enforce SKU uniqueness, positive price, and nonnegative stock.

## 3. Order placement

### Request aggregation

- An order must contain at least one line.
- Each line must have a nonblank SKU and quantity >= 1.
- Normalize each SKU.
- Aggregate quantities for duplicate normalized SKUs.
- Use overflow-safe addition (`Math.addExact`); reject a combined quantity that exceeds the integer range.

### Hard-level order complexity policy

- Default maximum: **20 distinct normalized SKUs per order**.
- Duplicate lines for one normalized SKU count as one distinct SKU.
- The check is performed directly inside `OrderService.place()` before products are locked or stock is changed.
- A request over the limit is a business-rule violation and maps to HTTP 400.

### Locking and stock validation

- The aggregated SKU map is ordered deterministically.
- Products are loaded using `findBySkuForUpdate`, which applies a pessimistic write lock.
- Missing SKU results in 404.
- If available stock is lower than the aggregated requested quantity, placement fails with `InsufficientStockException` (409).
- Stock is not deducted until all requested products have been loaded and validated.

### Order total and persistence

- One `OrderItem` is created per distinct normalized SKU.
- `OrderItem` snapshots SKU, product name, quantity, unit price, and line total.
- `lineTotal = unitPrice × quantity`.
- `order.total = sum(lineTotal)`.
- Stock is deducted by the aggregated quantity.
- The order is persisted, then each inventory audit row is associated with the generated order ID.
- Placement audit reason: `ORDER_PLACED`.
- Placement audit delta is negative; `quantityBefore` and `quantityAfter` record stock immediately before and after deduction.

### Transaction invariant

Order placement is transactional. Order persistence, stock changes, and audit inserts must commit together. If an operation fails, the transaction must roll back rather than leave stock deducted without an order or audit history.

## 4. Order retrieval

- The order is retrieved with its items and associated products using the repository JPQL query with `LEFT JOIN FETCH`.
- `DISTINCT` prevents duplicate root orders when multiple order items are fetched.
- Missing order ID results in 404.
- Response item fields come from the persisted `OrderItem` snapshot, not a recalculation from the current product price.

## 5. Order cancellation

1. Retrieve the order with a pessimistic write lock.
2. If the order is already `CANCELLED`, reject with 409.
3. Sort order items by SKU before acquiring product locks.
4. Lock each product using `findBySkuForUpdate`.
5. Restore each item's quantity to stock.
6. Use `Math.addExact` to detect integer overflow.
7. If restoration would overflow, reject with `OrderConflictException` (409).
8. Mark the order `CANCELLED`.
9. Create one audit record per item.

Cancellation audit fields:
- `quantityDelta`: positive restored quantity.
- `quantityBefore`: stock before restoration.
- `quantityAfter`: stock after restoration.
- `reason`: `ORDER_CANCELLED`.
- `orderId`: original order ID.

The operation is transactional so status, stock restoration, and audit writes remain consistent. The current model has two statuses: `PLACED` and `CANCELLED`.

## 6. Manual inventory adjustments

- `quantityDelta` is required and cannot be zero.
- Positive delta increases stock; negative delta decreases stock.
- A nonblank reason is required.
- The SKU is normalized and the product is locked for update.
- Calculate `after = before + quantityDelta` using `Math.addExact`.
- Integer overflow is rejected.
- Resulting stock cannot be negative.
- On success, update product stock and insert one audit record.
- Manual adjustment records have `orderId = null`.

### Hard-level adjustment magnitude policy

- Default maximum absolute delta: **10,000 units per request**.
- Both positive and negative changes are subject to the same magnitude limit.
- Magnitude is computed as `Math.abs((long) quantityDelta)` so `Integer.MIN_VALUE` cannot overflow the absolute-value check.
- The policy is checked directly inside InventoryAdjustmentService.adjust() before the product is updated.
- A request over the limit is a business-rule violation and maps to HTTP 400.

## 7. Inventory adjustment history

- The SKU must identify an existing product; otherwise return 404.
- Validate `page >= 0` and `1 <= size <= 100`.
- Return records newest first using `createdAt DESC`.
- Existing SKU with no history returns 200 and an empty page.
- The history response includes delta, before/after quantities, reason, optional order ID, and timestamp.

## 8. Error and consistency matrix

| Condition | Result |
|---|---|
| Invalid DTO / malformed JSON / invalid pagination | 400 |
| More than max distinct SKUs | 400 |
| Adjustment magnitude above configured limit | 400 |
| Product/order/SKU not found | 404 |
| Insufficient stock for order | 409 |
| Repeated order cancellation | 409 |
| Cancellation stock overflow | 409 |
| Duplicate SKU / database integrity conflict | 409 |
| Unexpected server failure | 500 with generic message |

## 9. Audit invariants

For each inventory movement:
- `quantityAfter = quantityBefore + quantityDelta`.
- `quantityBefore` and `quantityAfter` must be nonnegative.
- Order placement produces negative deltas.
- Order cancellation produces positive deltas.
- Manual adjustments use a null `orderId`.
- Placement and cancellation audits reference the associated order ID.
- Audit insertion and stock mutation share the same transaction as the triggering operation.


## Service-level assessment limits

- An order may contain at most 20 distinct normalised SKUs. Repeated lines for the same SKU are aggregated before the distinct-SKU count.
- A single manual inventory adjustment may change stock by at most 10,000 units in either direction. The magnitude check must be overflow-safe.
- Both limits are validated directly by their service methods and return HTTP 400 when violated.
