# CampusBook

A campus room booking system where a request has to pass two people before it becomes a reservation: the student's mentor approves it, then an admin confirms it.

Built with Spring Boot 3.3, Spring Security + JWT, Spring Data JPA, H2, and a vanilla HTML/CSS/JS frontend served as static files. No build step on the frontend, no external database — clone and run.

---

## Run it

```bash
git clone https://github.com/<you>/campusbook.git
cd campusbook
mvn spring-boot:run
```

Then open **http://localhost:8080**.

Requires JDK 17+ and Maven 3.8+. The database is in-memory, so every restart gives you a clean, freshly seeded system.

### Seeded accounts

| Username  | Password     | Role    | Who              |
|-----------|--------------|---------|------------------|
| `admin`   | `admin123`   | ADMIN   | Dr. Meera Kulkarni |
| `mentor`  | `mentor123`  | MENTOR  | Prof. Sanjay Deshpande |
| `radhika` | `student123` | STUDENT | Radhika Wankhede |
| `arjun`   | `student123` | STUDENT | Arjun Nair |

To watch the whole workflow: sign in as `radhika`, book a room, sign in as `mentor` to approve it, then as `admin` to confirm it. Each step drops notifications in the right inboxes.

The H2 console is at `/h2-console` (JDBC URL `jdbc:h2:mem:campusbook`, user `sa`, empty password).

---

## The workflow

```
  Student submits          Mentor decides           Admin decides
        │                        │                        │
        ▼                        ▼                        ▼
  mentorStatus=PENDING  →  mentorStatus=APPROVED  →  adminStatus=APPROVED
  adminStatus =PENDING     adminStatus =PENDING     ═══════════════════
        │                        │                       CONFIRMED
        │                        │
        └─ REJECTED ────────────-┴─ REJECTED  →  stops here
```

### Why two status fields instead of one

`Booking` carries `mentorStatus` and `adminStatus` as separate `ApprovalStatus` columns, each with its own remark, decider, and timestamp. A single `status` enum would collapse two independent decisions into one column and lose the audit trail — you could no longer tell *who* rejected a request or read the mentor's note on something the admin later declined.

Clients don't have to reason about the pair. `Booking.getStatus()` folds them into a derived `BookingStatus` (`AWAITING_MENTOR`, `AWAITING_ADMIN`, `CONFIRMED`, `REJECTED`, `CANCELLED`) that ships in every response.

### Guarded transitions

`BookingService` enforces the rules the URL layer can't express:

- A decision field only moves out of `PENDING` — approving twice is a `400`, not a silent overwrite.
- `adminDecision` refuses outright if `mentorStatus != APPROVED`. The admin gate cannot open before the mentor gate.
- A mentor can only decide requests from students they mentor; a student can only withdraw their own.
- Withdrawing sets both fields to `CANCELLED`, which shuts every later transition.

---

## The conflict engine

Two layers run in order, because they answer different questions. Both live in `ConflictDetectionService`.

**Layer 1 — confirmed bookings (JPQL range overlap).** A database query against `Booking`:

```java
AND b.mentorStatus = APPROVED
AND b.adminStatus  = APPROVED
AND b.startTime < :endTime
AND b.endTime   > :startTime
```

Half-open intervals, so 10:00–11:00 and 11:00–12:00 don't clash. Only *fully confirmed* bookings block a room — a request still sitting with a mentor holds no reservation, which is what keeps the queue from deadlocking itself. Narrowed by an index on `(room_id, bookingDate)`.

**Layer 2 — the weekly timetable (in memory).** Recurring classes are a small, static set keyed by weekday rather than date, so the slots for one room on one weekday are pulled and compared in Java. That avoids date arithmetic in SQL and lets the clashing course name come back with the answer: *"B-102 has a scheduled class (Deep Learning Lab) 14:00-17:00 on Monday"*.

Either layer alone leaves a hole. Layer 1 alone would let someone book a room that's timetabled for a lecture. Layer 2 alone would let two students book the same free evening.

The engine runs **twice**: at submission, and again when an admin confirms — because something else may have been confirmed for that room while the request sat in the queue.

`GET /api/bookings/availability` runs the whole engine without writing anything, and returns the reasons.

---

## Security

Stateless JWT (HS256, 24h). `POST /api/auth/login` and `/register` return a token; every other endpoint expects `Authorization: Bearer <token>`.

```
JwtAuthFilter → reads the header, validates, populates SecurityContext
SecurityConfig → coarse gate: which role may hit which URL
@PreAuthorize   → the same rule stated at the method, so it survives a URL refactor
Service layer   → ownership rules a URL can't express ("your own booking")
```

RBAC in short: students submit and withdraw; mentors review their own students' requests; admins confirm, manage rooms and the timetable, and see everything.

The dev signing key in `application.yml` is a placeholder. Override it in any real deployment:

```bash
export CAMPUSBOOK_JWT_SECRET="a-long-random-string-at-least-32-bytes"
```

---

## API

37 endpoints across four controllers. All paths are prefixed `/api`.

### AuthController — `/api/auth`

| Method | Path | Role | Does |
|---|---|---|---|
| POST | `/register` | public | Create an account, get a token |
| POST | `/login` | public | Exchange credentials for a token |
| GET | `/me` | any | Who this token belongs to |
| GET | `/mentors` | any | Mentor list for the sign-up form |
| GET | `/users` | ADMIN | Full directory |
| POST | `/refresh` | any | Fresh token for the current session |
| POST | `/logout` | any | Client-side token discard |

### RoomController — `/api/rooms`

| Method | Path | Role | Does |
|---|---|---|---|
| GET | `/` | any | Bookable rooms |
| GET | `/all` | ADMIN | Includes retired rooms |
| GET | `/{id}` | any | One room |
| GET | `/search?building=&minCapacity=` | any | Filter rooms |
| GET | `/{id}/timetable` | any | Recurring classes for a room |
| POST | `/` | ADMIN | Add a room |
| PUT | `/{id}` | ADMIN | Edit a room |
| DELETE | `/{id}` | ADMIN | Retire a room (soft — past bookings still point at it) |
| POST | `/{id}/timetable` | ADMIN | Add a recurring class |
| DELETE | `/timetable/{slotId}` | ADMIN | Remove a recurring class |

### BookingController — `/api/bookings`

| Method | Path | Role | Does |
|---|---|---|---|
| POST | `/` | STUDENT | Submit a request (runs the conflict engine) |
| GET | `/mine` | STUDENT | Your own requests |
| GET | `/{id}` | any | One booking, if it's yours to see |
| POST | `/{id}/cancel` | STUDENT | Withdraw your request |
| GET | `/pending/mentor` | MENTOR | Your review queue |
| GET | `/mentor/history` | MENTOR | Everything you've seen |
| PUT | `/{id}/mentor-decision` | MENTOR | Gate one |
| GET | `/pending/admin` | ADMIN | Mentor-approved, awaiting confirmation |
| PUT | `/{id}/admin-decision` | ADMIN | Gate two (re-runs the conflict engine) |
| GET | `/` | MENTOR, ADMIN | Every request |
| GET | `/calendar?date=` | any | Confirmed bookings for one day |
| GET | `/availability?roomId=&date=&startTime=&endTime=` | any | Dry-run the conflict engine |
| GET | `/stats` | ADMIN | Counts by workflow stage |

### NotificationController — `/api/notifications`

| Method | Path | Role | Does |
|---|---|---|---|
| GET | `/` | any | Your inbox, newest first |
| GET | `/unread` | any | Unopened only |
| GET | `/count` | any | The number for the bell badge |
| PUT | `/{id}/read` | any | Mark one read |
| PUT | `/read-all` | any | Mark the inbox read |
| DELETE | `/{id}` | any | Remove one message |
| DELETE | `/` | any | Empty the inbox |

### Try it with curl

```bash
TOKEN=$(curl -s -X POST localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"radhika","password":"student123"}' | jq -r .token)

# Ask the conflict engine about a room that has a class in that window
curl -s -G localhost:8080/api/bookings/availability \
  -H "Authorization: Bearer $TOKEN" \
  -d roomId=4 -d date=2026-07-20 -d startTime=15:00 -d endTime=16:00 | jq
# → {"available": false, "conflicts": ["B-102 has a scheduled class (Deep Learning Lab) 14:00-17:00 on Monday"]}
```

---

## Notifications

`NotificationService` is called by `BookingService` at every stage, so the wording lives in one place instead of scattered across controllers.

| Stage | Student | Mentor | Admins |
|---|---|---|---|
| Submitted | receipt | to-do | — |
| Mentor approved | progress update | — | to-do |
| Mentor declined | reason | — | — |
| Admin confirmed | confirmation | outcome | — |
| Admin declined | reason | outcome | — |
| Withdrawn | — | stand down | stand down |

---

## Seed data

`DataSeeder` (a `CommandLineRunner`) populates the database on startup so the app is explorable the moment it boots: **4 users, 8 rooms, 9 timetable slots, 6 bookings**, plus the notification trail each booking would have earned.

The six bookings deliberately cover every state — 2 confirmed, 1 awaiting admin, 2 awaiting mentor, 1 declined by the mentor — so every queue in the UI has something in it on first load. They're written through the repositories rather than `BookingService`, which keeps fixture data from touching the conflict engine or the guards.

---

## Layout

```
src/main/java/com/campusbook/
├── config/       SecurityConfig, DataSeeder
├── security/     JwtService, JwtAuthFilter, JwtAuthEntryPoint, CustomUserDetailsService
├── model/        User, Room, Booking, TimetableSlot, Notification + enums
├── repository/   5 Spring Data interfaces (the overlap query lives in BookingRepository)
├── service/      AuthService, BookingService, ConflictDetectionService, RoomService, NotificationService
├── controller/   AuthController, RoomController, BookingController, NotificationController
├── dto/          request/response records, grouped per controller
└── exception/    ApiException + GlobalExceptionHandler

src/main/resources/
├── application.yml
└── static/       index.html, css/styles.css, js/api.js, js/app.js
```

Controllers do HTTP and nothing else. Business rules live in services. Entities never cross the wire — every response is a DTO record.

---

## Frontend

Vanilla HTML5, CSS, and JavaScript served straight out of `static/`. No framework, no bundler, no `node_modules`.

The interface is organised around the thing that makes this system what it is: the **gate meter** on every booking card — two cells, `MENTOR` and `ADMIN`, filling in as a request passes each approval. It's a direct read of the two status fields rather than a decoration on top of them.

The nav is role-aware; a student never sees an approval queue, and an admin never sees the booking form.

---

## Possible next steps

- Email or push alongside the in-app notifications
- Recurring bookings (weekly for a semester)
- An optimistic lock on `Booking` so two admins can't confirm clashing requests in the same millisecond
- Postgres via a `prod` profile, replacing `create-drop`
- Integration tests for the conflict engine's edge cases (back-to-back windows, exact-boundary overlaps)

---

## License

MIT
