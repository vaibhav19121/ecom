# Running the Project

Two apps live in this repository:

| App | Folder | Stack | Port |
| --- | ------ | ----- | ---- |
| Backend API | repository root | Spring Boot 4 (Java 17), Spring Security + JWT, JPA, PostgreSQL + pgvector, Spring AI (OpenRouter) | 8080 |
| Storefront and admin (VoltDrive EV Parts) | `voltdrive-ev-parts/` | React 19, Vite, TanStack Query, MSW mocks | 5173 |

The backend serves the store API (auth, catalogue, cart, checkout, orders, service booking, store chat, and the
admin endpoints) and the original PDF-chat API (upload a PDF and ask questions about it with RAG).

## Prerequisites

- JDK 17+ (the Maven wrapper `./mvnw` downloads Maven itself)
- Node.js 20+ and npm (frontend)
- Docker and Docker Compose (PostgreSQL with pgvector, or the whole backend in containers)
- An [OpenRouter](https://openrouter.ai) API key (PDF chat, and the optional LLM fallback of the store chat)

## 1. Configure the backend

Create a `.env` file in the repository root. It is git-ignored, and the backend loads it automatically on a local
run (`spring.config.import=optional:file:.env[.properties]`). Real environment variables take precedence over it.

```env
# Database: used by Docker Compose (DB_*) and by a local run (SPRING_DATASOURCE_*)
DB_USERNAME=postgres
DB_PASSWORD=your_password
SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/springdb
SPRING_DATASOURCE_USERNAME=postgres
SPRING_DATASOURCE_PASSWORD=your_password

# Access-token signing key: base64, at least 32 bytes. Generate one with: openssl rand -base64 32
JWT_SECRET=paste_generated_key_here

OPENROUTER_API_KEY=your_openrouter_api_key

# Optional: first admin account, created on startup if missing (password: 12+ characters)
ADMIN_EMAIL=admin@example.com
ADMIN_PASSWORD=choose-a-long-password
```

### Optional settings

| Variable | Default | Meaning |
| -------- | ------- | ------- |
| `ADMIN_NAME` | `Administrator` | Display name of the first admin |
| `REFRESH_COOKIE_SECURE` | `true` | `Secure` flag on the refresh cookie. Browsers accept it on `http://localhost`; set `false` only for plain HTTP on another host |
| `REFRESH_COOKIE_SAME_SITE` | `Strict` | Use `None` (with `Secure=true`) only if the frontend and API are on different sites |
| `SWAGGER_ENABLED` | `true` | Set `false` in production to hide the API docs |
| `SEED_DEMO_DATA` | `true` | Inserts the demo catalogue (25 products), service types and service centres if missing |
| `PAYMENT_SIMULATOR_ENABLED` | `true` | Enables `POST /api/payments/{sessionId}/simulate`. Turn off once a real payment provider is wired in |
| `CHAT_LLM_ENABLED` | `false` | Lets the store assistant fall back to the LLM for questions its rules can't answer |
| `RATE_LIMIT_AUTH_PER_CLIENT` | `50` | Sign-up, sign-in and forgot-password requests per client address per 15 minutes (`0` = off) |
| `RATE_LIMIT_LOGIN_PER_ACCOUNT` | `10` | Sign-in attempts per email per 15 minutes |
| `RATE_LIMIT_CHECKOUT_PER_MINUTE` | `10` | Checkout attempts per user per minute |

Rate-limit counters are kept in memory, per instance. With several instances, move them to Redis or the proxy.

## 2. Run the backend

### Option A: database in Docker, app locally (recommended for development)

```bash
docker compose up -d postgres
./mvnw spring-boot:run
```

Or build and run the jar:

```bash
./mvnw clean package -DskipTests
java -jar target/ecom-0.0.1-SNAPSHOT.jar
```

Run from the repository root so the `.env` file is found. In an IDE, set the working directory to the repository root
(or copy the variables into the run configuration).

### Option B: everything in Docker Compose

The Dockerfile copies the built jar, so build it first:

```bash
./mvnw clean package -DskipTests
docker compose up --build
```

Compose passes the database settings, `OPENROUTER_API_KEY`, `JWT_SECRET` and the `ADMIN_*` variables from `.env` to
the container. The optional settings above use their defaults; to change one, add it to the `environment:` section of
the `app` service in `docker-compose.yml`.

### Once it is running

- API: http://localhost:8080
- Swagger UI (every endpoint, with an "Authorize" button for the access token): http://localhost:8080/swagger-ui.html
- PostgreSQL: `localhost:5432`, database `springdb`

Tables and the pgvector schema are created automatically on start (`ddl-auto=update`; there are no migration
scripts yet). Demo products and service centres are seeded on first start.

There are no demo users on the backend. Sign up through the storefront (or `POST /api/auth/register`) for a customer
account, and use `ADMIN_EMAIL` / `ADMIN_PASSWORD` for the first admin. An admin can then change other users' roles
(customer, admin, service staff, analyst) under Admin → Users.

## 3. Run the frontend

```bash
cd voltdrive-ev-parts
npm install
cp .env.example .env.local
npm run dev
```

Open http://localhost:5173. In development, Vite proxies `/api` to the backend (`VITE_API_PROXY_TARGET`, default
`http://localhost:8080`), so the refresh cookie works without any CORS setup.

### Mocks or the real backend

The frontend can answer features from an in-browser mock API (MSW) instead of the backend. `VITE_MOCKED_FEATURES` in
`voltdrive-ev-parts/.env.local` decides which:

| Value | Effect |
| ----- | ------ |
| `all` | Everything mocked; the backend isn't needed. The sign-in page shows demo accounts (password `Password@123`) |
| `none` | Everything goes to the backend |
| `chat,admin-analytics` | Only the listed features are mocked; the rest go to the backend |

Feature names: `auth`, `catalog`, `cart`, `orders`, `account`, `service`, `chat`, `admin-dashboard`, `admin-users`,
`admin-products`, `admin-orders`, `admin-appointments`, `admin-analytics`.

Restart `npm run dev` after changing it. Mock data is kept in the browser's `localStorage`; clear the site data to
reset it.

## 4. Tests and checks

```bash
# Backend: integration tests on an in-memory H2 database (no Docker needed)
./mvnw test

# Frontend
cd voltdrive-ev-parts
npm test          # unit tests (Vitest)
npm run lint      # ESLint
npm run build     # type-check and production build
```

## 5. API overview

All store endpoints are listed in Swagger UI and in `voltdrive-ev-parts/ev-commerce-feature-based-architecture.md`
(section 7). Send the access token as `Authorization: Bearer <token>`. The sign-in response returns it, and
`POST /api/auth/refresh` issues a new one from the refresh cookie.

Who can call what:

| Endpoints | Access |
| --------- | ------ |
| `/api/auth/**` | Public |
| `GET /api/products/**`, `GET /api/service-types`, `GET /api/service-centers/**` | Public |
| `POST /api/chat/sessions`, `POST /api/chat/sessions/{id}/messages`, `POST /api/chat/sessions/{id}/messages/stream` | Public (guests allowed) |
| `/api/admin/appointments/**` | Admin, service staff |
| `/api/admin/analytics/**` | Admin, analyst |
| Other `/api/admin/**` | Admin |
| Everything else (cart, orders, account, appointments, PDF chat) | Signed in |

### Quick check with curl

```bash
# Sign in (use your admin or a registered account) and keep the access token
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"admin@example.com","password":"choose-a-long-password"}' | jq -r .accessToken)

curl -s "http://localhost:8080/api/products?category=chargers" | jq '.items[].name'
curl -s -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/admin/analytics/overview | jq
```

### Store chat (streaming)

The storefront assistant replies over server-sent events. `POST /api/chat/sessions/{id}/messages/stream` with
`Accept: text/event-stream, application/json` sends `start` (message id), then `delta` events with text as the model
generates it, then `message` (the final reply with any product, order or appointment cards). Replies from the
built-in rules are ready at once and arrive as a single `message`; token-by-token streaming happens when
`CHAT_LLM_ENABLED=true` and the model answers. Errors in the request (expired session, rate limit, empty message)
are ordinary JSON errors sent before the stream opens. `POST .../messages` returns the same reply as plain JSON.

```bash
SESSION=$(curl -s -X POST http://localhost:8080/api/chat/sessions | jq -r .sessionId)
curl -N -X POST http://localhost:8080/api/chat/sessions/$SESSION/messages/stream \
  -H "Content-Type: application/json" -H "Accept: text/event-stream, application/json" \
  -d '{"text":"chargers under 20k"}'
```

If you put the API behind nginx or another proxy, turn off response buffering for this path (the backend sends
`X-Accel-Buffering: no`, which nginx honours).

### PDF chat

These endpoints need a signed-in user; conversations belong to that user.

| Method | Endpoint | Description |
| ------ | -------- | ----------- |
| POST | `/api/ai/upload` | Upload a PDF (multipart, field `file`, max 20 MB). Returns a `documentId` |
| POST | `/api/ai/conversation` | Create a conversation. Body: `{"title": "My chat"}` |
| GET | `/api/ai/conversation?page=0&size=10` | List your conversations |
| POST | `/api/ai/{conversationId}/stream` | Ask a question (SSE stream). Body: `{"documentId": "...", "question": "..."}` |
| GET | `/api/ai/chat?conversationId=<uuid>` | Chat history |

```bash
curl -H "Authorization: Bearer $TOKEN" -F "file=@document.pdf" http://localhost:8080/api/ai/upload

curl -X POST http://localhost:8080/api/ai/conversation \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" -d '{"title":"My chat"}'

curl -N -X POST http://localhost:8080/api/ai/<conversationId>/stream \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"documentId":"<documentId>","question":"Summarize this document"}'
```

## Troubleshooting

- **`Could not resolve placeholder 'SPRING_DATASOURCE_URL'` (or `JWT_SECRET`)**: the variable is missing from `.env`, or
  the app was started from a directory other than the repository root.
- **Connection refused on 5432**: check that the `postgres` container is healthy (`docker compose ps`).
- **Port already in use**: stop the local PostgreSQL on 5432, or the other app on 8080 or 5173.
- **`Dockerfile` fails on `COPY target/*.jar`**: run `./mvnw clean package -DskipTests` first.
- **Signed out after every page reload**: the refresh cookie isn't reaching the backend. Open the app through the Vite
  dev server (http://localhost:5173), not a different host, or set `REFRESH_COOKIE_SECURE=false` when using plain HTTP
  on a non-localhost address.
- **429 Too Many Requests on sign-in**: the rate limit tripped. Wait 15 minutes or restart the backend (the counters are
  in memory).
- **Products show as out of stock**: products created before the `stock` column existed start at 0. Set their stock
  under Admin → Products.
- **Frontend shows mock data while the backend is running**: that feature is still listed in `VITE_MOCKED_FEATURES`.

## Stop

```bash
docker compose down        # keep data
docker compose down -v     # also delete the database volume
```
