# API Reference

All analytics/alert endpoints live on the **dashboard** application
(default port `8080`). All `from`/`to` query parameters are ISO-8601
instants (e.g. `2026-06-22T10:00:00Z`); if omitted, default to the last hour.

---

## `GET /api/analytics/summary`

Powers the four dashboard cards.

**Query params:** `from`, `to` (both optional)

**Response 200:**
```json
{
  "totalRequests": 1542,
  "averageLatencyMs": 187.3,
  "p95LatencyMs": 620,
  "errorRatePercent": 3.2
}
```

---

## `GET /api/analytics/endpoints/slowest`

Top N endpoints sorted by P95 latency, descending.

**Query params:** `from`, `to` (optional), `limit` (default 10, max 100)

**Response 200:**
```json
[
  {
    "endpoint": "/users/slow-users",
    "httpMethod": "GET",
    "totalRequests": 84,
    "averageLatencyMs": 1840.5,
    "p95LatencyMs": 2890,
    "p99LatencyMs": 2950,
    "errorRatePercent": 0.0
  }
]
```

---

## `GET /api/analytics/endpoints/highest-errors`

Top N endpoints sorted by error rate, descending. Endpoints with 0% error
rate are excluded.

**Query params:** `from`, `to` (optional), `limit` (default 10, max 100)

**Response 200:** same shape as `endpoints/slowest`.

---

## `GET /api/analytics/trends/request-volume`

Time-series request counts, bucketed.

**Query params:** `from`, `to` (optional), `bucket` (`minute` | `hour` | `day`, default `minute`)

**Response 200:**
```json
[
  { "timestamp": "2026-06-22T10:00:00Z", "value": 42.0 },
  { "timestamp": "2026-06-22T10:01:00Z", "value": 38.0 }
]
```

---

## `GET /api/analytics/trends/latency`

Time-series average latency, bucketed. Same shape as `request-volume`,
`value` is average latency in milliseconds for that bucket.

---

## `GET /api/analytics/trends/error-rate`

Time-series error rate, bucketed. Same shape as `request-volume`, `value`
is the error rate as a percentage (0–100) for that bucket.

---

## `GET /api/alerts`

Paginated alert history, newest first.

**Query params:** `page` (default 0), `size` (default 20, max 100)

**Response 200:**
```json
{
  "content": [
    {
      "id": 17,
      "endpoint": "/users/slow-users",
      "httpMethod": "GET",
      "type": "HIGH_LATENCY",
      "severity": "CRITICAL",
      "message": "P95 latency 2890ms exceeds critical threshold 2000ms",
      "triggeredAt": "2026-06-22T10:05:00Z"
    }
  ],
  "pageNumber": 0,
  "pageSize": 20,
  "totalElements": 1,
  "totalPages": 1,
  "last": true
}
```

`type` is one of `HIGH_LATENCY`, `HIGH_ERROR_RATE`.
`severity` is one of `WARNING`, `CRITICAL`.

---

## `POST /api/ingest/metrics`

Receives batches from remote applications using `HttpMetricSink`. Not
intended to be called directly by a human — this is the wire contract
between a monitored application's collector and this dashboard.

**Request body:**
```json
[
  {
    "endpoint": "/users",
    "httpMethod": "GET",
    "statusCode": 200,
    "durationMillis": 42,
    "timestamp": "2026-06-22T10:00:00Z"
  }
]
```

**Validation:** `endpoint`/`httpMethod` must be non-blank, `statusCode` must
be 100–599, `durationMillis` must be ≥ 0, `timestamp` required, batch size
≤ 1000.

**Response:** `202 Accepted` (empty body) on success, `400 Bad Request`
(see error shape below) on validation failure.

---

## Error response shape

Every error from any endpoint above returns this shape:

```json
{
  "timestamp": "2026-06-22T10:00:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "details": ["endpoint: must not be blank"]
}
```

`details` is an empty array when there's nothing more specific to report
than `message` itself.
