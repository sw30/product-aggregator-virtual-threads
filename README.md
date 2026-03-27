# Product Information Aggregator

A backend service that aggregates product information from multiple upstream services into a
single, market-aware response. Built with **Java 21**, **Spring MVC**, and **Virtual Threads**.

---

## What is this?

The **Product Aggregator** is a backend service designed to collect product data from multiple distributed systems (microservices) and merge them into a single, cohesive response for the client.

The application simulates fetching information from:
1.  **Catalog Service**: Core product data (name, description, brand).
2.  **Pricing Service**: Real-time pricing based on market and customer profile.
3.  **Availability Service**: Inventory levels and warehouse locations.
4.  **Customer Service**: Customer segment and eligibility for discounts.

## Key Technical Features

1.  **Virtual Threads (Project Loom):** High scalability and simple blocking programming model. I thought about using reactive streams during implementation, but I wanted to use a newer approach. Threads "park" during I/O, freeing resources for other tasks.
2.  **Parallel Execution:** Uses `Executors.newVirtualThreadPerTaskExecutor()` to fetch data from all upstream services concurrently.
3.  **Resilience & Graceful Degradation:** 
    - **Timeouts:** Every upstream call has a strict timeout.
    - **Optional Data:** If a non-critical service (like Availability or Customer) fails, the system returns a partial response instead of failing the whole request.
    - **Circuit Breaker & Retries:** Powered by **Resilience4j** to handle transient failures.

---

## How to Run

### Prerequisites
- Java 21+
- Maven 3.8+ (or use `./mvnw` wrapper)

### Run with Docker

#### Using Docker Compose (Recommended)
The simplest way to run the entire stack:
```bash
docker-compose up --build
```
The service will be available at **http://localhost:8080**.

#### Using Docker directly
1. Build the image:
```bash
docker build -t product-aggregator .
```
2. Run the container:
```bash
docker run -p 8080:8080 product-aggregator
```

### Start the service (Local Maven)
```bash
./mvnw spring-boot:run
```

The service starts on **http://localhost:8080**.

### Run the tests
```bash
./mvnw test
```

### Try it out

**Anonymous request (no customer context):**
```bash
curl "http://localhost:8080/api/v1/products/P001?market=nl-NL" | jq
```

**With customer context:**
```bash
curl "http://localhost:8080/api/v1/products/P001?market=nl-NL&customerId=CUST001" | jq
```

**Premium customer (gets 10% discount):**
```bash
curl "http://localhost:8080/api/v1/products/P001?market=pl-PL&customerId=PREM001" | jq
```

**Product not found (IDs starting with X don't exist):**
```bash
curl "http://localhost:8080/api/v1/products/X999?market=de-DE" | jq
```

**Supported markets:** `nl-NL`, `de-DE`, `pl-PL`, `fr-FR`, `en-GB`

**Product IDs:** `P001`, `P002`, `P003`

**Known customer IDs:** 
- `CUST001`: Regular Dealer
- `PREM001`: Premium Dealer (10% base discount)
- `WORK001`: Workshop

---

## API Reference

### `GET /api/v1/products/{productId}`

| Parameter    | Required | Default | Description                          |
|--------------|----------|---------|--------------------------------------|
| `productId`  | Yes      | —       | Product identifier (path param)      |
| `market`     | No       | `en-GB` | Market/locale code, e.g. `nl-NL`    |
| `customerId` | No       | —       | Customer ID for personalised pricing |

**Response: 200 OK**
```json
{
  "productId": "P001",
  "name": "Hydraulische Pompassemblage",
  "description": "High-quality OEM replacement part...",
  "category": "Hydraulics & Drivetrain",
  "brand": "AgroTech",
  "partNumber": "AT-P001-EU",
  "imageUrls": ["https://cdn.example.com/parts/P001/main.jpg"],
  "specifications": { "weight_kg": "4.2", "certification": "CE" },
  "marketCode": "nl-NL",
  "language": "NL",
  "pricingStatus": "OK",
  "pricing": {
    "basePrice": "€ 149,99",
    "finalPrice": "€ 127,49",
    "discountPercent": "15%",
    "currency": "EUR",
    "flashSaleActive": true,
    "flashSaleLabel": "Flash Sale – 15% off!"
  },
  "availabilityStatus": "OK",
  "availability": {
    "stockLevel": 45,
    "warehouseLocation": "Rotterdam, NL",
    "expectedDelivery": "1–2 business days",
    "stockStatus": "IN_STOCK"
  },
  "customerStatus": "OK",
  "customer": {
    "customerId": "CUST001",
    "segment": "DEALER",
    "isPremium": false
  }
}
```

When an optional service is unavailable its block is omitted and the status field explains why:
```json
{
  "pricingStatus": "UNAVAILABLE",
  "availabilityStatus": "OK",
  "customerStatus": "ANONYMOUS"
}
```

**Status codes:**

| Code | Meaning                                           |
|------|---------------------------------------------------|
| 200  | Success (may contain partial data)                |
| 404  | Product not found in catalog                      |
| 503  | Catalog service unavailable or timed out          |

---

## Key Design Decisions

### 1. Records instead of Lombok `@Value @Builder` classes

The original version used Lombok's `@Value` (immutable class) and `@Builder` on all model
types. Every field was private and final, accessed via generated getters like `getProductId()`.

This version replaces all model classes with **Java records** (JEP 395, GA in Java 16):

```java
// Before (Lombok)
@Value @Builder
public class CatalogData {
    String productId;
    String name;
    // ... 6 more fields, Lombok generates equals/hashCode/toString/getters/builder
}

// After (record)
public record CatalogData(
        String productId,
        String name,
        // ... 6 more fields — compiler generates everything
) {}
```

#### What records give you

A record is a transparent, immutable data carrier. The compiler generates the canonical
constructor, accessor methods (no `get` prefix — `productId()` not `getProductId()`),
`equals`, `hashCode`, and `toString` from the component list. You get all of what Lombok
provided, with zero annotation processing, zero dependency on an annotation processor,
and zero risk of Lombok version conflicts with the Java compiler.

Records also communicate intent clearly. A class can be `@Value` but still be mutated via
reflection, or have business logic buried in it. A record signals to every reader: "this is
data, nothing more."

#### Where records cannot be used directly

Records are final and cannot be subclassed. Their fields are fixed by the component list —
you cannot add a field without adding it to the canonical constructor. This creates one
challenge: `AggregatedProductResponse` has 16 fields. Constructing it with a canonical
constructor call at the aggregation site would be unreadable:

```java
// This is not maintainable
return new AggregatedProductResponse(productId, name, description, category,
        imageUrls, specifications, brand, partNumber, marketCode, language,
        pricing, pricingStatus, availability, availabilityStatus, customer, customerStatus);
```

The solution is a hand-written static `Builder` nested inside the record. The record's
canonical constructor is still the source of truth; the builder just provides a named,
incremental way to assemble the arguments. This is 30 lines of explicit, readable code
with no annotation magic, and it makes the `buildResponse` method in the aggregator
straightforward to read and extend.

The nested `PricingInfo`, `AvailabilityInfo`, and `CustomerInfo` types are also records,
constructed directly since they have 5–6 fields — small enough that positional construction
is clear.

#### Lombok removal

With records covering all model types, Lombok serves no remaining purpose in this codebase.
`@Slf4j` is replaced by the standard `LoggerFactory.getLogger()` one-liner.
`@RequiredArgsConstructor` is replaced by an explicit constructor (which is what the compiler
generates anyway — making it explicit is arguably clearer in a service class).

Removing Lombok also removes the annotation processor from the build, which means:
faster compilation, no Lombok/compiler version compatibility matrix to manage, and no IDE
plugin requirement for contributors.

---

### 3. `ServiceResult<T>` — sealed interface with record variants

This type was present in both versions and is worth highlighting. It is a **discriminated
union** — a type that can be exactly one of three states:

```java
public sealed interface ServiceResult<T>
        permits ServiceResult.Ok, ServiceResult.Failed, ServiceResult.Absent {
    record Ok<T>(T data)  implements ServiceResult<T> {}
    record Failed<T>()    implements ServiceResult<T> {}
    record Absent<T>()    implements ServiceResult<T> {}
}
```

`Absent` is the state that would be lost if `Optional<T>` were used instead — it represents
"we intentionally did not call this service" (because no `customerId` was provided), as
distinct from "we called the service and it failed." Without this distinction, both cases
would produce `customerStatus=UNAVAILABLE`, which would be wrong: a user with no customer
ID should see `ANONYMOUS`, not a scary error status.

Sealed interfaces allow the compiler to enforce exhaustiveness when pattern-matched. If a
fourth variant were added (e.g. `Stale<T>` for cached data), every switch expression over
`ServiceResult<T>` would fail to compile until the new case was handled — a compile-time
safety net rather than a runtime oversight.

---

### 4. Per-service timeouts

Each upstream call has its own independent deadline:

| Service      | SLA   | Timeout |
|--------------|-------|---------|
| Catalog      | 50ms  | 500ms   |
| Pricing      | 80ms  | 500ms   |
| Availability | 100ms | 600ms   |
| Customer     | 60ms  | 400ms   |

The implementation uses `Future.get(timeout, TimeUnit.MILLISECONDS)` inside `resolveOptional`,
which runs each optional call in its own short-lived virtual thread executor. This gives each
service an independent deadline — Availability timing out at 600ms does not affect the Pricing
deadline of 500ms.

In production these values would be externalised as `@ConfigurationProperties` and tuned per
environment using observed p99 latencies from distributed tracing.

---

## Design Question: Option B — Flash Sales

> "The Pricing team needs to support 'flash sales' where prices change every few minutes.
> How would this affect your design?"

### The core problem

Flash sales create a **consistency problem** that doesn't exist with regular pricing:

- Regular price: stable for days or weeks — cached aggressively, easy.
- Flash price: changes every few minutes — stale cache means wrong price shown. A customer
  sees `€ 127,49`, adds to cart, gets charged `€ 149,99`. That's a trust issue.

The existing `MockPricingClient` already demonstrates the simplest version: a
**time-bucketed hash** that gives each 3-minute window a deterministic active/inactive state
per product+market. This is cheap and stateless — every instance computes the same answer —
but it has a critical flaw: **the aggregator is computing flash sale state itself**. In a real
system, the Pricing Service owns that state, not the aggregator.

### What would actually need to change

**1. Cache invalidation, not just shorter TTL**

The naive response to "prices change every few minutes" is "cache for 2 minutes instead of 2
hours." That still means a user could see a stale price for nearly the full window. The correct
approach is **event-driven invalidation**:

- Pricing Service publishes a `price.changed` event (Kafka, SNS, etc.) when a flash sale starts
  or ends
- The aggregator subscribes and evicts only the affected product+market cache keys
- Non-flash product entries remain warm for their normal TTL

This gives fast reads (cache hit) and correct prices (invalidated on change) without polling.

**2. A `priceValidUntil` field in the response**

The aggregator should include a timestamp indicating when the current price expires. The
frontend can use this to show a countdown and trigger a re-fetch before the user reaches
checkout — reducing the chance of a price mismatch at order time.

**3. The "add to cart" race condition is not the aggregator's problem**

Even with a perfect cache, there is a race: user sees flash price at T=0, sale ends at T=1,
user adds to cart at T=2. The aggregator cannot solve this — it's a **checkout service
concern**. The checkout service must re-validate price at time of order. The aggregator's job
is to show the current price; correctness at transaction time is enforced downstream.

**4. What changes in the current design**

| Component                  | Change needed                                              |
|----------------------------|------------------------------------------------------------|
| `MockPricingClient`        | Already simulates time-bucketed flash sales                |
| `ProductAggregatorService` | Add cache layer with event-driven invalidation             |
| `AggregatedProductResponse`| Add `priceValidUntil` field                                |
| New component              | Cache invalidation consumer (Kafka listener or webhook)    |
| Config                     | Short fallback TTL (e.g. 30s) if event bus is unavailable  |

The overall aggregation architecture — virtual thread fan-out, `ServiceResult<T>`, required vs
optional distinction — survives unchanged. Flash sales are an operational concern layered on
top, not a reason to restructure.

---

## What I Would Do Differently with More Time

### Production hardening

**Circuit breakers.** Currently, if Pricing starts timing out at p99, every request still
waits the full 500ms before the timeout fires. With Resilience4j, after a configurable failure
threshold the circuit opens and we immediately return `pricingStatus=UNAVAILABLE` without
waiting. This protects throughput and gives the downstream service time to recover.

**Retry with backoff.** A single transient failure should trigger a bounded retry before
degrading. `Future`-based retry is straightforward with a small helper; it must be bounded to
not exceed the per-service timeout.

**Structured concurrency (JEP 453, preview in Java 21).** The `StructuredTaskScope` API offers
a more expressive model for the fan-out pattern used here. `ShutdownOnFailure` scope would
cancel all outstanding tasks the moment Catalog fails — rather than waiting for optional tasks
to complete before the required task's exception is re-thrown. This is the idiomatic Java 21+
way to express what the current `ExecutorService` code does, once the API exits preview.

**Caching.** Catalog data changes infrequently and is expensive to fetch. A Caffeine
`AsyncLoadingCache` (works well with virtual threads) in front of the catalog client would
sharply reduce upstream load for popular products.

### Observability

**Distributed tracing.** Each request should carry a `correlationId` (from the
`X-Correlation-ID` request header, or generated if absent) logged by every component and
passed to upstream calls. With more time: Micrometer Tracing with OTLP export.

**Per-service latency metrics.** A `Timer` metric per upstream (`catalog.latency`,
`pricing.latency`, etc.) gives p50/p95/p99 breakdowns. Combined with a failure counter by
service name, the ops team can see exactly which upstream is degrading.

**Structured logging.** Every log line should be JSON with consistent fields (`productId`,
`marketCode`, `customerId`, `correlationId`, `durationMs`) so alerting queries are reliable.

### API improvements

**Bulk endpoint.** Product listing pages need dozens of products. A `POST /api/v1/products/batch`
accepting a list of product IDs would allow one request instead of N, with the aggregator
fanning out to upstreams in bulk where the upstream APIs support it.

**Conditional responses.** `ETag` / `If-None-Match` on catalog data lets the frontend skip
re-downloading unchanged data on every page refresh.

### Testing

**Contract tests.** With Pact or Spring Cloud Contract, mock behaviour would be derived from
provider contracts rather than hand-coded. A schema change in the Pricing Service fails the
aggregator's build before deployment, not after.

**Load test.** A Gatling or k6 scenario under realistic concurrency would validate that virtual
thread fan-out actually delivers expected latency characteristics and surface any accidental
carrier thread pinning (e.g. from `synchronized` blocks inside the mocks).
