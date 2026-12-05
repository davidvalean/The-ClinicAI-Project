# ClinicAI

Clinic website where patients create an account, find doctors by specialty, book appointments
and ask an AI assistant which specialist they need.

## Repository

- Monorepo: `backend/` (Java 17, Spring Boot, written by the team) and `frontend/` (React).
- API contract: `docs/openapi.json`. Use exactly these endpoints and fields.
  Refresh it after every backend change, with the backend running:
  `curl http://localhost:8080/v3/api-docs -o docs/openapi.json`
- Backend: http://localhost:8080 (PostgreSQL from `docker compose up -d`). Frontend: http://localhost:5173.
- Code, comments and commit messages are in English. The user interface is in Romanian.

## Frontend rules

- When working on the frontend, do not change anything in `backend/`. If an endpoint or field is
  missing or does not match, stop and say so: the team adds it to the backend, it is never invented.
- Stack: React + Vite, React Router, Axios, Tailwind CSS. JavaScript, no TypeScript.
- Authentication: JWT from `POST /api/auth/login` or `/register`, stored in localStorage and sent as
  `Authorization: Bearer <token>` by the Axios interceptor in `src/api/client.js`.
  `GET /api/users/me` tells who is logged in and their role.
- Roles: PATIENT, DOCTOR, ADMIN. Protected pages use `<ProtectedRoute roles={[...]}>`.
- Errors from the backend always look like `{ "status": 400, "message": "..." }`; show the message.
- The API base URL comes from `VITE_API_URL` (default http://localhost:8080).
- AI assistant: the disclaimer is always visible; if a reply has `urgent: true`, show a red
  "Sunați la 112" banner and no booking buttons.
- `POST /api/ai/chat` answers 429 when the patient has sent 20 messages today: show the error
  message and keep the chat history visible. Emergency messages are always answered (the backend
  replies itself with `urgent: true`, without the model).
- Look and feel: clean white layout, large rounded cards, one red accent colour, the ClinicAI logo
  from `src/components/Logo.jsx`. Do not copy the name, logo or photos of any real clinic.
  Doctor pictures are the generated SVG avatars from `src/components/DoctorAvatar.jsx`.
- Every page must work on a phone (Tailwind responsive classes) and show loading and empty states.
- Before finishing: `npm run build` in `frontend/` must pass, and `npm run dev` must start without errors.

## Who owns what

- A (David): users, security, appointments; pages Login, Register, booking, "Programările mele".
- B (Stefan): specialties, doctors, AI assistant; pages specialties, doctors list, doctor profile,
  doctor panel, admin panel, AI chat.

## Git workflow

- Never push to `main`. One task = one branch from `main` (`feature/...` or `frontend/...`)
  = one pull request reviewed by the other member.
- Never commit secrets (AI_API_KEY, JWT_SECRET, database passwords).
