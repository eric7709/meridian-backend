# Meridian API

Spring Boot 3.5 (Java 25) backend for a secondary-school management system: 22 entities, 123 endpoints,
access + refresh token auth, WebSocket events, Redis-backed caching and rate limiting, and the results workflow that ties a
teacher's marks to a published report card.

Built to the same shape as the Palate reference module: one package per entity, one service class per
operation, `record` request DTOs, `@Getter/@Setter` response DTOs, MapStruct mappers, criteria objects for
search, and a `SimpMessagingTemplate` broadcaster per resource.

---

## Running on Postgres

The project ships with in-memory H2 so a clone runs with one command. Two ways to point it at
Postgres — the driver, schema and pooling are already configured:

```bash
# a) the profile, which already has your local values (palatedb / postgres)
mvn spring-boot:run -Dspring-boot.run.profiles=postgres
#    or: SPRING_PROFILES_ACTIVE=postgres mvn spring-boot:run

# b) any profile, by environment (.env is read automatically)
DB_URL=jdbc:postgresql://localhost:5432/palatedb
DB_USER=postgres
DB_PASSWORD=…
```

Three things worth knowing:

- **`ddl-auto`** is `update` by default (`DDL_AUTO`), which creates the tables on the first boot against
  an empty database. Once they exist, set `DDL_AUTO=validate` so a mismatch fails loudly instead of
  being altered silently — that is what the `prod` profile does.
- **Database indexes** declared on the entities are created by Hibernate when using `DDL_AUTO=update`.
  Existing production databases use `validate`, so apply
  [`src/main/resources/db/performance_indexes.sql`](src/main/resources/db/performance_indexes.sql)
  to PostgreSQL once before deploying this version. The script uses `IF NOT EXISTS` and can be rerun.
- **The `postgres` profile points at `palatedb`**, the database the Palate project used. Meridian creates
  its own tables there; if you would rather keep the two apart, create a dedicated database and change
  one line in `application-postgres.yml`.
- **Seeding stays on** in `dev`/`postgres`, so the first run gives you the accounts from
  [SEEDED-CREDENTIALS.md](SEEDED-CREDENTIALS.md). The `prod` profile switches seeding off — and then
  nothing can log in until a first admin exists, because `POST /users` needs an admin. Create that
  admin before you deploy, or say the word and I will add a bootstrap-admin property.

## Seeded logins

Development credentials live in **[SEEDED-CREDENTIALS.md](SEEDED-CREDENTIALS.md)** — six accounts worth
remembering plus a whole school behind them (1,334 logins in total), all with the password
`Password@123`, created by the seeder when `meridian.seed.enabled=true`.

## Quick start

**JDK 25** and Maven 3.9+ (the build targets `release 25`, so older JDKs cannot compile it). Redis is
optional: on startup the app probes for it and uses it when present, otherwise it keeps the cache and the
rate limiter in memory — no configuration needed either way.

```bash
mvn spring-boot:run                      # http://localhost:8080
# or
mvn -B -DskipTests package && java -jar target/meridian-1.0.0.jar
```

What you will see in the log tells you which backend won:

```
RedisAvailability : Redis reachable at localhost:6379 — cache and rate limiting will use it
CacheConfig       : Cache provider: Redis (prefix 'meridian:')
RateLimitConfig   : Rate limiter: Redis (240 requests/min, 60 on auth)
```

…or, with no Redis running:

```
RedisAvailability : No Redis at localhost:6379 (ConnectException) — falling back to in-memory cache and rate limiter
```

| Surface | URL |
| --- | --- |
| Swagger UI | `/swagger-ui.html` |
| OpenAPI JSON | `/v3/api-docs` |
| H2 console | `/h2-console` — `jdbc:h2:mem:meridian`, user `sa`, empty password |
| WebSocket / STOMP | `/ws`, topics `/topic/<resource>/{created,updated,deleted}` |

Seeded accounts — password `Password@123` for every one of them:

| Role | Identifier | Email |
| --- | --- | --- |
| Admin (ADM/001) | `admin@meridian.test` | Adaeze Obi |
| IT_SUPPORT (ITS/001) | `itsupport@meridian.test` | Femi Adeleke |
| Teacher (TCH/001) | `teacher@meridian.test` | Chinedu Bello, form teacher of SS2 A |
| Student (STU/2026/001) | `student1@meridian.test` | Amaka Nwosu, SS2 A |

### What the seeder puts in the database

There is enough data to page, search and sort on the first run, not just enough to log in:

| | |
| --- | --- |
| Students | **1,248** across 36 classes (`STU/2026/0001` … `1248`) |
| Staff | **86** — admin, IT support, 84 teachers (`teacher2@…` … `teacher84@…`) |
| Classes | **36** — JSS1–SS3, six arms each, current session |
| Subjects | **12** — the usual Nigerian junior/senior mix |
| Sessions | **6** — `2021/2022` … `2026/2027`, only the last one current |
| Enrolments | **4,343** — every student enrolled in each session they were at the school, so the trend chart rises 204 → 1,248 |
| Fee payments | **1,020** receipts, JSS ₦90–120k, SS ₦120–180k |
| Result sheets | **9** in SS3 A and SS1 B, in every status (draft, pending, approved, rejected) |
| Attendance | **today**, for three classes |
| Leave requests | **11** — two approved and covering today, so the "on leave" card reads 2 |
| Activity | **12** backdated entries, 10 minutes to 6 days old |

Two knobs in `config/DataSeeder.java`: `STUDENT_COUNT` and `TEACHER_COUNT`. Lower them if you want a
faster boot; raise them if you want to watch pagination work harder. Seeding 1,248 students takes
**~2.7 s**, because the BCrypt hash for `Password@123` is computed once and reused — hashing per
account would add nearly two minutes.

Seed data beyond the two numbers: session `2026/2027` (current) and `2025/2026` (archived), terms
1=FIRST (active) / 2=SECOND / 3=THIRD, grade scale A1 75+, B2 70, B3 65, C4 60, C5 55, C6 50, D7 45,
E8 40, F9 <40. Two classes are deliberately left without a form teacher, so
`classes.withoutFormTeacher` on the dashboard is a real number and not always zero.

### With Redis

```
docker compose up -d redis        # redis:7.2-alpine, port 6379
mvn spring-boot:run               # auto-detects it
```

That is all — `meridian.cache.provider` and `meridian.ratelimit.backend` default to `auto`, which
means "Redis if the startup probe reaches it". To make Redis mandatory (recommended in production, so a
missing server is loud instead of silent) run with the `redis` profile:

```bash
SPRING_PROFILES_ACTIVE=dev,redis mvn spring-boot:run
```

`application-redis.yml` forces `provider: redis` / `backend: redis` and reads `REDIS_HOST`, `REDIS_PORT`,
`REDIS_PASSWORD`. Either way Redis is **never a hard dependency**: if it goes away mid-flight the cache
degrades to database reads and the limiter fails open — the API keeps serving.

---

## Package layout — one folder per entity

There is no `identity/`, `academic/`, `results/`, `campus/` grouping any more. Every entity owns a
top-level package that holds its whole slice, exactly like `com.app.palate.menu`:

```
com/app/meridian/
├── term/
│   ├── Term.java                 entity (extends BaseEntity)
│   ├── TermController.java       /api/meridian/terms
│   ├── TermRepository.java
│   ├── TermEvents.java           STOMP broadcaster on /topic/terms/*
│   ├── dto/
│   │   ├── TermRequestDTO.java   record
│   │   ├── TermResponseDTO.java  @Getter/@Setter
│   │   └── TermSearchCriteria.java
│   ├── services/                 one class per operation
│   │   ├── CreateTerm.java  GetTermById.java  UpdateTerm.java  DeleteTerm.java
│   │   ├── SearchTerms.java  GetActiveTerm.java
│   ├── utils/TermMapper.java     MapStruct, componentModel = "spring"
│   └── enums/TermName.java
├── common/       BaseEntity, PageResponse
├── config/       security, OpenAPI, CORS, seeder, WebMvcConfig
├── exceptions/   ApiException family + GlobalExceptionHandler
├── security/     JWT filter, principal, SecurityUtils
├── cache/        cache names, properties, memory + redis cache managers
├── ratelimit/    limiter interface, memory + redis implementations, interceptor
└── utils/        ValidationUtils, EntityResolver
```

22 entities: `academicsession announcement attendance auditlog classroom department enrollment feepayment
gradescale leaverequest resultsheet schoolsettings score staff student subject supportticket
teachingassignment term termreport timetableslot user`.

401 Java files, ~15.5k lines, 123 endpoints, 24 top-level packages.

---

## Domain rules the code enforces

- **Marks** — `caScore` ≤ 40 and `examScore` ≤ 60; `total` is always `caScore + examScore`, and the grade
  and remark always come from the `grade_scales` table (`GradeScaleLookup`), never from the client.
- **Result-sheet workflow** — `DRAFT → PENDING → APPROVED | REJECTED`. Only the owning teacher may edit or
  submit; only an admin may approve or reject; an `APPROVED` sheet is immutable (409 on further submits).
- **Visibility** — a student sees a score only when its sheet is `APPROVED` *and* the settings row has
  `allowStudentView`; the full-year view skips terms that are not published (`ResultVisibilityGate`).
- **Ownership scoping** — `/teachers/me/*` and `/students/me/*` resolve the caller; a teacher can only open
  sheets for assignments they own (`CreateResultSheet.requireOwner`).
- **Optional modules** — `schoolsettings.feesEnabled` / `departmentsEnabled`; when off, `ModuleGate` makes
  the route answer **404**, not 403.
- **Timetable** — overlapping slot for the same class or teacher → **409**; day/period validated.
- **Single active term** — activating a term deactivates the others (enforced in `CreateTerm`/`UpdateTerm`),
  and it is the default term everywhere a term is optional (attendance marking, attendance summary).
- **Attendance needs only a class** — `POST /attendance` takes `classId` + the marks: the active term and
  today's date (school timezone) are detected and echoed back. A date outside the term's session is `400`.
- **Single settings row** — `GetSchoolSettings` creates it on first read; there is no create/delete route.
- **Audit trail** — `AuditTrail` writes an `audit_logs` row for every mutation, with actor, action and entity.
- **Subject codes are optional** — a junior secondary school that has no codes can post just a name and one
  is generated (`SUB/2026/001`, collision-safe); a code the school does send is kept and stays unique.

---

## API conventions

### Envelope

Every list answers `{ data, page, limit, total, totalPages }` (`PageResponse`). Singles answer the object
directly. Errors are `{ timestamp, status, error, message, path }`.

### Dashboard: one call, four cards

`GET /api/meridian/dashboard/stats` — ADMIN, IT_SUPPORT and TEACHER. Replaces the four list calls the
cards would otherwise need (`students`, `staff`/`staff/on-leave`, `fees/summary`, `classes`):

```json
{
  "students": { "total": 3, "newInCurrentSession": 3 },
  "staff":    { "total": 2, "onLeave": 0 },
  "fees":     { "enabled": true, "collected": 150000.0, "payments": 1,
                "studentsPaid": 1, "target": 1000000.0, "percentOfTarget": 15.0 },
  "classes":  { "total": 2, "withoutFormTeacher": 1 }
}
```

- It composes `GetFeeSummary`, `GetStaffOnLeave` and `GetSchoolSettings` instead of adding a second
  way to count the same rows, so a card can never disagree with the screen it links to.
- `fees.enabled` is `false` when the fees module is switched off — the card hides, the page still loads.
- `target` / `percentOfTarget` are `null` unless you set `meridian.dashboard.fee-target`
  (`DASHBOARD_FEE_TARGET`). Nothing in the schema stores an expected amount, so there is no other
  source for that percentage.
- `classes.withoutFormTeacher` is what "all teachers assigned" should key off; `students.newInCurrentSession`
  is what "+12 this term" should key off (it counts enrolments in the current session, not new user rows).

### Dashboard: the enrollment trend chart

`GET /api/meridian/dashboard/enrollment-trends?years=6` — ADMIN, IT_SUPPORT, TEACHER.

```json
[{ "year": 2021, "boys": 96,  "girls": 108, "total": 204 },
 { "year": 2026, "boys": 600, "girls": 648, "total": 1248 }]
```

One point per session, oldest first, `years` clamped to 1–20 (default 6). `total` is included so the
chart never adds up its own series.

- **One query, no N+1:** `EnrollmentRepository.countBySessionAndGender` is a grouped projection —
  `[sessionId, Gender, count]` — and the service assembles the points from that plus the session list.
  Nothing loads an entity.
- **The year comes from the session label** (`"2026/2027"` → 2026), not from a date function: H2 and
  Postgres disagree about `year()` in JPQL, and the label is what the school actually calls the year.
- **A session with no enrolments still gets a point** (`0 / 0`), so the axis keeps its gaps instead of
  silently shortening.
- The newest point always equals `students.newInCurrentSession` from `/dashboard/stats` — the two
  endpoints read the same rows, and a test asserts it.

### Search: filtering, paging, sorting (every list endpoint)

Criteria classes take the same parameter names across all entities, including the aliases the frontend
screens already send:

| Parameter | Alias | Meaning |
| --- | --- | --- |
| `search` | `q` | free-text match over the entity's searchable columns |
| `page` | — | 1-based page number (default 1) |
| `limit` | — | page size, clamped to 1..200 (default 20) |
| `sortBy` | `sort` | whitelisted column (default `id`) |
| `sortDirection` | `order` | `asc` / `desc` (default `desc`) |

Plus per-entity filters and ranges, e.g. `students?currentClassId=1&status=ACTIVE`,
`term-reports?minAverage=60&maxAverage=79`.

Sorting is **validated**: an unknown key is a `400` that lists what is allowed, instead of silently sorting
by `id`. Related fields sort too — `students?sort=fullName&order=asc` orders by the joined `user.fullName`
(the alias `fullName` maps to `user.fullName`), and free text on students matches `studentNo`,
`guardianName`, `user.fullName` and `user.email`.

```bash
curl "$API/students?q=amaka&page=1&limit=10&sort=fullName&order=asc" -H "Authorization: Bearer $TOKEN"
```

### Auth: access + refresh tokens

`POST /auth/login` answers two tokens:

| Token | Kind | Lifetime | How it is checked |
| --- | --- | --- | --- |
| `accessToken` | JWT (HS512, `typ=access`) | 30 min | signature only — stateless |
| `refreshToken` | opaque 256-bit random, stored **hashed** | 14 days | looked up in the token store |

`POST /auth/refresh {"refreshToken"}` returns a **new pair**; the token you sent is spent. Refresh tokens
rotate on every use, so a replayed one is treated as theft: the request is refused **and every session of
that account is revoked**. `POST /auth/logout {"refreshToken"}` revokes that session, `allDevices: true`
revokes all of them.

The store is Redis when it is reachable (`meridian:auth:refresh:*`) and per-JVM memory otherwise, the same
choice the cache and limiter make.

### Forgot password, end to end

`POST /auth/forgot-password {email}` always answers `202` with the same message, so it never reveals
whether an address exists. For a real account it stores a single-use, hashed token (30 minutes) and
`ResetMailer` mails a link to the **frontend**:

```
${meridian.auth.reset-link-base}?token=<raw token>
  => http://localhost:3000/reset-password?token=9f2c…
```

`reset-link-base` defaults to `http://localhost:3000/reset-password`; put `{token}` in it for a
path-style route (`/reset-password/{token}`). The page reads the token off its own URL and sends it
back with the new password:

```
POST /auth/reset-password {"token":"9f2c…","newPassword":"…"}   -> 204
```

That spends the token, enforces `PasswordPolicy` (8+ chars, at least one letter and one digit),
**revokes every refresh token** of the account, and returns no session — the client signs in again
with the password it just chose, so a stolen reset token cannot hand out tokens by itself. A second
use of the same token is `400`, and asking again invalidates the previous link.

**Mail server.** `spring-boot-starter-mail` is on the classpath, but `JavaMailSender` only exists when
`spring.mail.host` is set. With no SMTP configured the link is logged instead of sent and everything
else behaves identically:

```
INFO  ResetMailer : Password reset for teacher@meridian.test — link: http://localhost:3000/reset-password?token=… (valid for 30 minutes)
WARN  ResetMailer : spring.mail.host is not configured: the link above was logged, not mailed
```

Set the block in `application.yml` (or env: `MAIL_HOST`, `MAIL_USERNAME`, `MAIL_PASSWORD`,
`MAIL_FROM`) to send for real. The mail is `multipart/alternative` — plain text plus an HTML button —
and a mail failure is logged without turning the `202` into an error.

While `meridian.auth.expose-reset-token` is on (default in `dev`, `EXPOSE_RESET_TOKEN=false` in
production) the response also carries `resetToken` and `resetLink`, so an API-only setup, Postman or
the smoke test can complete the flow without a mailbox:

```json
{"message":"If that email belongs to an account, a reset link has been sent",
 "resetToken":"9f2c…","resetLink":"http://localhost:3000/reset-password?token=9f2c…"}
```

### Attendance: no date, no term

The mark screen should not have to tell the server what year it is. Both the read and the write detect
the active term and today's date in the school's own timezone (`meridian.timezone`, default
`Africa/Lagos`, override with `SCHOOL_TIMEZONE`) — a register marked at 23:40 Lagos time lands on that
Lagos day even when the JVM runs in UTC.

```
GET /attendance/today?classId=2
  -> {"termId":3,"termName":"FIRST","sessionLabel":"2026/2027","date":"2026-11-24","marked":0,
      "entries":[{"studentId":5,"studentNo":"STU/2026/001","studentName":"Amaka Obi","status":null}, …]}

POST /attendance {"classId":2,"entries":[{"studentId":5,"status":"PRESENT"}]}   -> 201
  -> [{"id":41,"date":"2026-11-24","status":"PRESENT","studentId":5,"termId":3, …}]
```

- The response always echoes the term and the date that were used, so the client never guesses.
- `termId` / `date` are still accepted — send them only to correct another term or back-fill an earlier
  day. A date outside the term's session answers `400` with the session range in the message.
- One row per student per day (`uk_attendance_student_date`): marking again corrects the row.
- `GET /attendance/summary?classId=2`, `GET /students/me/attendance/summary` and `GET /attendance/today`
  all fall back to the active term the same way.

### Images: student, teacher, admin, logo

Every picture goes through the API, never from the browser to Cloudinary — the secret stays here.
`users.image_url` backs the student, teacher and admin photos (they are all one account row), and
`school_settings.logo_url` the crest. Both come back in the responses as `imageUrl` / `logoUrl`.

```
POST /api/meridian/uploads/images          multipart file + purpose + optional userId  -> 202 queued
POST /api/meridian/uploads/images/sync     same, answers with the URL                  -> 201 done
GET  /api/meridian/uploads/images/{jobId}  poll the queued one: QUEUED / COMPLETED / FAILED
POST /api/meridian/settings/logo           admin only, compressed and stored, 200 with the settings
```

`purpose` decides where the URL lands: `USER_AVATAR` (the caller's own account, whatever `userId`
says), `STUDENT_PHOTO` / `STAFF_PHOTO` (admin or IT support, `userId` required), `SCHOOL_LOGO`
(admin), `OTHER` (URL returned, nothing saved).

**The worker.** Compression and the Cloudinary round trip run on a pool of 2–4 threads
(`MediaWorkerConfig`), so a form submit returns in milliseconds with a job id instead of waiting for
the network. When the queue is full the caller runs the job itself rather than losing the picture.
The finished URL is written to the row by the worker and pushed to `/topic/users/updated`, so a
screen that was already open refreshes itself.

**Compression** replaces the `sharp` call: JDK `ImageIO` downscales to `meridian.uploads.max-width`
(1200, never upscaling), re-encodes JPEG at `jpeg-quality` (0.8), keeps PNG when the source has
transparency and flattens onto white otherwise. Input over `max-bytes` (5MB) is refused before any
worker sees it.

**Cloudinary is optional.** With `meridian.cloudinary.enabled=false` (the default) the bytes go to
`meridian.uploads.directory` and are served from `/uploads/**`, so uploads work with no account, no
network and no credentials in the repo. Fill these in, flip the switch, restart:

```yaml
meridian:
  cloudinary:
    enabled: true
    cloud-name: ${CLOUDINARY_CLOUD_NAME:}     # placeholder — fill in when the account exists
    api-key: ${CLOUDINARY_API_KEY:}
    api-secret: ${CLOUDINARY_API_SECRET:}     # server-side only, never NEXT_PUBLIC_*
    folder: ${CLOUDINARY_FOLDER:meridian}
```

`.env.example` lists every variable. Uploads are **signed** (SHA-1 over `folder`, `public_id`,
`timestamp` + the secret) and sent to `https://api.cloudinary.com/v1_1/{cloud}/image/upload` with a
plain `java.net.http.HttpClient` — no Cloudinary SDK on the classpath.

### Status codes

`200` ok · `201` created · `202` accepted (forgot-password) · `204` no content · `400` validation / unknown sort ·
`401` **no, invalid or expired access token** (the client should refresh) · `403` signed in but the role is not
enough (and bad credentials, deliberately) · `404` unknown id/URL or disabled module · `409` conflict · `429`
rate limited. `401` and `403` now carry distinct bodies, so a client can tell "refresh me" from "you may not".

---

## Caching

Six caches, all in `com.app.meridian.cache.CacheNames`. Only small reference data and derived values are
cached — never result sheets, scores or student lists.

| Cache | TTL | Populated by | Invalidated by |
| --- | --- | --- | --- |
| `schoolSettings` | 30m | `GetSchoolSettings.get()` | any settings write (`update`, `updateModules`, `setLogo`) |
| `activeTerm` | 15m | `GetActiveTerm.get()` | `CreateTerm` / `UpdateTerm` / `DeleteTerm` |
| `gradeScaleByTotal` | 1h | `GradeScaleLookup.forTotal(total)` | grade-scale create/update/delete |
| `announcementFeed` | 2m | `GetAnnouncementFeed.get(role)` | announcement create/update/delete |
| `classTimetable` | 5m | `GetClassTimetable.get(classId, termId)` | slot create/update/delete |
| `termReportsByStudent` | 10m | `LoadStudentReports.load(studentId)` | report compute, remark edit |

- **Providers** — `auto` (default: Redis when the probe reaches it, else Caffeine), or forced `redis` /
  `memory` via `meridian.cache.provider`. Both honour the same cache names and TTLs.
  Redis values are JSON with a `meridian:` key prefix, so `redis-cli keys 'meridian:*'` is readable.
- **Fail-open** — `CacheErrorHandlerConfig` logs and continues; a Redis outage produces slower responses,
  not failed ones.
- **Eviction is wired to the write path**, mostly through `@CacheEvict` on the generated create/update/delete
  services (declared per entity in the codegen spec as `cache_evict=[...]`), so a stale entry cannot outlive
  the mutation that invalidated it. `CacheBehaviourTest` asserts exactly that.
- **Why a separate loader bean** — `GetMyReports` resolves "me" and then calls `LoadStudentReports`; a
  `@Cacheable` method invoked from inside its own class would bypass the proxy and never cache.

## Rate limiting

A fixed-window counter per client, in `com.app.meridian.ratelimit`.

- **Key** — the signed-in account (`user:<id>`), otherwise the caller's IP, honouring `X-Forwarded-For`.
- **Budgets** — `240`/min for ordinary calls, `60`/min for the four credential endpoints
  (`login`, `refresh`, `forgot-password`, `reset-password`) so password guessing
  is expensive. Both configurable, and `meridian.ratelimit.enabled=false` turns the limiter off.
- **Headers** — every API response carries `X-RateLimit-Limit` and `X-RateLimit-Remaining`; a rejection is
  `429` with `Retry-After` seconds and the usual error body.
- **Providers** — `auto` (default), `memory` (per instance) or `redis` (`INCR` + window TTL, shared across
  instances) via `meridian.ratelimit.backend`. If Redis throws, the request is allowed (fail-open) and a
  warning is logged.

```bash
for i in $(seq 1 25); do curl -s -o /dev/null -w '%{http_code} ' \
  -X POST localhost:8080/api/meridian/auth/login \
  -H 'Content-Type: application/json' -d '{"identifier":"x","password":"y"}'; done
# 403 … 429 429 …
```

## Configuration

```yaml
meridian:
  jwt:
    secret: ...            # 64+ chars, HS512
    expiration-minutes: 30            # access token
    refresh-expiration-minutes: 20160 # refresh token (14 days)
  timezone: Africa/Lagos    # "today" for attendance, whatever zone the JVM runs in
  auth:
    expose-reset-token: false         # true in dev: also returns resetToken + resetLink in the body
    reset-link-base: http://localhost:3000/reset-password   # the frontend page the mail links to
    mail-from: no-reply@meridian.local
# spring.mail.host: smtp.example.com   # set it and ResetMailer starts sending instead of logging
  cache:
    provider: auto         # auto | redis | memory
    default-ttl: 10m
    key-prefix: "meridian:"
    ttls: { gradeScaleByTotal: 1h, schoolSettings: 30m, activeTerm: 15m,
            announcementFeed: 2m, classTimetable: 5m, termReportsByStudent: 10m }
  ratelimit:
    enabled: true
    requests-per-minute: 240
    auth-requests-per-minute: 60
    window: 1m
    backend: auto          # auto | redis | memory
```

---

## Tests

```bash
mvn -B test        # 25 tests, on JDK 25
```

- `ResultsWorkflowTest` — sheet creation, roster, marks, grade lookup, submit/approve, student visibility,
  module gate, bad credentials (MockMvc, 3 tests).
- `CacheBehaviourTest` — reads through the settings and grade-scale caches, writes through the services, and
  proves the stale entry is gone (2 tests).
- `RateLimitTest` — three bad logins pass, the fourth is `429` with `Retry-After` (2 tests).
- `AuthFlowTest` — both tokens from login, rotation, replayed-token revocation, logout, the whole
  forgot → reset cycle including single use and session revocation (6 tests).
- `SubjectCodeTest` — generated / supplied / blank / non-colliding subject codes (4 tests).
- `AttendanceRegisterTest` — the register loads from just a class id, marking needs no term or date, the echo
  matches the active term and today, re-marking corrects instead of duplicating, and a date outside the
  session is `400` (3 tests).
- `ImageUploadTest` — a 2000px photo is downscaled to 1200 and stored, the URL lands on the account, the
  queued form completes on the worker, the logo is admin-only, and bad input never reaches a worker (5 tests).

The suite passes with and without a Redis server running: with one, the cache and limiter exercise the
Redis path; without, the same assertions run against the in-memory fallback. `RateLimitTest` clears the
`ratelimit:*` keys first so a leftover counter cannot make it flaky.

The forked test JVM is capped at `-Xmx640m` in the pom; running the suite *and* the packaged app on a small
box at the same time can get the verifier OOM-killed — run them one after the other.

### End-to-end walk

```bash
BASE=http://localhost:8080 ./scripts/smoke-test.sh      # 44 checks, idempotent
```

It signs in three roles, walks the results workflow, checks the 403/404/409 gates, PDF + CSV downloads, the
new list endpoints, paging/sorting/`q` aliases, the `400` on an unknown sort key, and the rate-limit headers.

---

## Toolchain notes (Java 25)

| Item | What it needs | Why |
| --- | --- | --- |
| Spring Boot | **3.5.x or newer** | 3.5 is the first line documented for Java 25 (3.3/3.4 stop at 23/24) |
| `maven.compiler.release` | 25 | class files come out as major version 69 |
| Lombok | **≥ 1.18.40** | earlier versions crash on JDK 25; Boot 3.5.16 manages 1.18.46 |
| MapStruct | 1.6.3 | matches the Lombok/JDK 25 combination |
| Annotation processors | declared in `annotationProcessorPaths` | **since JDK 23 javac ignores processors found on the classpath** — Lombok and MapStruct will not run unless listed, and the build then fails on a thousand missing getters |

`spring-boot-starter-data-redis` came with the same upgrade to Lettuce 6.7 / Spring Data Redis 3.5; the
cache and counter keys are unchanged.

## Troubleshooting

### `import jakarta.mail.internet.MimeMessage cannot be resolved`

`ResetMailer` is the only file that touches `jakarta.mail`, and it needs
`spring-boot-starter-mail` on the classpath. It is already in this `pom.xml`:

```xml
<dependency>
  <groupId>org.springframework.boot</groupId>
  <artifactId>spring-boot-starter-mail</artifactId>
</dependency>
```

which resolves to:

```
org.springframework.boot:spring-boot-starter-mail:3.5.16
\- org.eclipse.angus:jakarta.mail:2.0.5            <- this jar carries jakarta.mail.*
   +- jakarta.activation:jakarta.activation-api:2.1.4
   \- org.eclipse.angus:angus-activation:2.0.3     (runtime)
```

Gradle: `implementation 'org.springframework.boot:spring-boot-starter-mail'`.

So when the squiggle shows up anyway, it is one of these three:

1. **The file was copied into another project.** `ResetMailer` came out of this repo; a project without
   the dependency above cannot compile it. Add the dependency, or drop the class and the
   `POST /auth/forgot-password` mail (leave `expose-reset-token: true` and the token still comes back in
   the body — the flow works, it just is not mailed).
2. **The IDE has not reloaded Maven.** Check with the compiler, which does not lie:
   `mvn -q -DskipTests compile`. If that passes, the pom is fine and only the language server is stale:
   - IntelliJ — Maven tool window → *Reload All Maven Projects* (⟳)
   - VS Code — `Java: Clean Java Language Server Workspace`, then reopen; or the Maven panel's refresh
   - Eclipse — right-click the project → *Maven* → *Update Project* (Alt+F5), tick *Force update*
3. **Wrong mail artifact.** `javax.mail:mail:1.4.7` or `javax.mail:javax.mail-api` are the pre-Jakarta
   names and compile nothing here. `jakarta.mail:jakarta.mail-api` alone resolves the imports but has no
   SMTP implementation, so sending fails at runtime — use the starter, which brings both.

## Code generation

`codegen/spec.py` is the single source of truth (entities, fields, relations, enum ownership, repo methods,
cache invalidations) and `codegen/gen.py` renders the CRUD shell, mappers, DTOs, criteria and search
services. Change the spec, run `python3 gen.py`, then `mvn compile`. Hand-written endpoints (results
workflow, portals, timetable, attendance, fees, leave, tickets, settings) are edited directly.

## Endpoint map

**AcademicSession**

- `GET   ` `/api/meridian/sessions`
- `POST  ` `/api/meridian/sessions`
- `DELETE` `/api/meridian/sessions/{id}`
- `GET   ` `/api/meridian/sessions/{id}`
- `PUT   ` `/api/meridian/sessions/{id}`

**Activity**

- `GET   ` `/api/meridian/activity/recent`

**Announcement**

- `GET   ` `/api/meridian/announcements`
- `POST  ` `/api/meridian/announcements`
- `DELETE` `/api/meridian/announcements/{id}`
- `GET   ` `/api/meridian/announcements/{id}`
- `PUT   ` `/api/meridian/announcements/{id}`

**AnnouncementFeed**

- `GET   ` `/api/meridian/announcements/feed`

**Attendance**

- `GET   ` `/api/meridian/attendance`
- `GET   ` `/api/meridian/attendance/today`
- `POST  ` `/api/meridian/attendance`
- `GET   ` `/api/meridian/attendance/summary`

**Media**

- `GET   ` `/api/meridian/uploads/images/{jobId}`
- `POST  ` `/api/meridian/uploads/images`
- `POST  ` `/api/meridian/uploads/images/sync`

**AuditLog**

- `GET   ` `/api/meridian/audit-logs`

**Auth**

- `POST  ` `/api/meridian/auth/forgot-password`
- `POST  ` `/api/meridian/auth/login`
- `POST  ` `/api/meridian/auth/refresh`
- `POST  ` `/api/meridian/auth/logout`
- `GET   ` `/api/meridian/auth/me`
- `POST  ` `/api/meridian/auth/reset-password`

**ClassRoom**

- `GET   ` `/api/meridian/classes`
- `POST  ` `/api/meridian/classes`
- `DELETE` `/api/meridian/classes/{id}`
- `GET   ` `/api/meridian/classes/{id}`
- `PUT   ` `/api/meridian/classes/{id}`

**Department**

- `GET   ` `/api/meridian/departments`
- `POST  ` `/api/meridian/departments`
- `DELETE` `/api/meridian/departments/{id}`
- `GET   ` `/api/meridian/departments/{id}`
- `PUT   ` `/api/meridian/departments/{id}`

**Enrollment**

- `GET   ` `/api/meridian/enrollments`
- `POST  ` `/api/meridian/enrollments`
- `POST  ` `/api/meridian/enrollments/promote`

**Fee**

- `GET   ` `/api/meridian/fees/payments`
- `POST  ` `/api/meridian/fees/payments`
- `GET   ` `/api/meridian/fees/students/{studentId}`
- `GET   ` `/api/meridian/fees/summary`

**GradeScale**

- `GET   ` `/api/meridian/grading-scale`
- `POST  ` `/api/meridian/grading-scale`
- `DELETE` `/api/meridian/grading-scale/{id}`
- `GET   ` `/api/meridian/grading-scale/{id}`
- `PUT   ` `/api/meridian/grading-scale/{id}`

**Leave**

- `GET   ` `/api/meridian/leave`
- `POST  ` `/api/meridian/leave`
- `PATCH ` `/api/meridian/leave/{id}/decide`
- `GET   ` `/api/meridian/staff/on-leave`

**ResultSheet**

- `GET   ` `/api/meridian/result-sheets`
- `POST  ` `/api/meridian/result-sheets`
- `POST  ` `/api/meridian/result-sheets/bulk-approve`
- `GET   ` `/api/meridian/result-sheets/{id}`
- `PATCH ` `/api/meridian/result-sheets/{id}/approve`
- `GET   ` `/api/meridian/result-sheets/{id}/export`
- `PATCH ` `/api/meridian/result-sheets/{id}/reject`
- `GET   ` `/api/meridian/result-sheets/{id}/scores`
- `POST  ` `/api/meridian/result-sheets/{id}/scores/upload`
- `PUT   ` `/api/meridian/result-sheets/{id}/scores/{studentId}`
- `POST  ` `/api/meridian/result-sheets/{id}/submit`

**SchoolSettings**

- `GET   ` `/api/meridian/settings`
- `PUT   ` `/api/meridian/settings`
- `PUT   ` `/api/meridian/settings/academic`
- `POST  ` `/api/meridian/settings/logo`
- `PUT   ` `/api/meridian/settings/modules`

**Score**

- `GET   ` `/api/meridian/scores`

**Staff**

- `GET   ` `/api/meridian/staff`
- `POST  ` `/api/meridian/staff`
- `DELETE` `/api/meridian/staff/{id}`
- `GET   ` `/api/meridian/staff/{id}`
- `PUT   ` `/api/meridian/staff/{id}`

**Student**

- `GET   ` `/api/meridian/students`
- `POST  ` `/api/meridian/students`
- `DELETE` `/api/meridian/students/{id}`
- `GET   ` `/api/meridian/students/{id}`
- `PUT   ` `/api/meridian/students/{id}`

**StudentPortal**

- `GET   ` `/api/meridian/students/me`
- `GET   ` `/api/meridian/students/me/attendance/summary`
- `GET   ` `/api/meridian/students/me/enrollments`
- `GET   ` `/api/meridian/students/me/fees`
- `GET   ` `/api/meridian/students/me/report-card.pdf`
- `GET   ` `/api/meridian/students/me/reports`
- `GET   ` `/api/meridian/students/me/results`
- `GET   ` `/api/meridian/students/me/results/history`
- `GET   ` `/api/meridian/students/me/results/subject/{subjectId}`
- `GET   ` `/api/meridian/students/{studentId}/results/history`

**Subject**

- `GET   ` `/api/meridian/subjects`
- `POST  ` `/api/meridian/subjects`
- `DELETE` `/api/meridian/subjects/{id}`
- `GET   ` `/api/meridian/subjects/{id}`
- `PUT   ` `/api/meridian/subjects/{id}`

**SupportTicket**

- `GET   ` `/api/meridian/support`
- `POST  ` `/api/meridian/support`
- `DELETE` `/api/meridian/support/{id}`
- `GET   ` `/api/meridian/support/{id}`
- `PUT   ` `/api/meridian/support/{id}`

**TeacherPortal**

- `GET   ` `/api/meridian/teachers/me/result-sheets`
- `GET   ` `/api/meridian/teachers/me/students`
- `GET   ` `/api/meridian/teachers/me/subjects`

**TeachingAssignment**

- `GET   ` `/api/meridian/assignments`
- `POST  ` `/api/meridian/assignments`
- `DELETE` `/api/meridian/assignments/{id}`
- `GET   ` `/api/meridian/assignments/{id}`
- `PUT   ` `/api/meridian/assignments/{id}`

**Term**

- `GET   ` `/api/meridian/terms`
- `POST  ` `/api/meridian/terms`
- `DELETE` `/api/meridian/terms/{id}`
- `GET   ` `/api/meridian/terms/{id}`
- `PUT   ` `/api/meridian/terms/{id}`

**TermReport**

- `GET   ` `/api/meridian/term-reports`
- `PUT   ` `/api/meridian/term-reports/{id}/remark`

**Timetable**

- `GET   ` `/api/meridian/classes/{classId}/timetable`
- `GET   ` `/api/meridian/timetable`
- `POST  ` `/api/meridian/timetable`
- `GET   ` `/api/meridian/timetable/me`
- `GET   ` `/api/meridian/timetable/me/today`
- `GET   ` `/api/meridian/timetable/me/week`
- `DELETE` `/api/meridian/timetable/{id}`
- `PUT   ` `/api/meridian/timetable/{id}`

**User**

- `GET   ` `/api/meridian/users`
- `POST  ` `/api/meridian/users`
- `GET   ` `/api/meridian/users/{id}`
- `PUT   ` `/api/meridian/users/{id}`
- `PATCH ` `/api/meridian/users/{id}/status`
