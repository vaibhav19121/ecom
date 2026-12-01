# Graph Report - ecom  (2026-12-01)

## Corpus Check
- 74 files · ~8,769 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 9 file(s) not represented in the graph (top: (none) 6, .properties 2, .cmd 1)

## Summary
- 645 nodes · 1442 edges · 38 communities (16 shown, 22 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 101 edges (avg confidence: 0.85)
- Token cost: 58,942 input · 0 output

## Graph Freshness
- Built from commit: `7c3d14ce`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- ChatMessage
- PdfChatService.java
- lombok.AllArgsConstructor
- SecurityConfig.java
- Docker Compose Setup
- Conversation
- AuthController.java
- lombok.RequiredArgsConstructor
- User Entity
- RUN.md Runbook Concepts
- PdfChatController.java
- Ingestion Status Enum
- Application Tests
- Application Bootstrap
- Create Conversation Response
- Maven Project Coordinates
- User CRUD Endpoint
- Product
- Role
- ProductCategory
- org.springframework.data.domain.Page
- ProductSpecifications.java
- ProductAvailability
- lombok.Getter
- ProductService.java
- ProductStatus
- ConversationRepository
- ProductSort
- PageResponse
- RegisterRequest.java
- AuthResponse
- .register
- TokenHasher.java
- RevokedToken
- ProductSpec
- MessageStatus
- MessageRole

## God Nodes (most connected - your core abstractions)
1. `Product` - 46 edges
2. `ChatMessage` - 23 edges
3. `Role` - 22 edges
4. `RefreshToken` - 20 edges
5. `Conversation` - 20 edges
6. `ProductCategory` - 18 edges
7. `AuthResponse` - 17 edges
8. `RefreshTokenService` - 17 edges
9. `AuthService` - 17 edges
10. `UserRepository` - 16 edges

## Surprising Connections (you probably didn't know these)
- `PdfChatController` --references--> `PdfChatController`  [INFERRED]
  RUN.md → src/main/java/com/app/ecom/controller/PdfChatController.java
- `AdminUserController` --references--> `UserAdminService`  [EXTRACTED]
  src/main/java/com/app/ecom/controller/AdminUserController.java → src/main/java/com/app/ecom/service/UserAdminService.java
- `AuthController` --references--> `RefreshTokenService`  [EXTRACTED]
  src/main/java/com/app/ecom/controller/AuthController.java → src/main/java/com/app/ecom/security/RefreshTokenService.java
- `AuthController` --references--> `AuthService`  [EXTRACTED]
  src/main/java/com/app/ecom/controller/AuthController.java → src/main/java/com/app/ecom/service/AuthService.java
- `ProductController` --references--> `ProductService`  [EXTRACTED]
  src/main/java/com/app/ecom/controller/ProductController.java → src/main/java/com/app/ecom/service/ProductService.java

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **Runtime Configuration and Deployment** — run_env_configuration, run_spring_datasource_env, run_docker_compose_deployment, run_local_app_docker_db [EXTRACTED 1.00]
- **RAG PDF Chat Request Flow** — run_api_upload, run_api_conversation, run_api_stream, run_pgvector_store, run_openrouter [INFERRED 0.85]

## Communities (38 total, 22 thin omitted)

### Community 3 - "SecurityConfig.java"
Cohesion: 0.05
Nodes (6): AIConfig, OpenApiConfig, SecurityConfig, UserDetailsConfig, JwtAuthenticationFilter, JwtService

### Community 4 - "Docker Compose Setup"
Cohesion: 0.06
Nodes (35): build, container_name, depends_on, environment, ports, context, dockerfile, postgres (+27 more)

### Community 6 - "AuthController.java"
Cohesion: 0.08
Nodes (6): AiServiceException, GlobalExceptionHandler, ResourceNotFoundException, AuthController, ProductController, RefreshTokenCookies

### Community 7 - "lombok.RequiredArgsConstructor"
Cohesion: 0.06
Nodes (13): InvalidRefreshTokenException, AdminBootstrap, RefreshResponse, RefreshToken, RefreshTokenRepository, RevokedTokenRepository, UserRepository, RefreshTokenService (+5 more)

### Community 9 - "RUN.md Runbook Concepts"
Cohesion: 0.15
Nodes (18): GET /api/ai/chat (chat history), /api/ai/conversation (create/list conversations), POST /api/ai/{conversationId}/stream (SSE question answering), POST /api/ai/upload (PDF upload, max 20MB), Automatic Schema Creation (ddl-auto=update, initialize-schema=true), Option A: Docker Compose Deployment, .env Environment Variables (OPENROUTER_API_KEY, DB_USERNAME, DB_PASSWORD), Example Flow: Upload, Create Conversation, Ask (+10 more)

### Community 10 - "PdfChatController.java"
Cohesion: 0.08
Nodes (5): ApiResponse, PdfChatController, AiService, PdfIngestionService, ByteArrayResource

### Community 12 - "Ingestion Status Enum"
Cohesion: 0.33
Nodes (5): IngestionStatus, COMPLETED, FAILED, PENDING, PROCESSING

### Community 19 - "Role"
Cohesion: 0.13
Nodes (6): AdminUserController, UpdateRoleRequest, UserResponse, Role, ADMIN, USER

### Community 20 - "ProductCategory"
Cohesion: 0.17
Nodes (7): ProductSearchCriteria, ProductCategory, ACCESSORIES, BATTERIES, CHARGERS, CHARGING_STATIONS, SPARE_PARTS

### Community 23 - "ProductAvailability"
Cohesion: 0.19
Nodes (6): ProductDetailResponse, Spec, ProductAvailability, IN_STOCK, OUT_OF_STOCK, PRE_ORDER

### Community 25 - "ProductService.java"
Cohesion: 0.30
Nodes (5): ProductListResponse, FacetCount, Facets, ProductSummaryResponse, ProductService

### Community 26 - "ProductStatus"
Cohesion: 0.23
Nodes (5): ProductStatus, ARCHIVED, DRAFT, PUBLISHED, ProductRepository

### Community 27 - "ConversationRepository"
Cohesion: 0.29
Nodes (4): CreateConversationRequest, ConversationRepository, ChatHistoryService, ConversationService

### Community 28 - "ProductSort"
Cohesion: 0.27
Nodes (6): ProductSort, NEWEST, POPULAR, PRICE_ASC, PRICE_DESC, TOP_RATED

### Community 36 - "MessageStatus"
Cohesion: 0.33
Nodes (5): MessageStatus, CANCELLED, COMPLETED, FAILED, PENDING

### Community 37 - "MessageRole"
Cohesion: 0.40
Nodes (4): MessageRole, ASSISTANT, SYSTEM, USER

## Ambiguous Edges - Review These
- `/api/ai/conversation (create/list conversations)` → `Hardcoded User Id (12)`  [AMBIGUOUS]
  RUN.md · relation: references

## Knowledge Gaps
- **36 isolated node(s):** `com.app:ecom`, `IN_STOCK`, `OUT_OF_STOCK`, `PRE_ORDER`, `ACCESSORIES` (+31 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 207 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **22 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Product` connect `Product` to `ProductSpec`, `ProductCategory`, `ProductSpecifications.java`, `ProductAvailability`, `lombok.Getter`, `ProductService.java`, `ProductStatus`?**
  _High betweenness centrality (0.107) - this node is a cross-community bridge._
- **What connects `com.app:ecom`, `IN_STOCK`, `OUT_OF_STOCK` to the rest of the system?**
  _36 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `ChatMessage` be split into smaller, more focused modules?**
  _Cohesion score 0.11578947368421053 - nodes in this community are weakly interconnected._
- **Why does `PdfChatController` connect `PdfChatController.java` to `RUN.md Runbook Concepts`, `AuthController.java`, `lombok.RequiredArgsConstructor`?**
  _High betweenness centrality (0.065) - this node is a cross-community bridge._
- **Should `PdfChatService.java` be split into smaller, more focused modules?**
  _Cohesion score 0.1437908496732026 - nodes in this community are weakly interconnected._
- **Why does `RefreshToken` connect `lombok.RequiredArgsConstructor` to `lombok.Getter`, `User Entity`?**
  _High betweenness centrality (0.050) - this node is a cross-community bridge._

### Low-confidence Hints
_AMBIGUOUS edges — the extractor was unsure. Verify before acting on these._

- **What is the exact relationship between `/api/ai/conversation (create/list conversations)` and `Hardcoded User Id (12)`?**
  _Edge tagged AMBIGUOUS (relation: references) - confidence is low._