# Doctor Pointera and the *Intégration des SI* course

Module *Intégration des SI*, 3 LBC-BIS, 2025-2026, teacher Yosra Mlouhi.
This page shows how the mini-project follows the guide (*Guide mini-projet*) and which course concepts
(chapters 1 to 3) are applied in the code.

## 1. Purpose of the course and of the mini-project

The course studies how applications, databases and other technical components of an organisation are
connected so they work together (chapter 1). Its objectives include integration concepts, integration
technologies (APIs, middleware, web services), architectures, security and governance (e.g. GDPR), and
practical integration projects.

The mini-project asks each student to apply these ideas by building a working solution on **one**
architectural model (MVC, MVVM, Client/Server, Web Services, WSO2, AOP, WComp, EAI or ESB), in order to:

1. understand and master that model by implementing it in a concrete project;
2. build a functional solution that respects the model's principles;
3. practise the tools and technologies associated with it.

## 2. The guide, step by step

| Guide step | What was done | Where |
|---|---|---|
| 1. Model selection and requirements | **Client/Server, 3-tier**. Requirements per actor (visitor, patient, doctor) and non-functional requirements (security, integrity of shared data, privacy). | §3 below, [`ARCHITECTURE.md`](ARCHITECTURE.md) §3 |
| 2. Architecture design: UML diagrams | Deployment/component, server layers, use case, class, state machine, 3 sequence diagrams, AI pipeline. Client and server roles identified. | StarUML model [`uml/DoctorPointera.mdj`](uml/DoctorPointera.mdj) (8 diagrams, PNG exports in [`uml/`](uml/)); [`ARCHITECTURE.md`](ARCHITECTURE.md) §1 to §8 |
| 3. Choice of technologies and tools | React + Vite (client), Spring Boot 3.5 / Java 17 on embedded Tomcat (server), MySQL 8 via JDBC/JPA (data), REST/JSON, Maven, npm, Docker, Git, Vercel. | [`README.md`](../README.md) |
| 4. Project development | Code organised in the 3 tiers; server split into controller / service / repository / model layers; 33 automated tests; deployed online. | `client/`, `server/`, https://doctor-pointera.vercel.app |
| 5. Presentation | Objectives, architecture diagrams, technologies, demonstration (live + screenshots). | Canva presentation |

## 3. Why Client/Server, and which variant

Chapter 2 defines Client/Server as distributing a system over remote machines, with standard protocols,
based on a notion of service: **client software** asks, **server software** answers.

Doctor Pointera is a **3-tier Client/Server** application:

| Tier (chapter 2) | In Doctor Pointera |
|---|---|
| Workstation: man-machine interface + some processing | React SPA in the browser: screens, navigation, form checks for comfort |
| Application server: the rest of the processing | Spring Boot REST API: every business rule, security, transactions |
| Data server: access to data | MySQL 8 (H2 in demo and tests) |

It also matches the three building blocks of an IT information system (chapter 2): presentation layer,
processing layer, data layer.

**Where the client/server breakpoint is placed** (a question raised in the course): the client only
presents and collects data. Every rule (free slots, double booking, who may confirm, roles) is checked
again on the server, so a modified client cannot break the rules.

Why 3-tier rather than 2-tier: many clients (patients and doctors) share the same data at the same time,
and the course lists 3-tier benefits that this case needs: processing centralised on the server, no
duplicated data, easier consistency and integrity, and better scalability.

### Client/Server features from the course, as implemented

| Feature (chapter 2) | Implementation |
|---|---|
| Sharing resources | One database and one set of doctor calendars shared by all users |
| Request type interaction model | HTTP request/response; the client calls `/api/...`, the server answers JSON |
| Transparency regarding location | The client only knows `/api`; the same client ran against a local server and against the cloud server on Vercel, unchanged |
| Independence from hardware and OS | Any browser on any device; the server runs on Windows, Linux or a container |
| Upgradeability: adding client stations | Any new browser is a new client, nothing to install |
| Upgradeability: change of server / scaling up | H2 to MySQL, or local to Vercel, by configuration only; stateless JWT sessions allow several server instances |
| Integrity of shared data | Transactions, pessimistic row lock against double booking, `@Version` optimistic locking |

## 4. Integration concepts applied (chapter 2, integration solutions)

| Concept | Course definition (short) | In the project |
|---|---|---|
| **Middleware: application server** | Execution environment for web applications (e.g. Apache Tomcat) | Spring Boot runs on embedded **Apache Tomcat** |
| **Middleware: database** | Unified access to databases (ODBC, JDBC) | **JDBC** through Spring Data JPA / Hibernate |
| **Middleware: web services** | Interaction via SOAP or REST | The whole client-server dialogue is a **REST** API |
| **Connector: database** | Lets an application talk to a database | MySQL Connector/J (and H2 driver) |
| **Connector: API / cloud** | Connects to a service's API to exchange data | `OpenAiCompatibleChatProvider` connects to the **Google Gemini API** |
| **Adapter** | Converts one interface into the interface the client expects | `ChatProvider` interface: the booking service only knows this interface, the provider class adapts Gemini's protocol to it (Groq or OpenAI can be plugged in without touching the service). DTOs adapt internal entities to the public JSON format. |
| Application integration (chapter 1) | Applications communicate and exchange data to automate a process | The AI assistant (external Gemini service) is integrated with the booking process: it turns a sentence into a search, the booking system answers with real free slots |
| Security and governance, GDPR (chapter 1 objectives) | Manage access, authorisations and compliance | Roles + ownership checks, HttpOnly cookie, BCrypt, rate limits; the patient's name and e-mail are never sent to the AI ([`SECURITY.md`](SECURITY.md)) |

## 5. REST web services (chapter 3)

- Resources identified by URIs: `/api/doctors`, `/api/doctors/{id}/slots`, `/api/appointments/{id}/status`...
- Standard HTTP verbs: `GET` to read, `POST` to create, `PUT` to change, standard status codes (200, 201, 400, 401, 403, 404, 409, 429, 503).
- JSON data format, platform and language independent (a mobile app could reuse the same API).
- Stateless server: each request carries its JWT, no server-side session.

## 6. Assessment against the course's architecture criteria

Chapter 2 says a Client/Server architecture does **not** ensure these qualities by itself: they depend on
design and on the use of APIs and standards. This is how the design provides them:

| Criterion | How it is ensured |
|---|---|
| Weak coupling | Client and server share only the REST contract (JSON). Inside the server, layers talk through interfaces (Spring Data repositories, `ChatProvider`). |
| Flexibility | Database (H2 / MySQL) and AI provider (Gemini / Groq / OpenAI) change through configuration, without code changes. |
| Reusability | The REST API can serve another client (mobile app). `AppointmentService` is reused by both manual booking and the AI assistant. |
| Testability | 33 automated tests: 19 security and workflow integration tests, 10 AI assistant tests with a mocked provider, 4 connector tests against a fake HTTP server. |
| Interoperability | Standard protocols: HTTP, JSON, REST, JDBC, and the OpenAI-compatible chat API. |
