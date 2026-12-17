import { describe, expect, it } from 'vitest';
import {
  ETICHETE_ABILITATE,
  ETICHETE_ALERTA,
  ETICHETE_PLAN_B,
  formateazaOreEpuizare,
} from './format';

describe('Utilitare Etapa 3 — Coordonatorul inteligent', () => {
  it('formateazaOreEpuizare tratează null, sub o oră, ore și zile', () => {
    expect(formateazaOreEpuizare(null)).toBe('—');
    expect(formateazaOreEpuizare(undefined)).toBe('—');
    expect(formateazaOreEpuizare(0.5)).toBe('< 1 oră');
    expect(formateazaOreEpuizare(12.4)).toBe('~12.4 ore');
    expect(formateazaOreEpuizare(72)).toBe('~3.0 zile');
  });

  it('include noile abilități MEDIC și BARCA pentru Strategia pe tip de incident', () => {
    expect(ETICHETE_ABILITATE.MEDIC).toBe('Medic');
    expect(ETICHETE_ABILITATE.BARCA).toContain('Barcă');
    expect(Object.keys(ETICHETE_ABILITATE).length).toBeGreaterThanOrEqual(5);
  });

  it('include alerta FEFO LOT_EXPIRA_CURAND și etichetele pentru Plan B', () => {
    expect(ETICHETE_ALERTA.LOT_EXPIRA_CURAND).toContain('FEFO');
    expect(ETICHETE_PLAN_B.JUDET_VECIN).toContain('Județ vecin');
    expect(ETICHETE_PLAN_B.IMPARTIT_DOUA_ADAPOSTURI).toContain('2 adăposturi');
  });
});
