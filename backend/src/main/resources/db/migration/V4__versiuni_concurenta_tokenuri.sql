-- Blocare optimistă (@Version) pentru entitățile modificate concurent: o actualizare pe date
-- vechi eșuează (409) în loc să suprascrie o modificare făcută între timp.
ALTER TABLE cerere_ajutor ADD COLUMN versiune BIGINT NOT NULL DEFAULT 0;
ALTER TABLE voluntar ADD COLUMN versiune BIGINT NOT NULL DEFAULT 0;
ALTER TABLE stoc ADD COLUMN versiune BIGINT NOT NULL DEFAULT 0;

-- Crește la schimbarea rolului sau a parolei: tokenurile JWT emise înainte devin invalide.
ALTER TABLE utilizator ADD COLUMN versiune_token INTEGER NOT NULL DEFAULT 0;
