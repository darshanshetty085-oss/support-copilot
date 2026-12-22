# Darshan Shetty

Aspiring Software Engineer | Java Backend Developer
Mumbai, Maharashtra | 9324376873 | shettydarshan797@gmail.com

## PROFESSIONAL SUMMARY

Java backend developer with a strong foundation in Core Java, Object-Oriented Programming (OOP),
JDBC, and SQL. Focused on backend development and building secure, efficient applications.
Built a Spring Boot + Spring AI backend project (Support Copilot) with retrieval-augmented
generation (RAG), JWT security with multi-tenant isolation, conversation memory, a tool-calling
AI agent with human approval, and evaluation metrics. Quick learner with strong problem-solving
skills and hands-on experience developing web-based projects.

## SKILLS

- **Languages:** Java, SQL, JavaScript, HTML5, CSS
- **Frameworks / Libraries:** Spring Boot, Spring AI, Spring Security (JWT), Spring Data JPA, Node.js, Servlets/JSP
- **Databases:** PostgreSQL, MySQL, Qdrant (vector database), H2
- **Backend Concepts:** REST APIs, RAG (Retrieval-Augmented Generation), LLM integration, OpenAI API, Tool calling / AI agents, Authentication and authorization, Multi-tenant data isolation, Docker, JDBC, OOP
- **Tools:** Maven, Git, Postman / cURL, Micrometer / Spring Boot Actuator
- **Soft Skills:** Communication | Teamwork | Problem Solving | Adaptability
- **Languages:** English | Hindi | Kannada

## PROJECTS

### Support Copilot – AI Support Assistant (2026) – Java
- Built a Spring Boot and Spring AI backend that answers customer support questions only from the company's own uploaded documents (RAG).
- Implemented document upload for PDF, DOCX, TXT, Markdown and HTML files: extracted text with Apache Tika, split it into 500-token chunks, and stored the embeddings in Qdrant (vector database).
- Stored document status, file name, chunk count and timestamps in PostgreSQL using Spring Data JPA.
- Built a chat endpoint that finds the top 5 matching chunks, sends them to the OpenAI model, and returns the answer with source citations. Added document filtering, document delete, a no-answer path, and cleanup of partial data when an upload fails.
- Added JWT login and registration with BCrypt password hashing and three roles (`CUSTOMER`, `AGENT`, `ADMIN`). Every chunk and every query is filtered by the user's company (tenant), so one company never sees another company's data.
- Added conversation memory in PostgreSQL (`chat_messages`), scoped to one conversation, company and user, so follow-up questions work. Only the last 10 messages go into the prompt.
- Built a tool-calling agent (Spring AI `ChatClient.tools`) with four tools: order status, refund request, support ticket and knowledge base search. Each tool carries the caller's identity. Refunds need human approval: the agent can only create a `PENDING` request, and an `AGENT` or `ADMIN` approves or rejects it.
- Added an evaluation endpoint that runs a sample question set and reports retrieval hit rate and citation accuracy. Added custom metrics (chat outcomes, retrieval and generation time, agent requests, tool calls, document ingestion, refund decisions) on Spring Boot Actuator (ADMIN only).
- Added a local profile with H2 and fake AI beans, plus a browser dashboard (login, documents, agent chat, document chat, refunds, evaluation with JSON/CSV/Markdown export). It runs without Docker or an OpenAI key.
- Wrote 47 automated tests (JUnit 5 + Mockito), including a test that starts the full Spring app with mocked AI beans, without Docker or an API key.
- Added a Docker Compose file for PostgreSQL and Qdrant.

### Tourist Guide Chatbot (2025 – 2026)
- Developed a web-based chatbot application to assist tourists with travel-related information using Java-based backend technologies.
- Built the chatbot using Java (Servlets/JSP), HTML, CSS, JavaScript, and MySQL.
- Implemented text and voice-based search for user queries.
- Integrated real-time responses for places, directions, and travel information.
- Used JDBC-based database management to store tourist locations, FAQs, and services.
- Enabled map integration and weather information for a better user experience.

### Medistore – Pharmacy Management System (2025 – 2026)
- Co-developed a Java-based Pharmacy Management System to improve the efficiency and accuracy of pharmacy operations.
- Focused on pharmaceutical inventory management and improved inventory control.
- Streamlined pharmacy operations and designed a user-friendly interface to support staff productivity.

## EDUCATION

**Bachelor of Information Technology**
V.P.M R.Z Shah College (2023 – 2026)

**12th – Manjunatha College of Commerce (2022 – 2023)**

## ACHIEVEMENTS

- Built a backend AI project (Support Copilot) using Spring Boot, Spring AI, RAG, JWT security, tenant isolation, tool calling with human approval, PostgreSQL and Qdrant.
- Built a real-world chatbot project with voice and database integration.
- Strong interest in backend development and scalable, Java-based web applications.
- Actively improving problem-solving and Java development skills.
