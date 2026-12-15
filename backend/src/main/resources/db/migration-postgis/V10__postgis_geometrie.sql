-- ResQ - V10 (doar PostgreSQL / PostGIS): extensia PostGIS si coloane/indecsi spatiali GIST
-- pentru interogari geografice („in zona”, „cele mai apropiate N”). Coordonatele cererilor raman si in clar.

CREATE EXTENSION IF NOT EXISTS postgis;

ALTER TABLE incident ADD COLUMN IF NOT EXISTS geom geometry(Geometry, 4326);
ALTER TABLE zona_harta ADD COLUMN IF NOT EXISTS geom geometry(Geometry, 4326);
ALTER TABLE cerere_ajutor ADD COLUMN IF NOT EXISTS punct geometry(Point, 4326);
ALTER TABLE localitate ADD COLUMN IF NOT EXISTS punct geometry(Point, 4326);

UPDATE cerere_ajutor
SET punct = ST_SetSRID(ST_MakePoint(longitudine, latitudine), 4326)
WHERE punct IS NULL;

UPDATE localitate
SET punct = ST_SetSRID(ST_MakePoint(longitudine, latitudine), 4326)
WHERE punct IS NULL;

CREATE INDEX IF NOT EXISTS ix_incident_geom ON incident USING GIST (geom);
CREATE INDEX IF NOT EXISTS ix_zona_harta_geom ON zona_harta USING GIST (geom);
CREATE INDEX IF NOT EXISTS ix_cerere_punct ON cerere_ajutor USING GIST (punct);
CREATE INDEX IF NOT EXISTS ix_localitate_punct ON localitate USING GIST (punct);
