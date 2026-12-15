import 'fake-indexeddb/auto';
import { beforeEach, describe, expect, it } from 'vitest';
import {
  citesteCereriOffline,
  numaraCereriOffline,
  resetCereriOfflinePentruTeste,
  salveazaCerereOffline,
  stergeCerereOffline,
} from './cereriOffline';
import { construiesteUrlUrmarire, genereazaQrDataUrl } from '../utils/biletQr';
import type { CerereRequest } from '../types/api';

const PAYLOAD_EXEMPLU: Omit<CerereRequest, 'captchaId' | 'captchaRaspuns'> = {
  descriere: 'Вода зайшла у двір, потрібна питна вода та продукти для 3 осіб.',
  adresa: 'Str. Dunării 12, Galați',
  latitudine: 45.435,
  longitudine: 28.055,
  nrPersoane: 3,
  areVulnerabili: true,
  areRaniti: false,
  nivelUrgenta: 'RIDICAT',
  judetCod: 'GL',
  resurse: [{ resursaId: 1, cantitate: 5 }],
  website: '',
  consimtamantGdpr: true,
  raportatPentruAltcineva: true,
  raportorNume: 'Olena K.',
  raportorContact: '0722111222',
  beneficiarNume: 'Maria I.',
};

describe('Coada offline a cetățeanului și biletul QR (Etapa 1)', () => {
  beforeEach(async () => {
    await resetCereriOfflinePentruTeste();
    const existente = await citesteCereriOffline();
    for (const c of existente) {
      await stergeCerereOffline(c.idempotencyKey);
    }
  });

  it('salvează cererea offline cu cheie unică de idempotență și o păstrează la reîncercare', async () => {
    const salvata = await salveazaCerereOffline(PAYLOAD_EXEMPLU, 'idem-cetatean-1234');
    expect(salvata.idempotencyKey).toBe('idem-cetatean-1234');
    expect(await numaraCereriOffline()).toBe(1);

    const citite = await citesteCereriOffline();
    expect(citite).toHaveLength(1);
    expect(citite[0].payload.raportatPentruAltcineva).toBe(true);
    expect(citite[0].payload.raportorNume).toBe('Olena K.');
    expect(citite[0].payload.consimtamantGdpr).toBe(true);

    await stergeCerereOffline('idem-cetatean-1234');
    expect(await numaraCereriOffline()).toBe(0);
  });

  it('generează URL și cod QR PNG valid spre „Pe urme” doar cu codul public de urmărire', async () => {
    const url = construiesteUrlUrmarire(' rq-7k3p9 ', 'https://resq.ro/');
    expect(url).toBe('https://resq.ro/urmarire?cod=RQ-7K3P9');

    const dataUrl = await genereazaQrDataUrl(url);
    expect(dataUrl.startsWith('data:image/png;base64,')).toBe(true);
    expect(dataUrl.length).toBeGreaterThan(200);
  });
});
