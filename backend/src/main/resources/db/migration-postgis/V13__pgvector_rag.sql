-- ResQ - V13 (doar PostgreSQL): activeaza pgvector daca extensia este instalata in imaginea bazei
-- si adauga coloane vector(128) + indecsi HNSW pentru RAG. Daca imaginea nu are pgvector (ex. Testcontainers
-- pe postgis/postgis:16-3.4-alpine), blocul se incheie curat si backend-ul foloseste vector_json portabil.

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_available_extensions WHERE name = 'vector') THEN
        CREATE EXTENSION IF NOT EXISTS vector;
        ALTER TABLE fragment_document ADD COLUMN IF NOT EXISTS embedding vector(128);
        ALTER TABLE raport_post_incident ADD COLUMN IF NOT EXISTS embedding vector(128);
        CREATE INDEX IF NOT EXISTS ix_fragment_document_embedding
            ON fragment_document USING hnsw (embedding vector_cosine_ops);
        CREATE INDEX IF NOT EXISTS ix_raport_post_incident_embedding
            ON raport_post_incident USING hnsw (embedding vector_cosine_ops);
    END IF;
END $$;
