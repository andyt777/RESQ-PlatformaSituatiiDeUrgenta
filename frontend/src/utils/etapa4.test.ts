import { describe, expect, it } from 'vitest';
import {
  evalueazaContextOffline,
  obtineRucsacOffline,
  obtineSfaturiOffline,
} from '../data/instructiuniOficialeOffline';

describe('Etapa 4 — Sfaturile oficiale offline ale lui Grivei', () => {
  it('deschide cartonașele oficiale de cutremur offline în RO, EN, UA, HU și cade pe RO pentru limbi neverificate', () => {
    const ro = obtineSfaturiOffline('CUTREMUR', 'ro');
    expect(ro.length).toBeGreaterThanOrEqual(2);
    expect(ro[0].cod).toBe('CUTR-01');
    expect(ro[0].sursaOficiala).toContain('fiipregatit.ro');

    const ua = obtineSfaturiOffline('CUTREMUR', 'ua');
    expect(ua[0].limbaAfisata).toBe('UA');
    expect(ua[0].titlu).toContain('землетрус');

    const hu = obtineSfaturiOffline('CUTREMUR', 'hu');
    expect(hu[0].limbaAfisata).toBe('HU');

    // Fără traducere verificată de om → originalul în română
    const fallback = obtineSfaturiOffline('CUTREMUR', 'fr');
    expect(fallback[0].limbaAfisata).toBe('RO');
    expect(fallback[0].continut).toBe(ro[0].continut);
  });

  it('declanșează sfaturi contextuale fără AI pentru fum și pană de curent', () => {
    const rez = evalueazaContextOffline('Este mult fum pe hol și nu avem curent!', 'ro');
    const coduri = rez.map((r) => r.cod);
    expect(coduri).toContain('CTX-FUM');
    expect(coduri).toContain('CTX-NOAPTE-CURENT');
  });

  it('oferă lista completă Rucsacul lui Grivei offline', () => {
    const rucsac = obtineRucsacOffline('ro');
    expect(rucsac.length).toBeGreaterThanOrEqual(5);
    expect(rucsac[0].titlu).toContain('Apă');
  });
});
