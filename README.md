# TriageIQ

TriageIQ is a Spring Boot support ticket API with a separate React frontend.

## Run the frontend

```powershell
cd frontend
npm install
Copy-Item .env.example .env
```

The Vite dev server proxies API, OAuth, and WebSocket requests to `http://localhost:8080` by default, so local requests do not accidentally go to port `5173`. If your backend runs elsewhere, set `VITE_API_PROXY_TARGET` in `frontend/.env`. For a separately hosted frontend, set `VITE_API_BASE_URL` to the backend origin and configure backend CORS.

For production, build the frontend with `VITE_API_BASE_URL` set to the public HTTPS API origin when the frontend and API use different domains. If they share a domain, it may remain empty, but the production HTTPS reverse proxy must forward `/api`, `/tickets`, `/agent`, `/admin`, `/oauth2`, `/login`, and `/ws` to the backend. `VITE_API_PROXY_TARGET` is only used by the Vite development server and does not configure production traffic. See `frontend/.env.production.example` for both deployment patterns.

```powershell
npm run dev
```

Open the URL Vite prints, usually `http://localhost:5173`. Google sign-in requires valid `GOOGLE_CLIENT_ID` and `GOOGLE_CLIENT_SECRET` values, a Google OAuth authorized redirect URI matching the backend callback (`/login/oauth2/code/google`), and `FRONTEND_BASE_URL` plus `OAUTH2_REDIRECT_PATH=/` pointing to the frontend.

The frontend supports customer registration and sign-in, Google OAuth, ticket creation and updates, ticket chat (REST fallback plus live STOMP updates), agent queues and reply suggestions, admin ticket review, departments, categories, staff creation, password changes, and the available admin assignment/classification actions. The backend currently has no endpoint for listing staff accounts, so account enablement and department changes require the staff user ID. Automatic routing requires an active category. Its confidence threshold defaults to `0.5`; set `AI_AUTO_ROUTE_CONFIDENCE_THRESHOLD` to tune it. Mock AI uses a deterministic category and confidence suitable for local routing demos.

## Run the backend

Configure the backend environment before starting Spring Boot. `JWT_SECRET`, database credentials, and `ADMIN_BOOTSTRAP_KEY` are required for authentication and initial Super Admin setup. Generate secrets in PowerShell with:

```powershell
[Convert]::ToBase64String((1..48 | ForEach-Object { Get-Random -Maximum 256 }))
```

Use one generated value for `JWT_SECRET` and another value of at least 16 characters for `ADMIN_BOOTSTRAP_KEY`. Keep `.env` private. The app defaults to port `8080`, local MySQL port `3306`, local frontend CORS, and mock AI when optional variables are omitted. The provided Compose stack publishes the API on `8080` and MySQL on host port `3307`; its container connects to MySQL on the internal port `3306`.

Customer sign-up sends a verification email, so configure working `MAIL_*` settings before using password registration. Google sign-in needs a real OAuth client ID and secret, and the Google redirect URI must be `http://localhost:8080/login/oauth2/code/google`. If no Groq API key is configured, set `AI_PROVIDER=mock` (the default) for local auto-routing demos. Mock routing requires at least one active ticket category and uses a confidence score of `0.85`.
