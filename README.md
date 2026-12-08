# Doctor Pointera

<img src="client/public/logo.png" alt="Doctor Pointera logo" width="120" />

**Live demo: https://doctor-pointera.vercel.app**: on the login page, click *Log in as patient* or
*Log in as doctor*. Demo data resets when the server goes idle.

Online booking of doctor appointments. Patients search doctors by specialty and city, see each doctor's
**real free time slots** and book one; doctors publish their weekly hours and confirm, complete or decline
visits.

**AI booking assistant**: patients can also just *describe* what they need, in English, French, Arabic or
Tunisian Derja ("weldi s5oun, fi Sousse, lundi sbe7"). The assistant picks the right specialty, finds real free
slots and pre-fills the booking; the patient confirms with one click.

Mini-project for *Intégration des SI* (3 BIS, 2025-2026). **Architectural model: Client/Server (3-tier)**: a
React client, a layered Spring Boot REST server and a MySQL data server.

- Architecture, UML diagrams, REST API: [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md)
- UML model (StarUML): [`docs/uml/DoctorPointera.mdj`](docs/uml/DoctorPointera.mdj): use case, 2 class, 3 sequence, state machine and deployment diagrams
- Security review and every fix applied: [`docs/SECURITY.md`](docs/SECURITY.md)
- How the project follows the course and the mini-project guide: [`docs/COURSE_ALIGNMENT.md`](docs/COURSE_ALIGNMENT.md)

## Technologies

| Tier | Technology |
|---|---|
| Client | React 18, React Router 7, Axios, Vite 7 |
| Server | Java 17, Spring Boot 3.5 (Web, Data JPA, Security, Validation), JJWT 0.13 |
| AI | Google Gemini (`gemini-3.1-flash-lite`) through its OpenAI-compatible API, Java `HttpClient` |
| Database | MySQL 8 (production), H2 in-memory (demo profile and tests) |
| Tests | JUnit 5, Spring Boot Test, MockMvc, Mockito (33 tests) |
| Tools | Maven Wrapper, npm, Docker Compose (optional, for MySQL) |

## Project structure

```
doctor-pointera/
├── client/                    React single-page application (the client)
│   └── src/
│       ├── api/axios.js       the only place that talks to the server
│       ├── context/           authentication state and route guards
│       ├── components/        Navbar, Modal, StatusBadge, ...
│       ├── pages/             Home, Login, Register, DoctorSearch, dashboards, ProfileSetup
│       └── lib/dates.js       local-date helpers
├── server/                    Spring Boot REST API (the server)
│   └── src/main/java/com/doctorpointera/
│       ├── controller/        REST endpoints
│       ├── service/           business rules
│       ├── repository/        data access (Spring Data JPA)
│       ├── model/             JPA entities
│       ├── dto/               request / response objects
│       ├── ai/                natural-language booking assistant (LLM provider, pipeline, rate limit)
│       ├── security/          JWT, cookie, filter, rate limiting, security config
│       ├── exception/         uniform error handling
│       └── config/            settings, demo data
├── docs/                      architecture (UML) and security documentation
└── docker-compose.yml         optional local MySQL
```

## Run it

Requirements: **JDK 17 or newer** and **Node.js 20.19+ or 22.12+**. Maven is not needed (the wrapper downloads it).

### Option A: demo mode (no database to install)

Uses an in-memory database and loads sample doctors. Data resets on every restart.

```bash
# terminal 1: server on http://localhost:8081
cd server
./mvnw spring-boot:run -Dspring-boot.run.profiles=demo        # Windows: mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=demo"

# terminal 2: client on http://localhost:3000
cd client
npm install
npm run dev
```

Demo accounts (password `Demo1234`):

| Role | Email |
|---|---|
| Patient | `patient@demo.tn` |
| Doctor | `dr.trabelsi@demo.tn`, `dr.gharbi@demo.tn`, `dr.mansour@demo.tn` |

### Turning on the AI assistant

Create `server/.env` (it is git-ignored) with a Google AI Studio key from https://aistudio.google.com/apikey:

```
AI_API_KEY=your-key
```

Restart the server. Without a key, the assistant page says it is switched off and everything else works.

### Option B: with MySQL

1. Copy `.env.example` to `.env` and fill in the values.
2. Start MySQL: `docker compose up -d` (or use XAMPP/WAMP MySQL on port 3306).
3. Start the server with the environment variables set:

```powershell
# PowerShell
$env:DB_PASSWORD="your-db-password"; $env:JWT_SECRET="a-long-random-secret-of-at-least-32-characters"
cd server; .\mvnw.cmd spring-boot:run
```

The database `doctor_pointera` and its tables are created automatically.

| Variable | Default | Purpose |
|---|---|---|
| `DB_URL` | `jdbc:mysql://localhost:3306/doctor_pointera?...` | JDBC URL |
| `DB_USERNAME` / `DB_PASSWORD` | `root` / empty | Database credentials |
| `JWT_SECRET` | random at each start | Token signing key, **set it** (≥ 32 chars) |
| `JWT_EXPIRATION` | `2h` | Session length |
| `COOKIE_SECURE` | `false` | Set `true` behind HTTPS |
| `CORS_ORIGINS` | `http://localhost:3000` | Allowed browser origins |
| `PORT` | `8081` | Server port |
| `AI_API_KEY` | empty (assistant off) | Gemini (or any OpenAI-compatible) API key |
| `AI_MODEL` / `AI_FALLBACK_MODEL` | `gemini-3.1-flash-lite` / `gemini-3.5-flash-lite` | Models used |
| `AI_BASE_URL` | Gemini OpenAI-compatible endpoint | Switch to Groq/OpenAI by changing it |

### Deployment (Vercel)

One Vercel project runs both tiers with [Vercel Services](https://vercel.com/docs/services) (Beta), configured in `vercel.json`:
the `client` is built as a Vite static site and the `server` is built from `server/Dockerfile` as a container.
`/api/*` goes to the Spring Boot container, everything else to the React app, so the browser sees one origin and
the SameSite=Strict cookie works unchanged.

Production environment variables: `SPRING_PROFILES_ACTIVE=demo`, `JWT_SECRET`, `COOKIE_SECURE=true`, `PORT=8080`,
`CORS_ORIGINS=https://doctor-pointera.vercel.app`, `SERVER_FORWARD_HEADERS_STRATEGY=framework`, `AI_API_KEY`.

### Tests

```bash
cd server
./mvnw test
```

### Production build of the client

```bash
cd client
npm run build      # outputs client/dist
npm run preview    # serves dist with strict security headers on :3000
```

## Features

**Visitor**: search doctors, see free slots, create an account.

**Patient**: book a free slot with a reason for the visit, see upcoming and past appointments, cancel,
read the doctor's visit summary.

**Doctor**: profile (specialty, clinic, fee, visit length, bio), weekly hours with several ranges per day,
daily schedule with patient contact details, confirm or decline requests, mark visits done with notes.

**Booking rules enforced by the server**: only inside the doctor's hours, only aligned slots, never in the
past, at most 90 days ahead, no double booking (row lock), a patient cannot hold two overlapping
appointments, status follows PENDING → CONFIRMED → COMPLETED (or CANCELLED).
