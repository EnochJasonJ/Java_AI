# Secure GenAI Task Management Integration

This repository contains a Spring Boot API, a FastAPI task-assistant service with optional Gemini generation, a React + Tailwind frontend, and a MySQL schema. The backend accepts JWT-authenticated chat requests, applies an in-memory per-user sliding-window limit (10 per 60 seconds per backend instance), stores chat sessions/messages, and calls FastAPI with `X-Internal-Key`.

## Requirements

- Java 17+
- Maven 3.8+
- Python 3.10+
- Docker Compose (or a MySQL 8 instance configured with `mysql/schema.sql`)
- `curl` and `jq` for the verification commands below

## Start MySQL

From the repository root:

```bash
docker compose up -d mysql
```

The Compose service creates `secure_genai` and its tables from `mysql/schema.sql`. The default local database credentials are `app` / `app-password-change-me`. These values are for local development only.

## Start FastAPI

In another terminal:

```bash
cd fastapi-genai-service
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
cp -n .env.example .env
# Edit .env and set GENAI_INTERNAL_SECRET and, optionally, GEMINI_API_KEY.
uvicorn main:app --host 0.0.0.0 --port 8000
```

Swagger docs are available at [http://localhost:8000/docs](http://localhost:8000/docs). The service intentionally fails closed if `GENAI_INTERNAL_SECRET` is unset. `GEMINI_API_KEY` is optional: if empty, the service uses its deterministic mock answers; if set, it calls Gemini. Get a key from [Google AI Studio](https://aistudio.google.com/apikey). Restart FastAPI after editing `.env`.

When Gemini mode is enabled, the user's query and the synthetic sample-task records are sent to Google; internal user and session IDs are not sent. Gemini calls use `store=false`. The sample tasks are not real workspace data. Replace `sample_tasks.py` with a query to your actual task repository before using this as a real task assistant.

## Start Spring Boot

In another terminal, from the repository root:

```bash
export GENAI_INTERNAL_SECRET='dev-internal-secret-change-me'
export JWT_SECRET='replace-this-with-a-random-secret-at-least-32-bytes-long'
export MOCK_LOGIN_ENABLED=true
cd spring-boot-backend
mvn spring-boot:run
```

The backend uses `http://localhost:8000` by default, with 5-second connect and 45-second read timeouts. Configure `GENAI_SERVICE_URL`, `GENAI_INTERNAL_SECRET`, `JWT_SECRET`, `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and `SPRING_DATASOURCE_PASSWORD` through the environment for other deployments.

The `/api/auth/token` endpoint is a **development-only mock-login helper** that mints a signed JWT for any positive numeric user ID. It is disabled by default; enable it locally with `MOCK_LOGIN_ENABLED=true`. Keep it disabled in deployed environments and replace it with the application's real authentication flow. Never use the committed development secrets in production.

## Start the React frontend

The JavaScript-only React + Tailwind frontend proxies `/api` requests to Spring Boot in development, so it works without extra CORS configuration.

```bash
cd frontend
npm install
npm run dev
```

Open [http://localhost:5173](http://localhost:5173), sign in with a numeric development user ID such as `1001`, and start chatting. Ensure Spring Boot is running and `MOCK_LOGIN_ENABLED=true`. For a separately hosted backend, set `VITE_API_BASE_URL` before starting/building the frontend. The frontend keeps the JWT in memory only; refresh the page to sign in again.

## Obtain a test token

With the Spring service running:

```bash
TOKEN=$(curl -sS http://localhost:8080/api/auth/token \
  -H 'Content-Type: application/json' \
  -d '{"userId":1001}' | jq -r '.accessToken')
echo "$TOKEN"
```

## Verification scenarios

### 1. Valid chat request, citations, and persistence

```bash
curl -i http://localhost:8080/api/ai/chat \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"query":"What should I prioritize this week?"}'
```

Expected: `200 OK`, a generated `sessionId`, an answer, citations, and `tokensUsed`. The session and both USER/ASSISTANT messages are stored in MySQL. To inspect them:

```bash
docker compose exec mysql mysql -uapp -papp-password-change-me secure_genai \
  -e 'SELECT id,user_id,title,created_at,updated_at FROM ai_chat_sessions; SELECT session_id,role,content,tokens_used,created_at FROM ai_chat_messages ORDER BY id;'
```

### 2. Missing or tampered JWT is rejected

Missing token:

```bash
curl -i http://localhost:8080/api/ai/chat \
  -H 'Content-Type: application/json' \
  -d '{"query":"List my blockers"}'
```

Tampered token:

```bash
curl -i http://localhost:8080/api/ai/chat \
  -H 'Authorization: Bearer not.a.valid.jwt' \
  -H 'Content-Type: application/json' \
  -d '{"query":"List my blockers"}'
```

Expected: `401 Unauthorized` for both.

### 3. FastAPI rejects a missing or invalid internal key

```bash
curl -i http://localhost:8000/ai/rag \
  -H 'Content-Type: application/json' \
  -d '{"sessionId":"00000000-0000-0000-0000-000000000001","query":"Find blockers","userId":1001}'
```

```bash
curl -i http://localhost:8000/ai/rag \
  -H 'X-Internal-Key: invalid-key' \
  -H 'Content-Type: application/json' \
  -d '{"sessionId":"00000000-0000-0000-0000-000000000001","query":"Find blockers","userId":1001}'
```

Expected: `403 Forbidden` for both.

### 4. The 11th request in a minute is rate-limited

Use a fresh user ID so earlier verification calls do not consume this user's quota. Each request below starts a new session. The first ten should return `200`; the 11th should return `429 Too Many Requests`.

```bash
RATE_TOKEN=$(curl -sS http://localhost:8080/api/auth/token \
  -H 'Content-Type: application/json' \
  -d '{"userId":1104}' | jq -r '.accessToken')
for i in $(seq 1 11); do
  status=$(curl -sS -o /tmp/genai-rate-limit-response.json -w '%{http_code}' \
    http://localhost:8080/api/ai/chat \
    -H "Authorization: Bearer $RATE_TOKEN" \
    -H 'Content-Type: application/json' \
    -d "{\"query\":\"Rate limit check $i\"}")
  printf '%s: %s\n' "$i" "$status"
done
cat /tmp/genai-rate-limit-response.json
```

The limiter is process-local; use a shared store such as Redis if deploying multiple backend instances.

### 5. A user cannot query another user's session

Create a separate user's token and a session as user 1001:

```bash
TOKEN_1001="$TOKEN"
TOKEN_1002=$(curl -sS http://localhost:8080/api/auth/token \
  -H 'Content-Type: application/json' \
  -d '{"userId":1002}' | jq -r '.accessToken')

SESSION_ID=$(curl -sS http://localhost:8080/api/ai/chat \
  -H "Authorization: Bearer $TOKEN_1001" \
  -H 'Content-Type: application/json' \
  -d '{"query":"Create a private session"}' | jq -r '.sessionId')
```

Then try accessing user 1001's session as user 1002:

```bash
curl -i http://localhost:8080/api/ai/chat \
  -H "Authorization: Bearer $TOKEN_1002" \
  -H 'Content-Type: application/json' \
  -d "{\"sessionId\":\"$SESSION_ID\",\"query\":\"Read this session\"}"
```

Expected: `404 Not Found`; the ownership check does not reveal whether another user's session exists.

## Swagger UI

Open [http://localhost:8080/swagger-ui/index.html](http://localhost:8080/swagger-ui/index.html). Use `POST /api/auth/token` to mint a development token. Click **Authorize** and enter `Bearer <accessToken>`, then execute `POST /api/ai/chat`. OpenAPI JSON is at `/v3/api-docs`.
