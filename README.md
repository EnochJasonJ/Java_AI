# Secure GenAI Task Management Integration

This repository contains a Spring Boot API, a FastAPI task-assistant service with optional Gemini generation, a React + Tailwind frontend, and a MySQL schema. The backend accepts JWT-authenticated chat requests, applies an in-memory per-user sliding-window limit (10 per 60 seconds per backend instance), stores chat sessions/messages, and calls FastAPI with `X-Internal-Key`.

For source-based Elastic Beanstalk bundles and AWS deployment guidance, see [deploy/aws/README.md](deploy/aws/README.md). AWS deployments use Redis for shared rate limiting; local development retains in-memory limiting.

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

For an existing database created before account authentication, apply the one-time migration after taking a backup:

```bash
docker compose exec -T mysql mysql -uapp -papp-password-change-me < mysql/migrations/001_create_user_accounts.sql
```

The migration reserves old mock-user IDs as disabled legacy accounts so newly registered accounts cannot inherit access to those old sessions. Those legacy sessions remain inaccessible.

For an existing database that already has the account migration, add task storage:

```bash
docker compose exec -T mysql mysql -uapp -papp-password-change-me < mysql/migrations/002_create_tasks.sql
```

If MySQL is installed directly on your system, run the migration from the repository root with your local MySQL account:

```bash
mysql -h 127.0.0.1 -P 3306 -u root -p secure_genai < mysql/migrations/002_create_tasks.sql
```

Add persisted assistant task proposals with the next migration:

```bash
docker compose exec -T mysql mysql -uapp -papp-password-change-me < mysql/migrations/003_create_ai_pending_actions.sql
```

For a locally installed MySQL server:

```bash
mysql -h 127.0.0.1 -P 3306 -u root -p secure_genai < mysql/migrations/003_create_ai_pending_actions.sql
```

Replace `root` with the database username configured for Spring Boot (the default is `app`). The `-p` option prompts for that account's password.

Add optional project grouping to an existing database:

```bash
docker compose exec -T mysql mysql -uapp -papp-password-change-me < mysql/migrations/004_create_projects.sql
```

For a locally installed MySQL server:

```bash
mysql -h 127.0.0.1 -P 3306 -u root -p secure_genai < mysql/migrations/004_create_projects.sql
```

For databases that already have project support, add the project reference used by assistant proposals:

```bash
docker compose exec -T mysql mysql -uapp -papp-password-change-me < mysql/migrations/005_add_project_ai_actions.sql
```

For a locally installed MySQL server:

```bash
mysql -h 127.0.0.1 -P 3306 -u root -p secure_genai < mysql/migrations/005_add_project_ai_actions.sql
```

## Start FastAPI

In another terminal:

```bash
cd fastapi-genai-service
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
cp -n .env.example .env
# Edit .env and set GENAI_INTERNAL_SECRET and GEMINI_API_KEY.
uvicorn main:app --host 0.0.0.0 --port 8000 --reload
```

Swagger docs are available at [http://localhost:8000/docs](http://localhost:8000/docs). The service fails closed if `GENAI_INTERNAL_SECRET` is unset and returns `503 Service Unavailable` if `GEMINI_API_KEY` is unset. There are no mock answers or sample task records. Get a Gemini key from [Google AI Studio](https://aistudio.google.com/apikey), then restart FastAPI after editing `.env`.

Task scope and model safety policies live in `fastapi-genai-service/guardrails.py`. In local development, `--reload` restarts FastAPI when Python files change; restart Spring Boot after changing its Java files.

When Gemini is configured, queries are limited to 4,000 characters, generated answers to 6,000 characters, and model output to 2,048 tokens. A separate scope check receives only the query; only task- and project-related requests proceed to answer generation with up to 30 of that authenticated account's saved tasks and projects. Other requests are rejected with `422 Unprocessable Entity`, aren't saved to chat history, and appear in the frontend as a toast notification. Internal user and session IDs are not sent to Google, and task and project IDs are replaced with request-scoped references. Gemini calls use `store=false` and safety filters, with blocked requests returning a safe refusal. Do not store sensitive secrets in task or project descriptions. The assistant cites saved tasks for task-grounded answers.

## Start Spring Boot

In another terminal, from the repository root:

```bash
export GENAI_INTERNAL_SECRET='dev-internal-secret-change-me'
export JWT_SECRET='replace-this-with-a-random-secret-at-least-32-bytes-long'
cd spring-boot-backend
mvn spring-boot:run
```

The backend uses `http://localhost:8000` by default, with 5-second connect and 45-second read timeouts. Configure `GENAI_SERVICE_URL`, `GENAI_INTERNAL_SECRET`, `JWT_SECRET`, `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and `SPRING_DATASOURCE_PASSWORD` through the environment for other deployments.

Accounts, projects, and tasks are stored in MySQL with per-user ownership; passwords use BCrypt hashes. Registration requires a valid email address and a password of at least 12 characters. Login returns a signed JWT; `GET /api/auth/me` validates the saved JWT and returns the account profile. Password reset and email verification are not implemented. Never use the committed development secrets in production.

The authenticated task API supports `GET /api/tasks`, `POST /api/tasks`, `PUT /api/tasks/{id}`, and `DELETE /api/tasks/{id}`. Task fields are `title`, optional `description`, `status` (`TODO`, `IN_PROGRESS`, `DONE`), `priority` (`LOW`, `MEDIUM`, `HIGH`), optional ISO `dueDate`, and optional `projectId`. Projects have authenticated `GET /api/projects`, `POST /api/projects`, `PUT /api/projects/{id}`, and `DELETE /api/projects/{id}` endpoints. Deleting a project leaves its tasks intact and unassigned.

The frontend Task board shows overall completion across all tasks, including unassigned tasks, and per-project progress. Tasks can be left unassigned or grouped under an optional project. The board organizes tasks into a three-column Kanban view; move tasks by dragging cards or using the status menu. Open a task card to see its details, task-linked notes, and notes linked to its project.

The authenticated Notes module provides account-owned Markdown pages in a single integrated editor. Headings, emphasis, lists, quotes, code, links, and GFM tables render inline while editing; notes remain stored as Markdown. A note can be unassigned, linked to one saved task, or linked to one project, and linked records are ownership-validated before saving.

In chat, explicitly ask the assistant to create, update, complete, or delete a task, create or delete a project, or assign a saved task to a project (for example, `Create a project called "Project 2" and assign "Task 2" to it`, or `Delete Project 2 and all of its tasks`). Deletion proposals are confirmed separately: deleting a project from chat deletes its assigned tasks, while deleting a project from the project UI leaves tasks saved and unassigned. Project and task assignments are only saved after confirmation. Proposals expire after 15 minutes; updates, deletions, and assignments require an unambiguous saved-record match.

## Start the React frontend

The JavaScript-only React + Tailwind frontend proxies `/api` requests to Spring Boot in development, so it works without extra CORS configuration. Assistant replies support GitHub-flavored Markdown (lists, tables, links, and code); raw HTML is not enabled.

```bash
cd frontend
npm install
npm run dev
```

Open [http://localhost:5173](http://localhost:5173), create an account or sign in, add and organize tasks in **Task board**, and ask the assistant about them. Tasks belong to the signed-in account. The frontend stores the access JWT and selected conversation/page in browser `localStorage` and the URL, so reloads, direct links, and browser back/forward restore the prior view. The backend validates the JWT on startup and rejects expired or invalid tokens. Access tokens expire after one hour by default (configurable with `JWT_EXPIRATION_SECONDS`), after which the user must sign in again. Since browser storage is readable by JavaScript, protect the frontend against XSS and prefer an HttpOnly-cookie refresh flow for a production deployment. For a separately hosted backend, set `VITE_API_BASE_URL` before starting/building the frontend.

## Obtain a test token

Register a test account (the same email can only be registered once):

```bash
curl -sS http://localhost:8080/api/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"email":"planner@example.test","password":"local-development-password"}'
```

For subsequent requests, log in:

```bash
TOKEN=$(curl -sS http://localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"planner@example.test","password":"local-development-password"}' | jq -r '.accessToken')
echo "$TOKEN"
```

`POST /api/auth/register` and `POST /api/auth/login` return the same response shape. Duplicate email returns `409`; invalid credentials return a generic `401`.

## Verification scenarios

### Create tasks and ask grounded questions

Create a real task using the authenticated API:

```bash
curl -i http://localhost:8080/api/tasks \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"title":"Prepare project kickoff","description":"Draft the agenda and confirm attendees","status":"TODO","priority":"HIGH","dueDate":"2026-12-18"}'
```

List your saved tasks:

```bash
curl -sS http://localhost:8080/api/tasks \
  -H "Authorization: Bearer $TOKEN"
```

Then ask about the task list:

```bash
curl -i http://localhost:8080/api/ai/chat \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"query":"What tasks do I have, and what should I prioritize?"}'
```

The reply includes citations for records from your account. The frontend offers the same task operations under **Task board**.

### Chat persistence

```bash
curl -i http://localhost:8080/api/ai/chat \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"query":"Help me plan a focused week. Ask what commitments and constraints you need to know."}'
```

With `GEMINI_API_KEY` configured, expect `200 OK`, a generated `sessionId`, an answer, task citations when saved tasks are relevant, `tokensUsed`, `tasksChanged` (`false` for chat proposals), and `pendingAction` when the assistant proposes a mutation. Mutations require `POST /api/ai/actions/{actionId}/confirm`; use `/cancel` to dismiss a proposal. Without the key, the service returns `503` instead of a fabricated answer. The session, messages, and pending actions are stored in MySQL. To inspect them:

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

Use a fresh account so earlier verification calls do not consume its quota, and configure `GEMINI_API_KEY` so requests can complete successfully. Each request below starts a new session. The first ten should return `200`; the 11th should return `429 Too Many Requests`.

```bash
RATE_EMAIL="rate-$(date +%s)@example.test"
RATE_TOKEN=$(curl -sS http://localhost:8080/api/auth/register \
  -H 'Content-Type: application/json' \
  -d "{\"email\":\"$RATE_EMAIL\",\"password\":\"local-development-password\"}" | jq -r '.accessToken')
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

### 5. Authentication and chat history survive refresh

Sign in through the frontend, create a conversation, then reload the page. The signed-in account and active conversation are restored. To list and reload history through the API:

```bash
curl -sS http://localhost:8080/api/ai/sessions \
  -H "Authorization: Bearer $TOKEN"

SESSION_ID=$(curl -sS http://localhost:8080/api/ai/chat \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"query":"Create a private session"}' | jq -r '.sessionId')

curl -sS "http://localhost:8080/api/ai/sessions/$SESSION_ID" \
  -H "Authorization: Bearer $TOKEN"
```

The frontend's Recent conversations list is loaded from MySQL, and selecting a row retrieves its persisted messages. The selected page and conversation are restored after refresh.

### 6. Users cannot query another user's session

Register a second account:

```bash
TOKEN_2=$(curl -sS http://localhost:8080/api/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"email":"planner-two@example.test","password":"another-local-password"}' | jq -r '.accessToken')

SESSION_ID=$(curl -sS http://localhost:8080/api/ai/chat \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"query":"Create a private session"}' | jq -r '.sessionId')
```

Then try accessing the first account's session as the second:

```bash
curl -i "http://localhost:8080/api/ai/sessions/$SESSION_ID" \
  -H "Authorization: Bearer $TOKEN_2"
```

Expected: `404 Not Found`; the ownership check does not reveal whether another user's session exists.

## Swagger UI

Open [http://localhost:8080/swagger-ui/index.html](http://localhost:8080/swagger-ui/index.html). Create an account with `POST /api/auth/register` or sign in with `POST /api/auth/login`. Click **Authorize** and enter `Bearer <accessToken>`, then use `POST /api/ai/chat` or the `/api/ai/sessions` history endpoints. OpenAPI JSON is at `/v3/api-docs`.
