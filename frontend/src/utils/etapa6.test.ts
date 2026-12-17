import { describe, expect, it } from 'vitest';
import { rutaAcasaPentruRol } from '../auth/AuthContext';
import {
  ETICHETE_CATEGORIE_ANUNT,
  ETICHETE_STARE_CLADIRE,
  ETICHETE_STARE_FACILITATE,
  ETICHETE_TIP_CERERE,
  ETICHETE_TIP_FACILITATE,
} from './format';

describe('Etapa 6 — Toate tipurile de situații de urgență', () => {
  it('definește toate cele 5 tipuri de cereri și cele 4 tipuri de facilități critice', () => {
    expect(Object.keys(ETICHETE_TIP_CERERE)).toEqual(
      expect.arrayContaining(['PROVIZII', 'EVACUARE', 'SPRIJIN_PSIHOLOGIC', 'ANIMALE', 'INSTITUTIONALA']),
    );
    expect(Object.keys(ETICHETE_TIP_FACILITATE)).toEqual(
      expect.arrayContaining(['SPITAL', 'PUNCT_DISTRIBUTIE', 'CENTRU_TERMIC', 'PUNCT_INCARCARE']),
    );
    expect(ETICHETE_STARE_FACILITATE.AGLOMERAT).toBe('Aglomerat');
    expect(ETICHETE_STARE_CLADIRE.PERICULOASA).toContain('Periculoasă');
    expect(ETICHETE_CATEGORIE_ANUNT.ADAPOSTIRE_PE_LOC).toContain('Adăpostire');
  });

  it('mapează corect rutele de acasă pentru toate cele 6 roluri (inclusiv SPITAL, PARTENER, INGINER)', () => {
    expect(rutaAcasaPentruRol('ADMIN')).toBe('/admin');
    expect(rutaAcasaPentruRol('COORDONATOR')).toBe('/coordonator');
    expect(rutaAcasaPentruRol('VOLUNTAR')).toBe('/voluntar');
    expect(rutaAcasaPentruRol('SPITAL')).toBe('/spital');
    expect(rutaAcasaPentruRol('PARTENER')).toBe('/partener');
    expect(rutaAcasaPentruRol('INGINER')).toBe('/inginer');
  });
});
