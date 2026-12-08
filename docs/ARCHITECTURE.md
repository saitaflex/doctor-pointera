# Doctor Pointera: architecture

**Model chosen: Client/Server, 3-tier** (client workstation, application server, data server), with a layered (MVC-style) server.
The link with the course concepts (middleware, connector, adapter, REST, assessment criteria) is in [`COURSE_ALIGNMENT.md`](COURSE_ALIGNMENT.md).
The **client** is a React single-page application running in the browser. The **server** is a
Spring Boot REST API that owns all business rules and the database. The two communicate only through
HTTP + JSON. The client never touches the database, and every rule (who can book, which slots are free,
who can confirm) is enforced again on the server.

| Concern | Client (React + Vite) | Server (Spring Boot 3.5, Java 17) |
|---|---|---|
| Role | Presentation, navigation, form checks for user comfort | Business logic, security, persistence |
| State | Current user and screen state | MySQL database (H2 in demo/test) |
| Security | Never sees the token (HttpOnly cookie) | Authentication (JWT), authorisation (roles + ownership), validation |
| Talks to | `/api/**` over HTTP/JSON | MySQL over JDBC (JPA/Hibernate) |

All diagrams below are written in Mermaid. They render on GitHub, in VS Code (Markdown Preview Mermaid
extension) and at https://mermaid.live, where you can export them to PNG for the presentation.

---

## 1. Deployment / component diagram

```mermaid
flowchart LR
    subgraph Browser["Client tier: web browser"]
        UI["React SPA<br/>pages, components"]
        AX["API layer<br/>axios.js"]
        UI --> AX
    end

    subgraph Server["Application tier: Spring Boot (port 8081)"]
        F["Security filter chain<br/>JwtAuthFilter, CORS, headers"]
        C["Controllers<br/>Auth, Doctor, Appointment"]
        S["Services<br/>business rules"]
        R["Repositories<br/>Spring Data JPA"]
        F --> C --> S --> R
    end

    DB[("Data tier<br/>MySQL 8")]
    LLM["External service<br/>Google Gemini API<br/>(OpenAI-compatible)"]

    AX -- "HTTPS, JSON<br/>cookie dp_token (HttpOnly)" --> F
    R -- "JDBC / SQL" --> DB
    S -- "HTTPS, API key stays on the server" --> LLM
```

## 2. Server layers (MVC on the server side)

```mermaid
flowchart TB
    subgraph Controller["Controller layer (REST endpoints, input validation)"]
        AC[AuthController]
        DC[DoctorController]
        PC[AppointmentController]
    end
    subgraph Service["Service layer (business rules, transactions)"]
        AS[AuthService]
        DS[DoctorService]
        PS[AppointmentService]
    end
    subgraph Repository["Repository layer (data access)"]
        UR[UserRepository]
        DR[DoctorProfileRepository]
        AR[DoctorAvailabilityRepository]
        PR[AppointmentRepository]
    end
    subgraph Model["Model (JPA entities)"]
        U[User]
        D[DoctorProfile]
        W[DoctorAvailability]
        A[Appointment]
    end
    AC --> AS
    DC --> DS
    DC --> PS
    PC --> PS
    AS --> UR
    DS --> DR & AR & UR
    PS --> PR & DR & AR & UR
    UR -.-> U
    DR -.-> D
    AR -.-> W
    PR -.-> A
```

The **DTO** package (`RegisterRequest`, `DoctorResponse`, `AppointmentResponse`, …) sits between
controllers and the outside world: entities are never serialised directly, so internal fields such as
`passwordHash` can never leak.

## 3. Use case diagram

```mermaid
flowchart LR
    Visitor(("Visitor"))
    Patient(("Patient"))
    Doctor(("Doctor"))

    subgraph System["Doctor Pointera"]
        UC1([Search doctors by specialty / city])
        UC2([View a doctor's free slots])
        UC3([Register / log in / log out])
        UC4([Book an appointment])
        UC5([View my appointments])
        UC6([Cancel my appointment])
        UC7([Read the doctor's visit notes])
        UC8([Set up profile])
        UC9([Define weekly hours])
        UC10([View daily schedule])
        UC11([Confirm / decline a request])
        UC12([Mark visit done + write notes])
        UC13([Book by describing the need in natural language])
    end

    Visitor --- UC1 & UC2 & UC3
    Patient --- UC1 & UC2 & UC4 & UC5 & UC6 & UC7
    Doctor --- UC8 & UC9 & UC10 & UC11 & UC12
    Patient --- UC13
    UC4 -. "include" .-> UC2
    UC13 -. "include" .-> UC4
```

## 4. Class diagram (domain model)

```mermaid
classDiagram
    class User {
        Long id
        String email
        String passwordHash
        String fullName
        String phone
        Role role
        Instant createdAt
    }
    class Role {
        <<enumeration>>
        PATIENT
        DOCTOR
    }
    class DoctorProfile {
        Long id
        String specialization
        String clinicAddress
        String city
        BigDecimal consultationFee
        String bio
        Integer slotDurationMinutes
    }
    class DoctorAvailability {
        Long id
        DayOfWeek dayOfWeek
        LocalTime startTime
        LocalTime endTime
    }
    class Appointment {
        Long id
        LocalDate appointmentDate
        LocalTime startTime
        LocalTime endTime
        AppointmentStatus status
        String reasonForVisit
        String doctorNotes
        Long version
        Instant createdAt
    }
    class AppointmentStatus {
        <<enumeration>>
        PENDING
        CONFIRMED
        COMPLETED
        CANCELLED
        +canMoveTo(next) boolean
    }

    User "1" -- "0..1" DoctorProfile : has
    DoctorProfile "1" -- "*" DoctorAvailability : works during
    User "1" -- "*" Appointment : books (patient)
    DoctorProfile "1" -- "*" Appointment : receives
    User --> Role
    Appointment --> AppointmentStatus
```

## 5. Appointment state machine

```mermaid
stateDiagram-v2
    [*] --> PENDING : patient books a free slot
    PENDING --> CONFIRMED : doctor confirms
    PENDING --> CANCELLED : patient cancels / doctor declines
    CONFIRMED --> COMPLETED : doctor marks done (after start time)
    CONFIRMED --> CANCELLED : patient or doctor cancels
    COMPLETED --> [*]
    CANCELLED --> [*]
```

## 6. Sequence diagram: log in

```mermaid
sequenceDiagram
    actor U as User
    participant C as React client
    participant F as JwtAuthFilter
    participant AC as AuthController
    participant AS as AuthService
    participant DB as MySQL

    U->>C: email + password
    C->>AC: POST /api/auth/login (JSON)
    AC->>AS: login(request, clientIp)
    AS->>AS: rate-limit check (5 failures / 15 min)
    AS->>DB: find user by email
    AS->>AS: BCrypt verify password
    AS-->>AC: User
    AC-->>C: 200 {user} + Set-Cookie dp_token (HttpOnly, SameSite=Strict)
    Note over C: The token is never readable by JavaScript
    C->>F: GET /api/auth/me (browser sends cookie)
    F->>F: verify JWT signature, issuer, expiry
    F->>DB: load user (current role)
    F->>AC: authenticated request
    AC-->>C: 200 {id, fullName, role}
```

## 7. Sequence diagram: book an appointment

```mermaid
sequenceDiagram
    actor P as Patient
    participant C as React client
    participant DC as DoctorController
    participant PC as AppointmentController
    participant S as AppointmentService
    participant DB as MySQL

    P->>C: choose doctor and day
    C->>DC: GET /api/doctors/{id}/slots?date=
    DC->>S: availableSlots(id, date)
    S->>DB: weekly hours + active appointments
    S-->>C: ["09:00", "09:30", ...]
    P->>C: pick 09:30, confirm
    C->>PC: POST /api/appointments (cookie + X-Requested-With)
    PC->>S: book(patient, request)
    S->>DB: SELECT doctor FOR UPDATE (row lock)
    S->>S: slot still free? patient free at that time? within 90 days?
    alt slot free
        S->>DB: INSERT appointment (PENDING)
        S-->>C: 201 Created {appointment}
    else slot taken meanwhile
        S-->>C: 409 Conflict "This time slot is no longer available"
    end
```

## 8. AI booking assistant (natural-language booking)

The patient writes one sentence, for example *"3andi wja3 fi sadri, nheb rendez-vous ghodwa ba3d el dhohr"*
(Derja: "my chest hurts, I want an appointment tomorrow afternoon"). The assistant picks the specialty,
the day and the time of day, finds real free slots and pre-fills the booking. The patient confirms with one click.

The design is taken from the Astarte project's AI pipeline: **the language model only translates words into
structured data; everything it says is checked against the database; if the AI fails, the feature fails closed**
(no invented answer).

```mermaid
flowchart LR
    U["Patient message<br/>EN / FR / AR / Derja / Arabizi"] --> P
    subgraph Server["BookingAssistantService (server)"]
        P["1. Understand<br/>LLM to JSON intent<br/>specialty, doctor, city,<br/>dates, time of day, reason, urgent"]
        V["2. Validate<br/>only known specialties/cities/doctors,<br/>dates clamped to today..+90 days"]
        G["3. Ground<br/>AppointmentService.availableSlots()<br/>rank, auto-widen if empty"]
        T["4. Answer<br/>reply from templates<br/>(facts from DB only)"]
        P --> V --> G --> T
    end
    T --> C["Proposals shown<br/>'Book this'"]
    C -- "POST /api/appointments<br/>(same checks as manual booking)" --> B[(Appointment)]
```

```mermaid
sequenceDiagram
    actor P as Patient
    participant C as React (AssistantBooking)
    participant A as AssistantController
    participant S as BookingAssistantService
    participant L as Gemini API
    participant AS as AppointmentService
    participant DB as MySQL

    P->>C: "weldi s5oun, fi Sousse, lundi sbe7"
    C->>A: POST /api/assistant/booking {messages}
    A->>S: handle(patient, conversation)
    S->>S: rate limit (20 / 10 min / user)
    S->>DB: list specialties, cities, doctor names
    S->>L: system prompt (catalogue + today) + conversation
    L-->>S: {"specialty":"Pediatrics","city":"Sousse","dateFrom":"2026-12-07","timeOfDay":"morning",...}
    S->>S: validate every field against the catalogue
    S->>AS: availableSlots(doctor, day) for matching doctors
    AS->>DB: weekly hours + active appointments
    S-->>C: reply + understood chips + up to 3 real proposals
    P->>C: Book this
    C->>DB: POST /api/appointments (normal booking path, row lock, all rules)
```

| Component | Role |
|---|---|
| `ai/ChatProvider` | Interface for any LLM (Gemini by default; Groq/OpenAI work unchanged) |
| `ai/OpenAiCompatibleChatProvider` | HTTPS client; retry on busy model, then fallback model; never logs patient text or the key |
| `ai/BookingAssistantService` | Understand, validate, ground, answer |
| `ai/AssistantRateLimiter` | Per-user quota protecting the API key |
| `client/src/pages/AssistantBooking.jsx` | Chat UI, proposals, one-click confirm; the Astarte orb shows idle/thinking/results |

Configuration: `AI_API_KEY` (in `server/.env`, git-ignored), `AI_MODEL` (default `gemini-3.1-flash-lite`,
fastest in our benchmark: 0.6 to 1 s), `AI_FALLBACK_MODEL` (default `gemini-3.5-flash-lite`). Without a key the
assistant is switched off and the rest of the app works normally.

## 9. REST API

| Method | Path | Access | Purpose |
|---|---|---|---|
| POST | `/api/auth/register` | public | Create a PATIENT or DOCTOR account, opens a session |
| POST | `/api/auth/login` | public | Log in (rate limited), sets the session cookie |
| POST | `/api/auth/logout` | public | Clears the session cookie |
| GET | `/api/auth/me` | logged in | Current user |
| GET | `/api/doctors?specialty=&city=` | public | Search doctors |
| GET | `/api/doctors/{id}` | public | One doctor |
| GET | `/api/doctors/{id}/slots?date=YYYY-MM-DD` | public | Free slots that day |
| GET / PUT | `/api/doctors/me/profile` | DOCTOR | Read / save own profile |
| GET / PUT | `/api/doctors/me/availability` | DOCTOR | Read / replace own weekly hours |
| POST | `/api/appointments` | PATIENT | Book a slot |
| GET | `/api/appointments/my` | logged in | My appointments (patient or doctor) |
| GET | `/api/appointments/doctor?date=` | DOCTOR | Daily schedule |
| PUT | `/api/appointments/{id}/status` | owner only | Confirm / complete / cancel |
| GET | `/api/assistant/status` | public | Is the AI assistant switched on? |
| POST | `/api/assistant/booking` | PATIENT | Natural-language request, returns understood intent + real free slots |

Errors always use one JSON shape: `{ "status": 409, "error": "Conflict", "message": "…", "fieldErrors": {…} }`.
