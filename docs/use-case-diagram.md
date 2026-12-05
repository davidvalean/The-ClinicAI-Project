# Use case diagram

Who can do what in ClinicAI. The UML source is [use-case-diagram.puml](use-case-diagram.puml)
(PlantUML: open it with the PlantUML plugin of IntelliJ or VS Code, or paste it at
https://www.plantuml.com/plantuml). The diagram below shows the same use cases and is drawn by
GitHub directly.

## Actors

- **Visitor**: anyone who opens the site without logging in.
- **Patient**, **Doctor**, **Admin**: logged-in users; each can also do everything a visitor can.
- **LLM provider** (Groq API): external system that writes the AI assistant's replies.

## Diagram

```mermaid
flowchart LR
    Visitor(["👤 Visitor"])
    Patient(["👤 Patient"])
    Doctor(["👤 Doctor"])
    Admin(["👤 Admin"])
    LLM[["LLM provider (Groq API)"]]

    Patient -. is a .-> Visitor
    Doctor -. is a .-> Visitor
    Admin -. is a .-> Visitor

    subgraph ClinicAI
        direction TB
        Register(["Register as patient"])
        Login(["Log in"])
        Specialties(["Browse specialties"])
        Doctors(["Browse doctors and doctor profile"])

        Slots(["View free slots of a doctor"])
        Book(["Book appointment"])
        MyAppointments(["View my appointments"])
        CancelPatient(["Cancel appointment (at least 24h before)"])

        Chat(["Chat with the AI assistant"])
        History(["View chat history"])
        Limit(["Check daily limit (20 messages)"])
        Emergency(["Detect emergency (keyword list)"])
        Call112(["Show 'call 112' warning"])
        Recommended(["Get recommended doctors with free slots (7 days)"])

        DoctorAppointments(["View my schedule of appointments"])
        Complete(["Mark appointment completed"])
        CancelDoctor(["Cancel appointment (before it starts)"])

        ManageSpecialties(["Manage specialties"])
        ManageDoctors(["Manage doctors and schedules"])
        Stats(["View statistics"])
    end

    Visitor --- Register
    Visitor --- Login
    Visitor --- Specialties
    Visitor --- Doctors

    Patient --- Book
    Patient --- MyAppointments
    Patient --- CancelPatient
    Patient --- Chat
    Patient --- History

    Doctor --- DoctorAppointments
    Doctor --- Complete
    Doctor --- CancelDoctor

    Admin --- ManageSpecialties
    Admin --- ManageDoctors
    Admin --- Stats

    Book -. include .-> Slots
    Chat -. include .-> Emergency
    Chat -. include .-> Limit
    Call112 -. extend .-> Chat
    Recommended -. extend .-> Chat
    Chat --- LLM
```

## Use cases

| Use case | Actor | Endpoint | Rules |
| --- | --- | --- | --- |
| Register as patient | Visitor | `POST /api/auth/register` | unique email, password of at least 8 characters, stored with BCrypt |
| Log in | Visitor | `POST /api/auth/login` | returns a JWT used in the `Authorization` header |
| Browse specialties | Visitor | `GET /api/specialties` | public |
| Browse doctors and doctor profile | Visitor | `GET /api/doctors?specialtyId=`, `GET /api/doctors/{id}` | public; the profile shows the weekly schedule |
| View free slots of a doctor | Patient | `GET /api/doctors/{id}/slots?date=` | 30-minute slots from the schedule, minus booked ones; no past slots |
| Book appointment | Patient | `POST /api/appointments` | not in the past, only on a free slot of the schedule, at most one appointment per day with the same doctor |
| View my appointments | Patient | `GET /api/appointments/me` | upcoming first, then past ones |
| Cancel appointment (patient) | Patient | `PATCH /api/appointments/{id}/cancel` | only own appointments, at least 24 hours before |
| Chat with the AI assistant | Patient | `POST /api/ai/chat` | triage only, no diagnosis; the reply may recommend a specialty |
| Check daily limit | (included in chat) | | at most 20 messages per patient per day, otherwise HTTP 429 |
| Detect emergency | (included in chat) | | keyword list on the backend, independent of the model |
| Show "call 112" warning | (extends chat) | | when an emergency is found: `urgent: true`, no specialty and no booking buttons |
| Get recommended doctors | (extends chat) | `GET /api/recommendations/doctors?specialtyId=` | doctors of the recommended specialty with free slots in the next 7 days |
| View chat history | Patient | `GET /api/ai/history` | own conversation, oldest message first |
| View my schedule of appointments | Doctor | `GET /api/appointments/doctor?date=` | only the logged-in doctor's appointments |
| Mark appointment completed | Doctor | `PATCH /api/appointments/{id}/complete` | only own appointments |
| Cancel appointment (doctor) | Doctor | `PATCH /api/appointments/{id}/cancel` | own appointments that have not started yet |
| Manage specialties | Admin | `POST`, `PUT /api/specialties` | |
| Manage doctors and schedules | Admin | `POST`, `PUT /api/doctors` | creates the doctor's user account and weekly schedule |
| View statistics | Admin | `GET /api/admin/stats/specialties`, `GET /api/admin/stats/monthly` | appointments per specialty and per month |
