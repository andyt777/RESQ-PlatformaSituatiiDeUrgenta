-- ResQ - V7: evidenta actiunilor offline (SPEC 7.3) - indecsi si integritate.

-- Indexul pe voluntar_id e redundant: cheia unica uk_actiune_offline_voluntar_cod (voluntar_id, cod_actiune)
-- incepe cu aceeasi coloana si serveste deja cautarile dupa voluntar.
DROP INDEX IF EXISTS ix_actiune_offline_voluntar;

-- Versiunile anterioare memorau si actiuni pe misiuni inexistente; acestea ar bloca cheia straina.
DELETE FROM actiune_offline WHERE misiune_id NOT IN (SELECT id FROM misiune);

ALTER TABLE actiune_offline
    ADD CONSTRAINT fk_actiune_offline_misiune FOREIGN KEY (misiune_id) REFERENCES misiune (id);

-- Curatenia zilnica sterge evidentele mai vechi de 30 de zile.
CREATE INDEX ix_actiune_offline_procesata_la ON actiune_offline (procesata_la);
