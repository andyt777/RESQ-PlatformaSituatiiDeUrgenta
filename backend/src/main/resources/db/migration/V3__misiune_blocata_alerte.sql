-- Blocarea misiunii după 5 coduri de confirmare greșite (SPEC 6.13)
-- și alerte care se pot referi la o misiune, nu doar la un stoc.

ALTER TABLE misiune ADD COLUMN blocata BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE alerta ALTER COLUMN stoc_id DROP NOT NULL;
ALTER TABLE alerta ADD COLUMN misiune_id BIGINT;
ALTER TABLE alerta ADD CONSTRAINT fk_alerta_misiune FOREIGN KEY (misiune_id) REFERENCES misiune (id);
-- O alertă privește fie un stoc, fie o misiune; niciodată nimic.
ALTER TABLE alerta ADD CONSTRAINT ck_alerta_tinta CHECK (stoc_id IS NOT NULL OR misiune_id IS NOT NULL);

CREATE INDEX ix_alerta_stoc_tip ON alerta (stoc_id, tip, citita);
