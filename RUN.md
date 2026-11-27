# Running the Project

Spring Boot 4 (Java 17) app with Spring AI: upload a PDF, then chat with it using RAG
(OpenRouter for chat + embeddings, PostgreSQL + pgvector as the vector store).

## Prerequisites

- JDK 17+
- Docker & Docker Compose (for PostgreSQL/pgvector, or for running everything in containers)
- An [OpenRouter](https://openrouter.ai) API key

## 1. Configure environment variables

Create a `.env` file in the project root (it is git-ignored):

```env
OPENROUTER_API_KEY=your_openrouter_api_key
DB_USERNAME=postgres
DB_PASSWORD=your_password
```

## 2. Run

### Option A: Everything with Docker Compose

The Dockerfile copies the built jar, so build it first:

```bash
./mvnw clean package -DskipTests
docker compose up --build
```

The app is available at http://localhost:8080 and PostgreSQL at `localhost:5432`.

### Option B: App locally, database in Docker

1. Start only PostgreSQL (pgvector image):

   ```bash
   docker compose up -d postgres
   ```

2. Export the variables required by `application.properties` and start the app:

   ```bash
   export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/springdb
   export SPRING_DATASOURCE_USERNAME=postgres        # same as DB_USERNAME
   export SPRING_DATASOURCE_PASSWORD=your_password   # same as DB_PASSWORD
   export OPENROUTER_API_KEY=your_openrouter_api_key

   ./mvnw spring-boot:run
   ```

   Or run the packaged jar:

   ```bash
   ./mvnw clean package -DskipTests
   java -jar target/ecom-0.0.1-SNAPSHOT.jar
   ```

> In an IDE, set the same four environment variables in the run configuration.

Tables (JPA) and the pgvector schema are created automatically on first start
(`ddl-auto=update`, `initialize-schema=true`).

## 3. API

Base URL: `http://localhost:8080`

| Method | Endpoint | Description |
| ------ | -------- | ----------- |
| POST | `/api/ai/upload` | Upload a PDF (multipart, field `file`, max 20MB). Returns a `documentId`. |
| POST | `/api/ai/conversation` | Create a conversation. Body: `{"title": "My chat"}` |
| GET | `/api/ai/conversation?user_id=12` | List conversations for a user |
| POST | `/api/ai/{conversationId}/stream` | Ask a question (SSE stream). Body: `{"documentId": "...", "question": "..."}` |
| GET | `/api/ai/chat?conversationId=<uuid>` | Get chat history |
| GET/POST | `/api/user` | List / create users |
| GET/DELETE | `/api/user/{id}` | Get / delete a user |

> The user id is currently hardcoded to `12` in `PdfChatController`.

### Example flow

```bash
# 1. Upload a PDF
curl -F "file=@document.pdf" http://localhost:8080/api/ai/upload

# 2. Create a conversation
curl -X POST http://localhost:8080/api/ai/conversation \
  -H "Content-Type: application/json" -d '{"title":"My chat"}'

# 3. Ask a question (use the ids returned above)
curl -N -X POST http://localhost:8080/api/ai/<conversationId>/stream \
  -H "Content-Type: application/json" \
  -d '{"documentId":"<documentId>","question":"Summarize this document"}'
```

## Troubleshooting

- **`Could not resolve placeholder 'SPRING_DATASOURCE_URL'`**: the environment variables in step 2B are not set.
- **Connection refused on 5432**: make sure the `postgres` container is healthy (`docker compose ps`).
- **Port already in use**: stop any local PostgreSQL on 5432 or another app on 8080.
- **`Dockerfile` fails on `COPY target/*.jar`**: run `./mvnw clean package -DskipTests` first.

## Stop

```bash
docker compose down        # keep data
docker compose down -v     # also delete the database volume
```
