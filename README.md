# ClinicAI

A website for a medical clinic. Patients create an account, look for doctors by specialty,
book and cancel appointments, and can ask an AI assistant which specialist they need.
Doctors see and manage their appointments; the admin manages doctors and specialties.

University project (Software Engineering, year 3) by a team of two:

| Member | Backend | Frontend pages |
| --- | --- | --- |
| David (A) | users, security (JWT), appointments, AI safety (emergency check, daily limit), recommended doctors | login, register, booking, my appointments |
| Stefan (B) | specialties, doctors, doctor panel, admin, AI assistant | specialties, doctors, doctor profile, doctor panel, admin, AI chat |

## Stack

| Part | Technology |
| --- | --- |
| Backend | Java 17, Spring Boot 4 (Web, Data JPA, Security, Validation), Lombok |
| Database | PostgreSQL 16 in Docker (H2 in memory for the tests) |
| Authentication | JWT in the `Authorization: Bearer <token>` header (jjwt) |
| AI | LLM called from Spring Boot through an OpenAI-compatible API (Groq) |
| API docs | Swagger UI (springdoc-openapi), contract saved in `docs/openapi.json` |
| Frontend | React 19 + Vite, React Router, Axios, Tailwind CSS (JavaScript) |

The frontend was generated with [Claude Code](https://claude.com/claude-code) from the API
contract and then checked and tested by the team. The backend was written by the team.

## Requirements

- JDK 17 or newer
- Docker Desktop (for PostgreSQL)
- Node.js 22 LTS or 20.19+ (for the frontend)
- Optional: a Groq API key for the AI assistant (free at https://console.groq.com).
  Without it the whole site works, only the AI chat answers "not configured".

## Run the project

Run each part in its own terminal, from the root of the repository.

### 1. Database

```
docker compose up -d
```

PostgreSQL starts on port 5432 with database, user and password `clinic`
(local development only). The tables are created by the backend on its first start.

### 2. Backend (http://localhost:8080)

Set the secrets as environment variables (never write them in a committed file).

PowerShell (Windows):

```powershell
$env:JWT_SECRET = "a-long-random-string-of-at-least-32-characters"
$env:AI_API_KEY = "your-groq-key"
cd backend
.\mvnw.cmd spring-boot:run
```

Bash (macOS / Linux / Git Bash):

```bash
export JWT_SECRET="a-long-random-string-of-at-least-32-characters"
export AI_API_KEY="your-groq-key"
cd backend
./mvnw spring-boot:run
```

On the first start `DataSeeder` fills the database with 8 specialties, doctors with weekly
schedules, an admin and a test patient.

| Environment variable | Needed | Default |
| --- | --- | --- |
| `JWT_SECRET` | recommended (at least 32 characters) | a development value |
| `AI_API_KEY` | only for the AI chat | empty (AI disabled) |
| `AI_MODEL` | no | `openai/gpt-oss-20b` |
| `DB_USER`, `DB_PASSWORD` | no | `clinic` |

### 3. Frontend (http://localhost:5173)

```
cd frontend
npm install
npm run dev
```

If the backend is not on port 8080, create `frontend/.env.local` with
`VITE_API_URL=http://localhost:<port>`. More details in [frontend/README.md](frontend/README.md).

### Test accounts

| Role | Email | Password |
| --- | --- | --- |
| Patient | `pacient@clinic.ro` | `Pacient123!` |
| Admin | `admin@clinic.ro` | `Admin123!` |
| Doctor | `<first name>.<last name>@clinic.ro`, e.g. `andrei.popescu@clinic.ro` | `Doctor123!` |

New patients can register on the site.

## API

- Swagger UI: http://localhost:8080/swagger-ui.html
- OpenAPI contract: [docs/openapi.json](docs/openapi.json). After adding an endpoint, save it again
  with the backend running:

  ```
  curl http://localhost:8080/v3/api-docs -o docs/openapi.json
  ```

All responses are JSON. Errors always have the same format:
`{ "status": 400, "message": "..." }`.

| Method | Endpoint | Access |
| --- | --- | --- |
| POST | `/api/auth/register`, `/api/auth/login` | public |
| GET | `/api/users/me` | logged in |
| GET | `/api/specialties`, `/api/specialties/{id}`, `/api/doctors?specialtyId=`, `/api/doctors/{id}` | public |
| POST / PUT | `/api/specialties`, `/api/specialties/{id}`, `/api/doctors`, `/api/doctors/{id}` | admin |
| GET | `/api/doctors/{id}/slots?date=` | logged in |
| POST | `/api/appointments` | patient |
| GET | `/api/appointments/me` | patient |
| PATCH | `/api/appointments/{id}/cancel` | patient (24h before) / doctor |
| GET | `/api/appointments/doctor?date=` (or `from`, `to`) | doctor |
| PATCH | `/api/appointments/{id}/complete` | doctor |
| GET | `/api/admin/stats/specialties`, `/api/admin/stats/monthly` | admin |
| POST | `/api/ai/chat` | patient |
| GET | `/api/ai/history` | patient |
| GET | `/api/recommendations/doctors?specialtyId=` | logged in |

## AI assistant rules

- It does triage only: it recommends a specialty, never a diagnosis or a medicine.
  The site always shows this disclaimer.
- Emergencies (chest pain, difficulty breathing, loss of consciousness, stroke signs, heavy bleeding,
  self-harm) are detected twice: by the model and by a keyword list on the backend
  (`EmergencyDetectionService`). If the backend finds one, it answers "call 112" with
  `urgent: true` without asking the model, so this works even when the AI is down.
- A patient can send at most 20 messages per day (`ai.daily-message-limit`); the next one
  gets HTTP 429.
- After a recommendation, `/api/recommendations/doctors` returns doctors of that specialty
  with free slots in the next 7 days, so the patient can book directly.

## Tests

```
cd backend
./mvnw test
```

The tests use an H2 database in memory and a mocked AI client, so they need neither Docker
nor an API key. They cover authentication and JWT, slot calculation and booking rules,
cancelling, the doctor and admin endpoints, the AI service and the emergency detection.

Frontend checks: `npm run lint` and `npm run build` in `frontend/`.

## Project structure

```
backend/     Spring Boot application
  src/main/java/com/clinic/backend/
    config/       security, CORS, AI settings, DataSeeder
    controller/   REST endpoints
    dto/          request and response objects
    entity/       JPA entities (users, doctors, appointments, chat messages, ...)
    exception/    custom exceptions and GlobalExceptionHandler
    repository/   Spring Data repositories
    security/     JWT service and filter
    service/      business logic
frontend/    React application (see frontend/README.md)
docs/        API contract and UML diagrams
CLAUDE.md    rules for Claude Code sessions that work on the frontend
```

## Documentation

- [Use case diagram](docs/use-case-diagram.md)
- UML diagrams for draw.io (open them at https://app.diagrams.net, File > Open from device,
  or with the draw.io plugin of IntelliJ or VS Code):
  - [use-case-diagram.drawio](docs/use-case-diagram.drawio): actors and use cases
  - [class-diagram.drawio](docs/class-diagram.drawio): the entities with their attributes, methods and relations, plus the inheritance in the backend
  - [deployment-diagram.drawio](docs/deployment-diagram.drawio): where each part runs
    (browser, Vite dev server, JVM, PostgreSQL in Docker, Groq)
- [API contract](docs/openapi.json)

## Git workflow

- `main` is protected: every change goes through a pull request reviewed by the other member.
- One branch per task (`feature/...`, `frontend/...`, `docs/...`, `test/...`), small commits
  with English messages in the imperative (`add`, `fix`, `test`, ...).
- Secrets (`AI_API_KEY`, `JWT_SECRET`, passwords) live only in environment variables or in
  ignored files (`.env`, `application-local.properties`).
