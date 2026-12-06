# Family Health

Spring Boot microservices for managing a family's health: profiles, health metrics (manual, CSV or
wearables), medications, appointments and vaccinations, with email reminders and an AI assistant (Claude)
that answers questions from your records.

```
 Browser / wearables
        │
        ▼
 api-gateway :8080 ──► web-app :8086  (Thymeleaf UI, Spring Security login, ownership checks, ingest API)
                          │
      ┌──────────────┬────┴─────────┬───────────────────┬────────────────────┐
      ▼              ▼              ▼                   ▼                    ▼
 user-service   member-service  health-record-service  notification-service  ai-chat-service ──► Claude API
   :8084           :8081           :8082                 :8085 ──► SMTP        :8083
 (accounts,      (family         (metrics, meds,       (scheduled email      (read-only tools over
  BCrypt,         members)        appointments,         reminders)            member + health data)
  device tokens)                  vaccinations)
      │              │              │                     │
      └──────── PostgreSQL: users, members, health_records, notifications ────────┘
                     everything registers with discovery-server :8761 (Eureka)
```

Only the gateway is public. It routes everything to **web-app**, which handles login and checks that
every member and record belongs to the signed-in account before calling the internal services.
Every call between services carries a short-lived JWT, and each service enforces it too (see
[Service-to-service JWT](#service-to-service-jwt)).

## Features

- **Login / register** with Spring Security (form login, BCrypt passwords held only by user-service, CSRF, 8h sessions)
- **Family members** with relationship, date of birth, blood type, allergies, notes
- **Health metrics**: weight, height, blood pressure, blood glucose, heart rate, sleep, steps, temperature;
  charts (7d/30d/90d/1y), min/avg/max, source shown (manual / wearable device / import)
- **Wearables**: per-account device token + `POST /api/ingest/measurements`; **CSV import**
- **Medications** with daily reminder times, **appointments**, **vaccinations** (due/overdue/completed)
- **Email reminders**: medication at each reminder time, appointments 24h before, vaccines 7 days before
  and on the due date. Each reminder is sent once (tracked in a sent-log), and you can switch them off in Settings
- **AI assistant**: ask questions about your family's data; Claude can only read the signed-in account's records

## Run with Docker

```bash
mvn -DskipTests package
cp .env.example .env        # then edit: JWT_SECRET (required), ANTHROPIC_API_KEY, TZ, optional SMTP
docker compose up --build
```

| URL | |
|---|---|
| http://localhost:18080 | The app. Demo login: `demo@familyhealth.local` / `demo1234` |
| http://localhost:8025 | Mailpit: catches every reminder email locally |
| http://localhost:18761 | Eureka dashboard |

Host ports are 18080/18761/15432 to avoid clashing with common local services; change them with
`GATEWAY_PORT`, `EUREKA_PORT`, `POSTGRES_PORT`, `MAILPIT_PORT` in `.env`.

> If you ran an earlier version with Docker, run `docker compose down -v` once so Postgres re-creates
> the databases (the new `users` and `notifications` databases are created only on first init).

## Run without Docker (in-memory H2 databases)

```bash
mvn -DskipTests package
export EUREKA_URL=http://localhost:18761/eureka ANTHROPIC_API_KEY=sk-ant-... JWT_SECRET="$(openssl rand -base64 48)"
SERVER_PORT=18761 java -jar discovery-server/target/discovery-server-0.1.0-SNAPSHOT.jar &
for s in user-service member-service health-record-service notification-service ai-chat-service web-app; do
  java -jar $s/target/$s-0.1.0-SNAPSHOT.jar --spring.profiles.active=local &
done
SERVER_PORT=18080 java -jar api-gateway/target/api-gateway-0.1.0-SNAPSHOT.jar &
```

Wait about 30 seconds for the services to find each other, then open http://localhost:18080.
For emails, run a local SMTP inbox: `docker run --rm -p 1025:1025 -p 8025:8025 axllent/mailpit`.

## Email reminders

notification-service checks every minute. Defaults send to Mailpit; for real email set in `.env`
(Gmail example — needs an [App Password](https://myaccount.google.com/apppasswords)):

```
MAIL_HOST=smtp.gmail.com
MAIL_PORT=587
MAIL_USERNAME=you@gmail.com
MAIL_PASSWORD=your-16-char-app-password
MAIL_SMTP_AUTH=true
MAIL_STARTTLS=true
MAIL_FROM=Family Health <you@gmail.com>
```

Use **Settings → Send a test email** to check the setup. Reminder times are read in the `TZ` time zone, so set
`TZ` to where you live (e.g. `TZ=Asia/Ho_Chi_Minh`). Reminders go to the account's email address.

## Wearables & data import

**Device API.** Create a token in **Settings → Wearables & devices**, then push readings from any device, phone
automation (iOS Shortcuts, Health Auto Export, Tasker) or script:

```bash
curl -X POST http://localhost:18080/api/ingest/measurements \
  -H "Authorization: Bearer fh_..." -H "Content-Type: application/json" \
  -d '{"memberId": 1, "deviceName": "Apple Watch", "measurements": [
        {"type": "STEPS", "value": 8421, "measuredAt": "2026-12-04T22:00:00"},
        {"type": "HEART_RATE", "value": 61},
        {"type": "BLOOD_PRESSURE", "value": 118, "value2": 76}]}'
```

Types: `WEIGHT, HEIGHT, BLOOD_PRESSURE` (value = systolic, value2 = diastolic)`, BLOOD_GLUCOSE, HEART_RATE,
SLEEP` (hours)`, STEPS, TEMPERATURE`. `measuredAt` defaults to now; `unit` defaults per type.

**CSV import** (**Import** page): `measured_at,type,value,value2,unit,device`, one reading per line.

There is no direct OAuth integration with vendor clouds (Fitbit, Garmin, Withings, Google Health Connect) yet;
the ingest API is the hook for adding one.

## AI assistant

The **AI assistant** page sends your question to ai-chat-service, which gives Claude (`claude-haiku-5-5` by default)
read-only tools: list family members, latest metrics, metric history, medications, appointments, vaccinations.
Every tool is limited to the signed-in account; a member id from another account is rejected.
The records Claude looks up are sent to the Anthropic API to produce the answer.

| Env var | Default | |
|---|---|---|
| `ANTHROPIC_API_KEY` | — | Required for the assistant (the rest of the app works without it) |
| `CLAUDE_MODEL` | `claude-haiku-5-5` | Cheapest. `claude-sonnet-5-5` / `claude-opus-5-5` reason better about trends, at higher cost |
| `CLAUDE_EFFORT` | `medium` | `low` = faster/cheaper, `high` = more thorough |

## Service-to-service JWT

The internal services no longer trust whoever calls them. The shared `common-security` module makes every
call between services carry `Authorization: Bearer <JWT>`, signed with HS256 using `JWT_SECRET` (the same
value on every service; startup fails if it is missing or shorter than 32 bytes). Tokens are minted per
request and expire after 2 minutes (`app.jwt.ttl`); audience `family-health-internal`.

| Token | `sub` | `scope` | Used for |
|---|---|---|---|
| Account | account id | `account` | Everything web-app does for the signed-in user; ingest API calls for the device token's account |
| Service | calling service | `service` | Login, registration, device-token lookup, scheduled reminders |

- An **account token only reaches its own data**: member-service returns 404 for another account's member
  and 403 for another `accountId`; user-service, notification-service and ai-chat-service reject another
  account id with 403; health-record-service asks member-service (with the same token) whether the member
  is the caller's before reading or changing records.
- Tokens are **forwarded**: ai-chat-service's tool calls and health-record-service's member checks reuse
  the account of the incoming token.
- **Service-only endpoints** (`app.jwt.service-paths`): user-service register/authenticate/device-token
  resolve, and health-record-service's cross-account reminder queries.
- No token or a bad token gets 401. `/actuator/health` stays open.
- web-app's browser login is unchanged (session cookie); the gateway does not accept or forward these JWTs.

To act explicitly for an account or as the service in code, wrap the calls in `CallContext.asAccount(id, ...)`
or `CallContext.asService(...)`.

## Tests

`mvn test` runs the unit and web tests, including the ownership checks (one account can't read or change
another account's data), CSV parsing, reminder scheduling, the AI tool scoping, and the internal JWT
(signature/audience/expiry checks, and services rejecting missing tokens or other accounts' data).

## Before storing real health data

- Serve it over **HTTPS** (put a TLS-terminating proxy in front of the gateway).
- Use **database migrations** (Flyway/Liquibase) instead of `ddl-auto: update`, and back up Postgres.
- Internal services require a JWT signed with `JWT_SECRET`; keep that secret out of git and still keep the
  services off the public network (in Docker only the gateway, Eureka, Postgres and Mailpit ports are
  published — drop the last three in production). Anyone with the secret can act for any account.
- Not included yet: password reset / email verification, login rate limiting, sharing a family between
  several accounts, persistent AI chat history.
