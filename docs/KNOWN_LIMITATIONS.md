# Known Limitations

Stated plainly, on purpose. A project that can name its own edges clearly
is more credible than one that implies it has none.

1. **At-most-once delivery over HTTP.** `HttpMetricSink` does not retry
   failed POSTs. A transient network blip between a monitored application
   and the dashboard drops that batch permanently. Acceptable for a
   monitoring signal (losing a few seconds of metrics during a network blip
   is not the same severity as losing business data), but a production
   version would add a small persistent retry buffer or explicit
   at-least-once semantics.

2. **Single dashboard instance, no horizontal scaling story.** The
   dashboard is one Spring Boot process talking to one Postgres instance.
   There's no discussion here of running multiple dashboard replicas behind
   a load balancer, or of `AlertEvaluationService`'s `@Scheduled` job
   double-firing if you did run multiple instances (it would, since nothing
   here implements distributed-scheduler locking).

3. **No data retention/rollup policy.** `request_metrics` grows unbounded.
   `RequestMetricRepository.deleteByTimestampBefore(...)` exists and is
   tested, but nothing calls it on a schedule. A production version would
   add a scheduled cleanup job and likely a rollup strategy — downsample raw
   rows older than N days into hourly aggregates.

4. **Alert notification is dashboard-only.** Alerts are persisted and shown
   in the UI; there's no Slack/email/PagerDuty integration. The `Alert`
   domain model and `AlertEngine` are deliberately decoupled from any
   specific notification channel, so adding one is a new consumer of
   `AlertEvaluationService`'s output, not a redesign — but it isn't built
   here.

5. **Postgres-specific native queries.** The three chart-bucketing queries
   use `date_trunc`, which ties the dashboard to Postgres specifically (see
   `docs/DESIGN_DECISIONS.md` section 7 for the reasoning). Porting to
   another database would require rewriting those three queries.

6. **No authentication on any endpoint.** Every `/api/**` and `/monitor`
   endpoint is open. This is a demo/portfolio project, not a
   production-ready service — a real deployment would need at minimum
   network-level restriction (internal-only ingress) and likely API-key
   auth on `/api/ingest/metrics` specifically, since it's the one endpoint
   that accepts external writes.

7. **`HttpMetricSink` uses a blocking `RestTemplate`.** Spring's modern
   guidance favors `RestClient` or `WebClient`; `RestTemplate` was chosen
   here for simplicity and because it has no reactive-stack dependency
   implications, but it's the older API, and a production version on a
   recent Spring Boot baseline would likely use `RestClient` instead.
