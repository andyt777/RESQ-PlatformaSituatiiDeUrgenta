import { describe, expect, it } from 'vitest';
import { CHEIE_TUR_GHIDAT, PASI_TUR_GRIVEI } from './turGhidatDate';

const IPOSTAZE_VALIDE = new Set([
  'atent',
  'adulmeca',
  'alearga',
  'calm',
  'ingrijorat',
  'multumit',
  'doarme',
]);

describe('Etapa 8 — Tur ghidat de Grivei', () => {
  it('definește exact 6 pași coerenti cu titluri, mesaje și ipostaze valide', () => {
    expect(PASI_TUR_GRIVEI).toHaveLength(6);
    for (const pas of PASI_TUR_GRIVEI) {
      expect(pas.titlu.trim().length).toBeGreaterThan(5);
      expect(pas.mesaj.trim().length).toBeGreaterThan(20);
      expect(IPOSTAZE_VALIDE.has(pas.ipostaza)).toBe(true);
      expect(['calm', 'jucaus']).toContain(pas.ton);
      if (pas.ruta) {
        expect(pas.ruta.startsWith('/')).toBe(true);
        expect(pas.etichetaActiune?.trim().length).toBeGreaterThan(3);
      }
    }
  });

  it('folosește o cheie localStorage stabilă și versiunea v1', () => {
    expect(CHEIE_TUR_GHIDAT).toBe('resq_tur_ghidat_vazut_v1');
  });

  it('acoperă fluxurile esențiale: cerere, informații, coordonare, voluntar și replay', () => {
    const rute = PASI_TUR_GRIVEI.map((p) => p.ruta).filter(Boolean);
    expect(rute).toContain('/cerere');
    expect(rute).toContain('/informatii');
    expect(rute).toContain('/login');
    expect(rute).toContain('/inscriere-voluntar');
  });
});
