# Imagine PostgreSQL 16 cu PostGIS (Etapa 2) si pgvector (Etapa 4 - RAG agentic).
FROM postgis/postgis:16-3.4

RUN apt-get update \
    && apt-get install -y --no-install-recommends postgresql-16-pgvector \
    && rm -rf /var/lib/apt/lists/*
