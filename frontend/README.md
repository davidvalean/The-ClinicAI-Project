# ClinicAI - frontend

React + Vite, React Router, Axios and Tailwind CSS (JavaScript). The interface is in Romanian.
Generated with Claude Code from the API contract in `../docs/openapi.json` and checked by the team.

## Run

1. Start the backend (see the main README): it must listen on http://localhost:8080.
2. In this folder:

   ```
   npm install
   npm run dev
   ```

3. Open http://localhost:5173.

If the backend runs on another address, create `frontend/.env.local` with
`VITE_API_URL=http://localhost:8081` (this file is not committed).

Test accounts (created by the backend's DataSeeder): `pacient@clinic.ro` / `Pacient123!`,
`admin@clinic.ro` / `Admin123!`, doctors `<first>.<last>@clinic.ro` / `Doctor123!`.

## Structure

- `src/api/client.js` - Axios instance, adds the JWT to every request, turns backend errors into messages.
- `src/context/` - `AuthProvider` (who is logged in) and the `useAuth()` hook.
- `src/components/` - layout (Navbar, Footer, ChatBubble), `ProtectedRoute`, shared UI (`ui.jsx`),
  `Logo`, `Icon`, `DoctorAvatar` (generated doctor illustrations) and the home page illustrations.
- `src/pages/` - one file per page; pages still in progress show `ComingSoon`.
- `src/utils/` - Romanian specialty names (`specialties.js`) and date helpers (`dates.js`);
  the specialty icons are in `src/components/SpecialtyIcon.jsx`.

## Scripts

- `npm run dev` - development server on port 5173
- `npm run build` - production build in `dist/`
- `npm run lint` - Oxlint
