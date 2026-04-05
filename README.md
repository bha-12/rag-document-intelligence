# 📄 RAG Document Intelligence

A Spring Boot microservice that enables intelligent document Q&A 
using Retrieval Augmented Generation (RAG).

## 🛠️ Tech Stack
- Java 21
- Spring Boot 3.4.x
- Spring AI 1.1.3
- Ollama (nomic-embed-text + Mistral)
- pgvector (PostgreSQL vector extension)
- Docker

## 🚀 Features
- Upload any PDF document
- Semantic search using vector embeddings
- Natural language Q&A over document content
- 768-dimensional vector storage in pgvector
- Smart metadata tagging (summary + content chunks)
- Zero API cost — fully local with Ollama

## 📡 API Endpoints
- `POST /rag/ingest` — Upload and index a PDF
- `GET /rag/ask?question=` — Ask questions about the document

## 🏃 Running Locally
1. Start pgvector: `docker run -d --name pgvector -e POSTGRES_USER=raguser -e POSTGRES_PASSWORD=ragpass -e POSTGRES_DB=ragdb -p 5432:5432 pgvector/pgvector:pg16`
2. Pull models: `ollama pull mistral && ollama pull nomic-embed-text`
3. Run: `./mvnw spring-boot:run`

## 👨‍💻 Author
Bharat Dronamraju — Java Backend Engineer → AI Engineer
