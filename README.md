# Support Copilot

A support assistant backend built with Java 21, Spring Boot 4.2.1 and Spring AI 2.1.1.
It covers document ingestion and retrieval-augmented generation (RAG), JWT security with tenant
isolation, conversation memory, a tool-calling agent with human approval for refunds, evaluation
and basic observability.

## What works now

- Register and login with `POST /api/auth/register` and `POST /api/auth/login`. The app returns a signed JWT token (valid 60 minutes by default).
- Roles: `CUSTOMER` can ask questions and read documents. `AGENT` and `ADMIN` can also upload and delete documents.
- Tenant isolation: each user belongs to one company (tenant). Users see and search only their own company's documents. Each user creates an account with a company name; the company name becomes the tenant id.
- Upload support documents (PDF, DOCX, TXT, Markdown, HTML) with `POST /api/documents`.
- Text is extracted with Apache Tika, split into token-sized chunks and stored as embeddings in Qdrant.
- Document metadata is stored in PostgreSQL (status, file name, chunk count, size, timestamps).
- Ask questions with `POST /api/chat`. The app retrieves the best matching chunks, sends them to the LLM,
  and returns the answer with citations and sources.
- Delete a document with `DELETE /api/documents/{id}`. Its chunks are removed from Qdrant too.
- Conversation memory: `POST /api/chat` and `POST /api/agent/chat` accept an optional `conversationId`
  (UUID). The last messages of that conversation are added to the prompt, so follow-up questions work.
  Messages are stored in the `chat_messages` table and are scoped to one conversation, tenant and user.
  If `conversationId` is missing, the app creates one and returns it. Send it back with the next question.
- Tool-calling agent: `POST /api/agent/chat` lets the LLM call four tools: `getOrderStatus`,
  `requestRefund`, `createTicket` and `searchKnowledgeBase`. Customers see only their own orders;
  `AGENT` and `ADMIN` see all orders of their company. Another customer's order is reported as not found.
- Human approval for refunds: the agent can only create a refund request with status `PENDING`.
  A human with role `AGENT` or `ADMIN` approves or rejects it with the REST endpoints below.
  No money moves in this project.
- Sample orders: staff can add orders with `POST /api/orders` so the agent has data to use.
- Evaluation: `POST /api/evaluation/run` runs the dataset in `src/main/resources/evaluation/evaluation-set.json`
  against the knowledge base and reports retrieval hit rate and citation accuracy.
- Observability: custom counters and timers (chat outcomes, retrieval and generation time, agent requests,
  tool calls, document ingestion outcomes, refund decisions) are visible at `/actuator/metrics` (ADMIN only).

## Architecture

```
POST /api/documents (MultipartFile)
        |
        v
DocumentIngestionService
  1. validate file type and save metadata (PROCESSING)
  2. DocumentTextExtractor  -> TikaDocumentReader
  3. DocumentChunker        -> TokenTextSplitter + citation metadata
  4. VectorStore.add        -> OpenAI embeddings -> Qdrant
  5. mark metadata READY (or FAILED and remove partial chunks on error)

POST /api/chat
        |
        v
ChatService
  1. optional documentIds filter (validated UUIDs)
  2. VectorStore.similaritySearch (topK, similarity threshold)
  3. build prompt with retrieved context
  4. OpenAiAnswerGenerator -> ChatClient -> answer + sources
  5. save question and answer in chat_messages (scoped to conversation, tenant, user)

POST /api/agent/chat
        |
        v
SupportAgentService
  1. load recent messages of the conversation
  2. build SupportTools for this request (tenant, user, role)
  3. SupportAgent -> ChatClient.tools(tools) -> model decides which tool to call
  4. tools call OrderService / RefundService / TicketService / ChatService
  5. save question and answer in chat_messages

Refund approval (human in the loop)
  agent tool requestRefund -> refund_requests row with status PENDING
  AGENT or ADMIN calls POST /api/refunds/{id}/approve or /reject -> APPROVED or REJECTED
```

## Requirements

- Java 21
- Docker Desktop for PostgreSQL and Qdrant, or hosted PostgreSQL + Qdrant Cloud (optional: the `local` profile needs none of them)
- An OpenAI API key (real profile only)

## Run locally

1. Start PostgreSQL and Qdrant:

   ```bash
   docker compose up -d
   ```

2. Set the OpenAI key (Git Bash):

   ```bash
   export OPENAI_API_KEY=sk-your-key
   ```

   PowerShell: `$env:OPENAI_API_KEY="sk-your-key"`

3. Start the app:

   ```bash
   ./mvnw spring-boot:run
   ```

PostgreSQL and Qdrant must be running before the app starts. The database schema is created or
updated on start (`ddl-auto: update`). The Qdrant collection is created at startup when it is missing
(`initialize-schema: true`, 1536 dimensions). If Qdrant is down, startup fails at this step.

### Run without Docker or an OpenAI key (local profile)

The `local` profile starts the app with an in-memory H2 database and fake AI beans
(`com.supportcopilot.local`). It needs no Docker, no Qdrant and no API key:

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

In this profile:

- H2 replaces PostgreSQL (`application-local.yml`). All data is lost when the app stops.
- The fake chat model returns fixed demo text, not a real AI answer. For normal chat it returns
  the same text every time. For `POST /api/agent/chat` it picks one real tool from keywords in
  the question and puts the tool result into its answer:
  - An order number like `ORD-1001` with words like "order" or "status" calls `getOrderStatus`.
  - The word "refund" with an order number calls `requestRefund`. It creates a `PENDING` request.
    Approve or reject it with the refund endpoints.
  - The word "ticket" (or "human agent") calls `createTicket`.
  - Words like "policy", "return", "how long" or "faq" call `searchKnowledgeBase`.
  - Other questions get the fixed text and a hint with example questions.
- The fake vector store uses word-hash embeddings instead of OpenAI embeddings and keeps chunks
  in memory. Retrieval uses word-overlap similarity, so chat can return sources from uploaded documents.
- The `similarity-threshold` is `0.0`, so every uploaded chunk is a possible match.

All endpoints are the same as in the real profile. Use the real profile above for real answers.

Demo accounts and demo data are created on startup in the `local` profile only. The real profile
is not changed and creates no demo data.

| Role | Email | Password |
|------|-------|----------|
| ADMIN | `admin@demo.local` | `demo12345` |
| AGENT | `agent@demo.local` | `demo12345` |

Both accounts belong to the tenant `demo-company` (company `Demo Company`). The seed also creates
the order `ORD-1001` for `customer@demo.local` and one `PENDING` refund request for that order,
so you can try `GET /api/refunds`, approve it and reject it.

To try the endpoints in the local profile:

```bash
# Login as the demo admin (gives a token with role ADMIN)
TOKEN=$(curl -s -X POST http://127.0.0.1:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"admin@demo.local","password":"demo12345"}' \
  | sed -E 's/.*"token":"([^"]+)".*/\1/')

# Upload a document
curl -s -X POST http://127.0.0.1:8080/api/documents \
  -H "Authorization: Bearer $TOKEN" -H "Expect:" -F "file=@samples/returns-policy.md"

# Chat with the uploaded documents
curl -s -X POST http://127.0.0.1:8080/api/chat \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"question":"How long do I have to return an item?"}'

# List refunds, then approve the pending request
curl -s http://127.0.0.1:8080/api/refunds -H "Authorization: Bearer $TOKEN"
curl -s -X POST http://127.0.0.1:8080/api/refunds/<id>/approve \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" -d '{"note":"OK"}'

# Run the evaluation (needs an uploaded document and the ADMIN role)
curl -s -X POST http://127.0.0.1:8080/api/evaluation/run -H "Authorization: Bearer $TOKEN"
```

### Local test page (browser)

The `local` profile also serves a test dashboard at `http://localhost:8080/`. In the real
profile this page does not exist and `/` still needs a token.

The page opens with a login card filled with the demo admin (`admin@demo.local` / `demo12345`).
After login you get a dashboard with a sidebar and five views:

- **Documents**: upload a file (pdf, docx, txt, md, html) and reload the document list.
- **Agent Chat**: chat bubbles with quick-action chips (order lookup, request refund, create
  ticket, knowledge base). A chip sends its question immediately. Press Enter to send and
  Shift + Enter for a new line. Each message has a Copy button, and each answer has
  helpful / not helpful buttons.
- **Document Chat**: ask questions against uploaded documents and see the numbered sources.
  It has the same shortcuts and message buttons as Agent Chat.
- **Refunds**: load refund requests. Approve or reject opens a confirmation box first, with
  an optional decision note.
- **Evaluation**: run the sample questions. It shows a warning when no document is uploaded.
  After a run, use the JSON, CSV or Markdown buttons to download the report.

Every button shows a loading state and a success or error toast. The page files are
`index.html`, `base.css`, `app.css`, `app-core.js`, `app-views.js` and `app-admin.js` in
`src/main/resources/static-local/`. The page calls the same API endpoints as the curl steps
above.

To change the demo accounts or turn the seed off, edit `app.local.seed.*` in
`application-local.yml` (or override the values on the command line). Set
`app.local.seed.enabled=false` to start with an empty database.

## Try the API

Register a user (company name becomes the tenant id):

```bash
curl -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email":"agent@acme.com","password":"secret123","displayName":"Acme Agent","company":"Acme Corp"}'
```

Save the `token` from the response, then send it on every other request:

```bash
export TOKEN=paste-token-here
```

Upload the sample policy (needs `AGENT` or `ADMIN` role):

```bash
curl -X POST http://localhost:8080/api/documents \
  -H "Authorization: Bearer $TOKEN" \
  -F "file=@samples/returns-policy.md"
```

Response (201):

```json
{
  "id": "6f1c...",
  "fileName": "returns-policy.md",
  "contentType": "text/markdown",
  "status": "READY",
  "chunkCount": 1,
  "sizeBytes": 612,
  "createdAt": "2026-12-18T10:00:00Z",
  "failureReason": null
}
```

Ask a question:

```bash
curl -X POST http://localhost:8080/api/chat \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"question": "How long do I have to return an item?"}'
```

Search only selected documents (optional):

```bash
curl -X POST http://localhost:8080/api/chat \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"question": "When are refunds issued?", "documentIds": ["6f1c..."]}'
```

Continue a conversation (reuse the `conversationId` from the last response):

```bash
curl -X POST http://localhost:8080/api/chat \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"question": "What about gift cards?", "conversationId": "22222222-2222-2222-2222-222222222222"}'
```

Add a sample order (needs `AGENT` or `ADMIN` role):

```bash
curl -X POST http://localhost:8080/api/orders \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"orderNumber":"ORD-1001","customerEmail":"darshan@example.com","itemName":"Wireless Headphones","status":"DELIVERED","totalAmount":129.99,"currency":"USD"}'
```

Ask the agent (the customer email in the token must match the order's `customerEmail` for a `CUSTOMER`):

```bash
curl -X POST http://localhost:8080/api/agent/chat \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"question": "Can you check order ORD-1001 and request a refund? It arrived broken."}'
```

List refund requests and approve one (needs `AGENT` or `ADMIN` role):

```bash
curl http://localhost:8080/api/refunds -H "Authorization: Bearer $TOKEN"

curl -X POST http://localhost:8080/api/refunds/<refund-id>/approve \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"note": "Approved per returns policy"}'
```

Run the evaluation (needs `ADMIN` role and uploaded `returns-policy.md`):

```bash
curl -X POST http://localhost:8080/api/evaluation/run -H "Authorization: Bearer $TOKEN"
```

The report shows `totalQuestions`, `retrievalHits`, `retrievalHitRate`, `citations`, `validCitations`,
`citationAccuracy` and per-question results. A citation is valid when the `[n]` reference exists and
the matching source snippet (or file name) contains the expected keyword for that question.

Read metrics (needs `ADMIN` role):

```bash
curl http://localhost:8080/actuator/metrics -H "Authorization: Bearer $TOKEN"
curl http://localhost:8080/actuator/metrics/support.copilot.chat.requests -H "Authorization: Bearer $TOKEN"
```

Other endpoints:

| Method | Path | Who | Purpose |
| --- | --- | --- | --- |
| `POST` | `/api/auth/register` | public | Create a `CUSTOMER` account in a company, get a token |
| `POST` | `/api/auth/login` | public | Log in, get a token |
| `POST` | `/api/documents` | `AGENT`, `ADMIN` | Upload and ingest a document (multipart field: `file`) |
| `GET` | `/api/documents` | any user | List documents of your company, newest first |
| `GET` | `/api/documents/{id}` | any user | Get one document of your company |
| `DELETE` | `/api/documents/{id}` | `AGENT`, `ADMIN` | Delete document metadata and its vectors |
| `POST` | `/api/chat` | any user | Ask a question, get an answer with sources and `conversationId` |
| `POST` | `/api/agent/chat` | any user | Ask the tool-calling agent, get an answer and `conversationId` |
| `POST` | `/api/orders` | `AGENT`, `ADMIN` | Add a sample order |
| `GET` | `/api/orders` | `AGENT`, `ADMIN` | List orders of your company |
| `GET` | `/api/refunds` | `AGENT`, `ADMIN` | List refund requests of your company |
| `POST` | `/api/refunds/{id}/approve` | `AGENT`, `ADMIN` | Approve a `PENDING` refund request |
| `POST` | `/api/refunds/{id}/reject` | `AGENT`, `ADMIN` | Reject a `PENDING` refund request |
| `POST` | `/api/evaluation/run` | `ADMIN` | Run the evaluation set and get the report |
| `GET` | `/actuator/health` | public | Health check |
| `GET` | `/actuator/metrics` | `ADMIN` | List metric names |
| `GET` | `/actuator/metrics/{name}` | `ADMIN` | Read one metric |

Notes:
- All endpoints except register, login and health need `Authorization: Bearer <token>`.
- Each chunk stores `tenantId`. Every search has a Qdrant filter `tenantId == '<company>'`, so one company can never see another company's data.
- New users always get the `CUSTOMER` role. To make an agent or admin for now, update the `role` column of `app_users` in PostgreSQL.
- Anyone can register with any company name in this phase. A real product would use invite codes or an admin-created company.

## Configuration

Edit `src/main/resources/application.yml` or set environment variables:

| Variable | Default | Purpose |
| --- | --- | --- |
| `OPENAI_API_KEY` | required | OpenAI API key |
| `OPENAI_CHAT_MODEL` | `gpt-4o-mini` | Chat model. GPT-5 models reject `temperature`; remove that line in `application.yml` if you use one. |
| `DB_URL` | `jdbc:postgresql://localhost:5432/support_copilot` | PostgreSQL URL |
| `DB_USERNAME` | `support` | PostgreSQL user |
| `DB_PASSWORD` | `support` | PostgreSQL password |
| `QDRANT_HOST` | `localhost` | Qdrant host |
| `QDRANT_PORT` | `6334` | Qdrant gRPC port |
| `QDRANT_API_KEY` | empty | Qdrant API key. Set it for Qdrant Cloud; leave empty for local Qdrant. |
| `QDRANT_COLLECTION` | `support_copilot` | Qdrant collection name |
| `QDRANT_USE_TLS` | `false` | Set `true` for Qdrant Cloud |
| `JWT_SECRET` | dev secret | Signs login tokens. Must be at least 32 characters. Change it in real use. |
| `JWT_TTL_MINUTES` | `60` | Token lifetime in minutes |
| `MEMORY_MAX_MESSAGES` | `10` | Number of earlier messages sent to the model with each question (under `app.memory.max-messages`) |

The embedding model is fixed to `text-embedding-3-small` (1536 dimensions) to match the Qdrant
collection size. If you change it, also change `spring.ai.vectorstore.qdrant.dimensions` and recreate
the collection.

RAG settings under `app.rag` in `application.yml`:

- `chunk-size: 500` tokens, `chunk-overlap: 50` tokens
- `top-k: 5` chunks per question
- `similarity-threshold: 0.5`

## Design choices to explain in an interview

1. **Citation metadata on every chunk.** Each chunk stores `documentId`, `fileName`, `chunkIndex`
   and `totalChunks`. The same metadata supports citations and filtered search.
2. **No-answer path.** If retrieval returns no chunk above the similarity threshold, the app returns
   a fixed message and does not call the LLM. This saves cost and avoids guesses.
3. **Prompt-injection guard.** The system prompt tells the model to use only the context and to ignore
   instructions inside the context. File types and size are limited.
4. **Failure handling.** A failed ingestion marks the document `FAILED` with a reason and removes any
   partially stored vectors. Metadata is deleted only after vectors are removed.
5. **Testable LLM boundary.** `AnswerGenerator` wraps `ChatClient`, and `SupportAgent` wraps the
tool-calling agent call, so RAG and agent logic are tested without OpenAI.
6. **Memory is scoped and bounded.** `chat_messages` reads and writes use conversation id,
   tenant id and user id together. Only the last N messages go into the prompt.
7. **Tools carry the caller's identity.** `SupportTools` is created per request with the tenant,
   user and role, so a tool cannot read another tenant's data. Another customer's order looks like
   a missing order.
8. **Human approval for refunds.** The agent can only create a `PENDING` request. A person with
   `AGENT` or `ADMIN` role must approve or reject it. The decision is stored with who and when.

## Tests

```bash
./mvnw test
```

The unit tests cover chunking, ingestion (Tika text extraction, success, failure cleanup, delete order),
RAG (source mapping, no-answer path, document filter, invalid ID rejection, tenant filter, history in
prompt, memory save), auth (register, hashed password, signed JWT claims, login, wrong password,
duplicate email), memory (order, limit, truncation, conversation id validation), tools (order status,
refund request, duplicate pending, ticket, knowledge base), refunds (create, approve, reject, decide
twice, other tenant), the agent service (prompt, history, fallback answer, error metric) and evaluation
(hit rate, citation accuracy, zero cases) with mocked Qdrant/OpenAI and an in-memory database.
There are 47 tests.
`SupportCopilotApplicationTests` starts the full Spring context with H2 in place of PostgreSQL and
mocked `ChatModel`, `EmbeddingModel`, `VectorStore` and `QdrantClient` beans. It checks bean wiring,
property binding, table creation, the evaluation dataset load and a memory round trip with tenant and
user isolation, without Docker, Qdrant or an API key.

## Not tested live yet

- The tests use mocks and H2. The app has not been run against real PostgreSQL, Qdrant and OpenAI
  yet. The `local` profile was run and tested with fake models. Real tool calling by the model depends
  on the OpenAI model you choose.
- Refunds do not move money. They only store a `PENDING`, `APPROVED` or `REJECTED` status.
- Orders are sample rows in the `orders` table, not a real shop system.
- Anyone can register with any company name. A real product would use invite codes or an
  admin-created company.

## Next steps

1. ~~JWT security with roles (`CUSTOMER`, `AGENT`, `ADMIN`) and tenant isolation on chunks and queries.~~ Done.
2. ~~Conversation memory in PostgreSQL.~~ Done.
3. ~~Tool-calling agent: order status, refund request, ticket creation, with human approval for refunds.~~ Done.
4. ~~Evaluation set (retrieval hit rate, citation accuracy) and observability.~~ Done.
5. Start the app with Docker Compose and an OpenAI key, upload `samples/returns-policy.md`, add a
   sample order, then run the agent, the refund approval flow and the evaluation once for real.
