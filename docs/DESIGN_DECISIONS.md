# Design Decisions

This document exists for one purpose: so that every non-obvious choice in
this codebase has a written justification you can defend in an interview
without having to reconstruct your reasoning on the spot. Each section
states the decision, the alternatives considered, and why the alternatives
lost.

---

## 1. Async metric capture: bounded queue + single consumer thread

**Decision:** `MetricCollector` (in `api-monitor-core`) uses a
`LinkedBlockingQueue<RequestMetric>` with a fixed capacity, drained by one
dedicated background thread that batches and flushes either on a size
trigger or a time trigger, whichever comes first.

**Alternatives considered:**

| Approach | Why rejected |
|---|---|
| Synchronous write inside the interceptor | Every monitored request now pays a DB/network round trip before returning. A monitoring tool that measurably slows down what it monitors is hard to defend in review. |
| Full message broker (Kafka, RabbitMQ) | Correct at real production scale, but pulls in infrastructure that would bury the part of this project that's actually mine to defend — the concurrency design, the percentile math — under a dependency I'd just be citing, not explaining. |
| Unbounded queue | Removes the backpressure decision entirely by deferring an OutOfMemoryError to whenever traffic finally outpaces the consumer. A bounded queue with an explicit, observable drop policy is a decision; an unbounded queue is a decision not made. |

**Backpressure policy:** the queue is bounded; `record()` uses
`queue.offer()` (non-blocking). Under sustained overflow, new metrics are
dropped and counted (`getDroppedCount()`), never blocking the caller. This
is a deliberate priority ordering: it is always better for a monitoring tool
to lose some observability data under extreme load than to add latency or
blocking to the *monitored* application's own request handling.

**Why a `Thread`, not `ExecutorService`/`ScheduledExecutorService`:** a
single dedicated daemon thread is simpler to reason about than a thread
pool here — there is exactly one drain-the-queue responsibility and no
need for concurrent consumers, since concurrent consumers competing for the
same queue would just need their own coordination to avoid producing
out-of-order or duplicated batches. One thread, one responsibility.

**Where timing state lives:** the interceptor is a Spring singleton shared
across all concurrent requests — one instance, not one per request. The
request start time is stored as an `HttpServletRequest` attribute (request-scoped
by definition, no synchronization needed) rather than an interceptor
instance field, which would be a classic shared-mutable-state bug under
concurrent load.

---

## 2. HTTP shipping over a shared database

**Decision:** the starter's default `MetricSink` (`HttpMetricSink`) POSTs
batches as JSON to the dashboard's `/api/ingest/metrics` endpoint. The
monitored application has zero JPA or Postgres dependency.

**Alternative considered and rejected:** both applications connecting to
the same Postgres instance, with the monitored app writing rows directly.
Rejected because it would mean every team adopting this starter needs
direct database credentials and a JPA dependency just to report metrics —
that's a much heavier integration cost than "add a starter dependency and
set one property," and it doesn't match how separate services actually
relate to each other in practice.

**Why this still isn't the final production answer:** a failed POST drops
that batch permanently — there's no retry queue beyond the collector's own
in-memory buffer. A v2 would add a small persistent retry buffer or accept
at-least-once delivery semantics, which is real design work deliberately
left out of this version's scope rather than half-implemented. Worth saying
out loud as "here's what's next," not glossing over.

**Why the dashboard doesn't use `HttpMetricSink` on itself:** the dashboard
application supplies its own `JpaMetricSink` bean, which wins over the
starter's default via `@ConditionalOnMissingBean(MetricSink.class)`. When
an application can persist directly, looping through its own HTTP API to
reach the same database it already has a JPA connection to would add
latency for no benefit — the conditional bean wiring exists specifically to
let a host application override the default when it has a better option.

---

## 3. Percentile calculation: nearest-rank, not interpolation

**Decision:** `PercentileCalculator` sorts the sample set and returns the
value at index `ceil(p/100 * n) - 1` — the nearest-rank method.

**Alternative considered:** linear interpolation between the two nearest
ranks (NumPy's default `np.percentile` behavior), which produces smoother
estimates on small sample sizes.

**Why nearest-rank wins here:** it always returns an actual observed value,
never a synthetic interpolated number. That matters for incident triage —
"P99 was exactly this one slow request, here's its trace" is more useful
than "P99 was an interpolated value between two requests that didn't
actually happen." The tradeoff is coarser percentiles on very small sample
counts, acceptable for this use case.

---

## 4. Two separate domain models: `RequestMetric` (core) vs. `RequestMetricEntity` (dashboard)

**Decision:** `api-monitor-core` defines a plain Java `record` with zero
framework annotations. `api-monitor-dashboard` defines a separate
`@Entity` class with the same fields, mapped at the boundary by
`RequestMetricEntityMapper`.

**Why not just annotate the core record with `@Entity`:** doing so would
mean `api-monitor-core` — which is supposed to be usable by any Java
application, Spring or not — would require a JPA dependency just to
compile. The entire point of a separate core module is that its math
(percentiles, alerting, aggregation) has zero framework coupling and can be
unit tested in isolation, which is what actually happened: every
core-module test runs with no Spring context and no database.

**Cost accepted:** field duplication and a small mapper class. A conscious
tradeoff, not an oversight — worth being able to say exactly that if asked
"isn't this redundant?"

---

## 5. Why `HandlerInterceptor`, not a `Filter`

**Decision:** instrumentation happens in `ApiMonitorInterceptor implements HandlerInterceptor`,
registered via `WebMvcConfigurer`.

**Why not a Servlet `Filter`:** a `Filter` runs before Spring MVC has
resolved which `@RequestMapping` pattern matched, so it only has the raw
request URI (`/users/42`) — not the normalized template (`/users/{id}`).
`HandlerInterceptor.afterCompletion()` runs after handler mapping
completes, so `HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE` is available
on the request, giving the normalized path. That distinction is what makes
per-endpoint aggregation in the dashboard meaningful — without it, every
distinct user ID ever requested would fragment into its own "endpoint," and
the "Top 10 Slowest Endpoints" table would be useless noise.

---

## 6. Alert deduplication via a cooldown window, not stateful tracking

**Decision:** before persisting a new alert, `AlertEvaluationService`
checks `AlertRepository.existsByEndpointAndHttpMethodAndTypeAndTriggeredAtAfter(...)`
against a 10-minute cooldown window. `AlertEngine` itself stays a pure,
stateless function: snapshot in, alerts out, no memory of past evaluations.

**Why not make `AlertEngine` stateful** (track "this endpoint is already
alerted, suppress repeats until it recovers"): that would require the
engine to be a long-lived singleton with mutable per-endpoint state, which
immediately complicates testing (every test would need to manage that
state's lifecycle) and raises the question of where that state lives if the
application restarts. Pushing deduplication to a simple "does a recent row
already exist" database check keeps `AlertEngine` trivially testable —
build a snapshot, assert on the returned list, no mocking, no setup — and
makes dedup logic a one-line query rather than a stateful subsystem.

---

## 7. Native SQL for time-bucketing, not JPQL

**Decision:** the three chart-data queries (`countByTimeBucket`,
`averageLatencyByTimeBucket`, `errorRateByTimeBucket`) use
`@Query(nativeQuery = true)` with Postgres's `date_trunc(...)`.

**Why not JPQL or in-memory bucketing:** pulling every raw row across the
wire to bucket timestamps in Java doesn't scale as data grows, and JPQL has
no portable equivalent of `date_trunc`. This is a deliberate Postgres
lock-in, not an oversight — acceptable because this project's stated stack
is Postgres end-to-end. The cost: these three queries can't run against H2
in fast repository tests, which is why they have their own Testcontainers-backed
test class (`RequestMetricRepositoryBucketQueryTest`) running against a
real, disposable Postgres container instead.

**Why the bucket-unit parameter is validated against a fixed allowlist
(`minute`/`hour`/`day`) before reaching the query:** Postgres doesn't allow
`date_trunc`'s unit argument to be a normal bound parameter the way column
values are — it's effectively a literal in the query text. Validating
against a hardcoded allowlist in `AnalyticsController.validateBucket()`
*before* that value reaches the native query is what keeps this safe from
injection, since no arbitrary string from a request parameter is ever
concatenated into SQL.

---

## 8. Why the parent POM enforces 80% JaCoCo coverage at `verify`, not `test`

**Decision:** the coverage `check` goal is bound to the `verify` phase, not
`test`.

**Why:** `mvn test` should answer "do the tests pass," fast, without also
deciding whether to fail the build over a coverage number — that's a CI-gate
concern, not a local dev-loop concern. Binding the gate to `verify` means
`mvn test` stays quick for local iteration, while `mvn verify` (what CI
should run) enforces the bar.
