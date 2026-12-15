import { describe, expect, it } from 'vitest';
import { en } from './en';
import { hu } from './hu';
import { ro } from './ro';
import { uk } from './uk';

function colecteazaChei(obiect: unknown, prefix = ''): string[] {
  if (Array.isArray(obiect)) {
    return obiect.flatMap((el, idx) => colecteazaChei(el, `${prefix}[${idx}]`));
  }
  if (obiect && typeof obiect === 'object') {
    return Object.entries(obiect).flatMap(([k, v]) => colecteazaChei(v, prefix ? `${prefix}.${k}` : k));
  }
  return [prefix];
}

describe('Multilingv RO / EN / UA / HU (i18next)', () => {
  const cheiRo = colecteazaChei(ro).sort();

  it('toate cele 4 dicționare (RO, EN, UA, HU) au exact aceleași chei', () => {
    expect(colecteazaChei(en).sort()).toEqual(cheiRo);
    expect(colecteazaChei(uk).sort()).toEqual(cheiRo);
    expect(colecteazaChei(hu).sort()).toEqual(cheiRo);
  });

  it('nicio traducere nu este goală', () => {
    for (const [limba, dict] of [
      ['ro', ro],
      ['en', en],
      ['uk', uk],
      ['hu', hu],
    ] as const) {
      const serializat = JSON.stringify(dict);
      expect(serializat, `Dicționarul ${limba} conține valori goale`).not.toContain('""');
    }
  });
});
