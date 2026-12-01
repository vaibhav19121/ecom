# Graph Report - ecom  (2026-11-30)

## Corpus Check
- Corpus is ~4,601 words - fits in a single context window. You may not need a graph.

## Summary
- 374 nodes · 726 edges · 18 communities (9 shown, 9 thin omitted)
- Extraction: 96% EXTRACTED · 4% INFERRED · 0% AMBIGUOUS · INFERRED: 31 edges (avg confidence: 0.85)
- Token cost: 58,942 input · 0 output

## Community Hubs (Navigation)
- Chat Persistence Entities
- PDF Ingestion & Chat Service
- Auth API & DTOs
- Security & AI Config
- Docker Compose Setup
- Conversations & Pagination
- Exception Handling
- JWT Auth Filter
- User Entity
- RUN.md Runbook Concepts
- AI Streaming Service
- Ingestion Status Enum
- Application Tests
- Application Bootstrap
- Create Conversation Response
- Maven Project Coordinates
- User CRUD Endpoint

## God Nodes (most connected - your core abstractions)
1. `ChatMessage` - 25 edges
2. `Conversation` - 23 edges
3. `User` - 23 edges
4. `PageResponse` - 16 edges
5. `MessageSource` - 15 edges
6. `PdfChatController` - 14 edges
7. `AuthResponse` - 14 edges
8. `PdfChatService` - 12 edges
9. `ApiResponse` - 11 edges
10. `ConversationRepository` - 11 edges

## Surprising Connections (you probably didn't know these)
- `PdfChatController` --references--> `PdfChatController`  [INFERRED]
  RUN.md → src/main/java/com/app/ecom/controller/PdfChatController.java
- `SecurityConfig` --references--> `JwtAuthenticationFilter`  [EXTRACTED]
  src/main/java/com/app/ecom/config/SecurityConfig.java → src/main/java/com/app/ecom/security/JwtAuthenticationFilter.java
- `AuthController` --references--> `AuthService`  [EXTRACTED]
  src/main/java/com/app/ecom/controller/AuthController.java → src/main/java/com/app/ecom/service/AuthService.java
- `ChatMessage` --references--> `Conversation`  [EXTRACTED]
  src/main/java/com/app/ecom/entity/ChatMessage.java → src/main/java/com/app/ecom/entity/Conversation.java
- `ChatMessageRepository` --references--> `ChatMessage`  [EXTRACTED]
  src/main/java/com/app/ecom/repository/ChatMessageRepository.java → src/main/java/com/app/ecom/entity/ChatMessage.java

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **RAG PDF Chat Request Flow** — run_api_upload, run_api_conversation, run_api_stream, run_pgvector_store, run_openrouter [INFERRED 0.85]
- **Runtime Configuration and Deployment** — run_env_configuration, run_spring_datasource_env, run_docker_compose_deployment, run_local_app_docker_db [EXTRACTED 1.00]

## Communities (18 total, 9 thin omitted)

### Community 0 - "Chat Persistence Entities"
Cohesion: 0.06
Nodes (12): ChatMessage, MessageSource, MessageRole, ASSISTANT, SYSTEM, USER, MessageStatus, CANCELLED (+4 more)

### Community 1 - "PDF Ingestion & Chat Service"
Cohesion: 0.09
Nodes (8): PdfChatController, ChatMessageRepository, ConversationRepository, ChatHistoryService, ConversationService, PdfChatService, PdfIngestionService, ByteArrayResource

### Community 2 - "Auth API & DTOs"
Cohesion: 0.09
Nodes (6): AuthController, AuthResponse, ChatSource, ChatStreamEvent, LoginRequest, RegisterRequest

### Community 3 - "Security & AI Config"
Cohesion: 0.11
Nodes (5): AIConfig, SecurityConfig, UserDetailsConfig, UserRepository, AuthService

### Community 4 - "Docker Compose Setup"
Cohesion: 0.06
Nodes (32): build, container_name, depends_on, environment, ports, context, dockerfile, postgres (+24 more)

### Community 6 - "Exception Handling"
Cohesion: 0.13
Nodes (5): AiServiceException, GlobalExceptionHandler, ResourceNotFoundException, ApiResponse, CreateConversationRequest

### Community 8 - "User Entity"
Cohesion: 0.12
Nodes (4): User, Role, ADMIN, USER

### Community 9 - "RUN.md Runbook Concepts"
Cohesion: 0.15
Nodes (18): GET /api/ai/chat (chat history), /api/ai/conversation (create/list conversations), POST /api/ai/{conversationId}/stream (SSE question answering), POST /api/ai/upload (PDF upload, max 20MB), Automatic Schema Creation (ddl-auto=update, initialize-schema=true), Option A: Docker Compose Deployment, .env Environment Variables (OPENROUTER_API_KEY, DB_USERNAME, DB_PASSWORD), Example Flow: Upload, Create Conversation, Ask (+10 more)

### Community 12 - "Ingestion Status Enum"
Cohesion: 0.33
Nodes (5): IngestionStatus, COMPLETED, FAILED, PENDING, PROCESSING

## Ambiguous Edges - Review These
- `/api/ai/conversation (create/list conversations)` → `Hardcoded User Id (12)`  [AMBIGUOUS]
  RUN.md · relation: references

## Knowledge Gaps
- **20 isolated node(s):** `com.app:ecom`, `PENDING`, `PROCESSING`, `COMPLETED`, `FAILED` (+15 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 143 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **9 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `PdfChatController` connect `PDF Ingestion & Chat Service` to `RUN.md Runbook Concepts`, `AI Streaming Service`, `Conversations & Pagination`, `Exception Handling`?**
  _High betweenness centrality (0.096) - this node is a cross-community bridge._
- **What connects `com.app:ecom`, `PENDING`, `PROCESSING` to the rest of the system?**
  _20 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Chat Persistence Entities` be split into smaller, more focused modules?**
  _Cohesion score 0.06376811594202898 - nodes in this community are weakly interconnected._
- **Why does `User` connect `User Entity` to `Chat Persistence Entities`, `PDF Ingestion & Chat Service`, `Auth API & DTOs`, `Security & AI Config`, `Conversations & Pagination`, `Exception Handling`, `JWT Auth Filter`, `AI Streaming Service`?**
  _High betweenness centrality (0.095) - this node is a cross-community bridge._
- **Should `PDF Ingestion & Chat Service` be split into smaller, more focused modules?**
  _Cohesion score 0.09302325581395349 - nodes in this community are weakly interconnected._
- **Why does `ChatMessage` connect `Chat Persistence Entities` to `PDF Ingestion & Chat Service`, `Auth API & DTOs`, `Conversations & Pagination`?**
  _High betweenness centrality (0.084) - this node is a cross-community bridge._

### Low-confidence Hints
_AMBIGUOUS edges — the extractor was unsure. Verify before acting on these._

- **What is the exact relationship between `/api/ai/conversation (create/list conversations)` and `Hardcoded User Id (12)`?**
  _Edge tagged AMBIGUOUS (relation: references) - confidence is low._