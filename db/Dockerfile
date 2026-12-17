# Imagine PostgreSQL 16 (Debian Bookworm) cu PostGIS (Etapa 2) si pgvector (Etapa 4 - RAG agentic).
FROM postgres:16-bookworm

RUN apt-get update \
    && apt-get install -y --no-install-recommends \
        postgresql-16-postgis-3 \
        postgresql-16-pgvector \
    && rm -rf /var/lib/apt/lists/*
