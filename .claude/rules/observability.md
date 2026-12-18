---
paths:
  - "services/api/**/infrastructure/observability/**"
  - "services/api/**/adapter/in/batch/**"
  - "services/api/**/adapter/out/scraper/**"
  - "services/api/**/adapter/out/govdata/**"
  - "services/api/**/application.yml"
---

# Logging and tracing (`infrastructure/observability/`)

Micrometer Tracing over OpenTelemetry (`spring-boot-starter-opentelemetry`, with the OTLP metrics registry excluded because it would push to `localhost:4318` every minute). Every HTTP request and every `@Scheduled` run opens a trace. Its id is on every log line (`logging.pattern.correlation`) and on the response as `X-Trace-Id`, so finding everything one request did is `journalctl -u javaapp | grep <traceId>`.

- **Request log.** `RequestLoggingFilter` writes one line per request (`method path status durationMs user`), skipping `/actuator`, `/ws` and preflights. WARN for 5xx and for anything over `app.observability.slow-request-threshold` (3s), DEBUG for the open-tracking pixel, INFO otherwise. It **never logs the query string** (verification, reset and unsubscribe tokens travel there), and a route with a `{token}` variable logs as its pattern. The user comes from a request attribute set by `JwtAuthenticationFilter`, since the security context is gone by the time this filter logs.
- **Work that leaves the request thread must carry its trace.** `@Async` does, through `AsyncTracingConfig`; a new worker pool must come from `TracedExecutors`, or its logs lose the trace id. `AsyncTracingConfig` keeps a thread per call on purpose: Boot's pooled `applicationTaskExecutor` backs off here because the STOMP broker defines executors of its own, and `@Async` has always run on that fallback.
- **Outbound HTTP.** New clients start from `OutboundHttpClients.builder(name)`, not `RestClient.builder()`: that is what sends W3C `traceparent` and writes the `service= method= path= status= durationMs=` line. GETs log at DEBUG because the state publisher polls the scraper every 5s. The scraper does not read `traceparent` yet, so a trace currently stops at its door.
- **Scheduled jobs.** `ScheduledJobLoggingAspect` logs start, finish and failure for every cron `@Scheduled`, so jobs should not log their own, and posts a failure to the team chat. Fixed-delay pollers are left out; a new one stays quiet automatically.
- **5xx go to the team chat too.** `RequestLoggingFilter` counts every 5xx under its logged path for `TeamAlertService`, which posts them in batches (`team-chat.md`).

## Shipping spans

Nothing leaves the process by default. To send spans to a collector, set `MANAGEMENT_OPENTELEMETRY_TRACING_EXPORT_OTLP_ENDPOINT=http://<collector>:4318/v1/traces` and `MANAGEMENT_TRACING_SAMPLING_PROBABILITY=1.0` (Boot keeps 10% otherwise; trace ids in the logs are unaffected by sampling). For JSON log lines, set `LOGGING_STRUCTURED_FORMAT_CONSOLE=ecs`.
