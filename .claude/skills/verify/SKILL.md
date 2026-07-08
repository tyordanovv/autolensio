---
name: verify
description: How to launch and drive this Spring Boot API locally for end-to-end verification without touching the real dev DB or sending real email via Zoho.
---

# Verifying autolendio-analytics locally

## Environment facts

- Postgres runs in the `local-pg` container on port 5439 (NOT the repo's docker-compose service — that port is already taken by `local-pg`). The real dev DB is `car_scraper`; never run verification against it.
- `application-local.yml` (gitignored) holds real Zoho SMTP creds — never boot with real mail config during verification.
- `/actuator/health` hangs when the mail host is a dumb fake SMTP server (mail health indicator probe); use the `Started AutolendioAnalyticsApplication` log line as the readiness signal instead.
- Stale compiled migrations can linger in `target/classes/db/migration` — run `./mvnw clean` if Flyway logs duplicate-looking versions.

## Recipe

1. Scratch DB: `docker exec local-pg psql -U postgres -c "CREATE DATABASE verify_x;"`
2. Fake SMTP sink: minimal Node TCP server on 127.0.0.1:2525 answering 220/250/354, dumping DATA to files (JavaMail is satisfied by `250-sink\r\n250 8BITMIME`).
3. Launch (background):
   ```bash
   JAVA_HOME="D:/Programs/Java/jdk" JWT_SECRET="<any 32+ chars>" DB_NAME=verify_x \
   MAIL_HOST=127.0.0.1 MAIL_PORT=2525 MAIL_PASSWORD=dummy \
   SPRING_APPLICATION_JSON='{"spring":{"mail":{"properties":{"mail":{"smtp":{"auth":"false","starttls":{"enable":"false","required":"false"}}}}}}}' \
   ./mvnw spring-boot:run
   ```
   (`-Dspring-boot.run.arguments` did NOT propagate the starttls overrides; `SPRING_APPLICATION_JSON` works.)
4. Users: `POST /api/auth/register` (email/password/firstName/lastName), then
   `UPDATE users SET email_verified=true, is_active=true;` on the scratch DB.
   Admin role = register with an email from `security.admin-emails` in application.yml.
5. Login: `POST /api/auth/login` → token is in `access_token` (snake_case).
6. Async email dispatch can take ~20s per message against the fake sink — poll the app log for `Finished dispatching` before asserting.
7. Teardown: kill the app PID (find via `netstat -ano | grep :8081`), drop the scratch DB.

## Test invocations

- Unit tests: `JAVA_HOME=D:/Programs/Java/jdk JWT_SECRET=<32+ chars> ./mvnw test`
- `*IT` classes (Testcontainers, need Docker): explicit `-Dtest='SomethingIT'`
