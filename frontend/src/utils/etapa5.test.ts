import { describe, expect, it } from 'vitest';
import {
  compuneMesajFinalizareGrivei,
  ETICHETE_ABILITATE,
  ETICHETE_ALERTA,
  urlNavigareHarti,
} from './format';

describe('Etapa 5 — Voluntarii pe teren (utilitare)', () => {
  it('compune mesaj scurt și uman pentru Grivei la finalizare online (plural și singular)', () => {
    expect(compuneMesajFinalizareGrivei(4, ['Apă potabilă', 'Alimente'], false)).toBe(
      'Misiune încheiată — 4 persoane au primit Apă potabilă și Alimente.',
    );
    expect(compuneMesajFinalizareGrivei(1, ['Trusă prim ajutor'], false)).toBe(
      'Misiune încheiată — 1 persoană a primit Trusă prim ajutor.',
    );
    expect(compuneMesajFinalizareGrivei(3, [], false)).toBe(
      'Misiune încheiată — 3 persoane au primit ajutorul necesar.',
    );
  });

  it('compune mesaj local și calm când finalizarea are loc offline', () => {
    expect(compuneMesajFinalizareGrivei(4, ['Apă'], true)).toBe(
      'Misiune încheiată — se confirmă când revine semnalul.',
    );
  });

  it('generează link de navigare către aplicația de hărți', () => {
    const url = urlNavigareHarti(45.4353, 28.008);
    expect(url).toContain('https://www.google.com/maps/dir/?api=1&destination=');
    expect(url).toContain('45.4353');
    expect(url).toContain('28.008');
  });

  it('definește toate cele 8 abilități (inclusiv 4x4, psiholog, inginer structurist) și alerta de check-in', () => {
    expect(Object.keys(ETICHETE_ABILITATE)).toHaveLength(8);
    expect(ETICHETE_ABILITATE.MASINA_4X4).toBeTruthy();
    expect(ETICHETE_ABILITATE.PSIHOLOG).toBeTruthy();
    expect(ETICHETE_ABILITATE.INGINER_STRUCTURIST).toBeTruthy();
    expect(ETICHETE_ALERTA.VOLUNTAR_FARA_CONFIRMARE).toBe('Voluntar fără confirmare');
  });
});
