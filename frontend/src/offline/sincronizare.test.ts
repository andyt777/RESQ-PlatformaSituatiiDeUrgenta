import 'fake-indexeddb/auto';
import { IDBFactory } from 'fake-indexeddb';
import { AxiosError, type AxiosResponse, type InternalAxiosRequestConfig } from 'axios';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import type { ActiuneOfflineRequest, MisiuneDto, RezultatActiuneOfflineDto } from '../types/api';
import {
  adaugaActiuneOffline,
  citesteCoadaOffline,
  citesteMisiuniCache,
  citesteRezultateSync,
  resetDbPentruTeste,
  salveazaMisiuniCache,
} from './db';
import { DIMENSIUNE_LOT, SincronizatorOffline, clasificaEroare, type TrimiteActiuni } from './sincronizare';

const UID = 7;

function succes(a: ActiuneOfflineRequest, extra: Partial<RezultatActiuneOfflineDto> = {}): RezultatActiuneOfflineDto {
  return { id: a.id, misiuneId: a.misiuneId, tip: a.tip, succes: true, duplicat: false, mesaj: 'OK', misiune: null, ...extra };
}

function eroareHttp(status: number, mesaj = 'eroare'): AxiosError {
  const config = { headers: {} } as InternalAxiosRequestConfig;
  const response = { status, data: { mesaj }, statusText: '', headers: {}, config } as AxiosResponse;
  return new AxiosError(mesaj, 'ERR_BAD_RESPONSE', config, undefined, response);
}

function eroareRetea(): AxiosError {
  return new AxiosError('Network Error', 'ERR_NETWORK');
}

function amanat<T>() {
  let rezolva!: (v: T) => void;
  const promisiune = new Promise<T>((r) => {
    rezolva = r;
  });
  return { promisiune, rezolva };
}

beforeEach(async () => {
  await resetDbPentruTeste();
  globalThis.indexedDB = new IDBFactory();
});

describe('clasificaEroare', () => {
  it('separă rețeaua, 401, erorile tranzitorii și cele definitive', () => {
    expect(clasificaEroare(eroareRetea())).toBe('retea');
    expect(clasificaEroare(eroareHttp(401))).toBe('neautorizat');
    expect(clasificaEroare(eroareHttp(429))).toBe('tranzitorie');
    expect(clasificaEroare(eroareHttp(503))).toBe('tranzitorie');
    expect(clasificaEroare(eroareHttp(400))).toBe('nereincercabila');
    expect(clasificaEroare(new Error('x'))).toBe('tranzitorie');
  });
});

describe('SincronizatorOffline', () => {
  it('trimite coada în ordine, salvează rezultatele, actualizează cache-ul și golește coada', async () => {
    await salveazaMisiuniCache(UID, [{ id: 1, status: 'ACTIVA' } as unknown as MisiuneDto]);
    const a1 = await adaugaActiuneOffline(UID, { tip: 'PORNIRE', misiuneId: 1 });
    const a2 = await adaugaActiuneOffline(UID, { tip: 'FINALIZARE', misiuneId: 1, codConfirmare: '123456' });
    const misiuneFinalizata = { id: 1, status: 'FINALIZATA' } as unknown as MisiuneDto;

    const trimite = vi.fn<TrimiteActiuni>(async (actiuni) =>
      actiuni.map((a) => succes(a, a.tip === 'FINALIZARE' ? { misiune: misiuneFinalizata } : {})),
    );
    const raport = await new SincronizatorOffline(UID, trimite).sincronizeaza();

    expect(trimite).toHaveBeenCalledTimes(1);
    expect(trimite.mock.calls[0][0].map((a) => a.id)).toEqual([a1.id, a2.id]);
    expect(trimite.mock.calls[0][0][1].codConfirmare).toBe('123456');
    expect(raport.oprit).toBeUndefined();
    expect(raport.rezultate.map((r) => r.id)).toEqual([a1.id, a2.id]);
    expect(await citesteCoadaOffline(UID)).toEqual([]);
    expect((await citesteRezultateSync(UID)).map((r) => r.id)).toEqual([a2.id, a1.id]);
    expect((await citesteMisiuniCache(UID))?.misiuni[0].status).toBe('FINALIZATA');
  });

  it('păstrează și afișează rezultatele marcate duplicat și eșecurile definitive', async () => {
    await adaugaActiuneOffline(UID, { tip: 'PORNIRE', misiuneId: 1 });
    await adaugaActiuneOffline(UID, { tip: 'FINALIZARE', misiuneId: 1, codConfirmare: '000000' });
    const trimite = vi.fn<TrimiteActiuni>(async (actiuni) => [
      succes(actiuni[0], { duplicat: true, mesaj: 'OK (deja procesată)' }),
      succes(actiuni[1], { succes: false, mesaj: 'Cod de confirmare greșit.' }),
    ]);
    await new SincronizatorOffline(UID, trimite).sincronizeaza();

    const rezultate = await citesteRezultateSync(UID);
    expect(rezultate.find((r) => r.tip === 'PORNIRE')?.duplicat).toBe(true);
    expect(rezultate.find((r) => r.tip === 'FINALIZARE')?.succes).toBe(false);
    expect(await citesteCoadaOffline(UID)).toEqual([]);
  });

  it('garda de reintrare: apelurile concurente împart aceeași rulare și o singură cerere', async () => {
    await adaugaActiuneOffline(UID, { tip: 'PORNIRE', misiuneId: 1 });
    const raspuns = amanat<RezultatActiuneOfflineDto[]>();
    const trimite = vi.fn<TrimiteActiuni>(() => raspuns.promisiune);
    const s = new SincronizatorOffline(UID, trimite);

    const p1 = s.sincronizeaza();
    expect(s.ruleaza).toBe(true); // setată sincron, înainte de orice await
    const p2 = s.sincronizeaza();
    expect(p2).toBe(p1);

    await vi.waitFor(() => expect(trimite).toHaveBeenCalledTimes(1));
    const [actiuni] = trimite.mock.calls[0];
    raspuns.rezolva(actiuni.map((a) => succes(a)));
    await p1;
    // Apelul suplimentar a cerut o nouă tură, dar coada era goală: nicio altă cerere.
    expect(trimite).toHaveBeenCalledTimes(1);
    expect(s.ruleaza).toBe(false);
  });

  it('o acțiune adăugată în timpul unei rulări este trimisă în aceeași rulare', async () => {
    const a1 = await adaugaActiuneOffline(UID, { tip: 'PORNIRE', misiuneId: 1 });
    const primul = amanat<RezultatActiuneOfflineDto[]>();
    const trimite = vi
      .fn<TrimiteActiuni>()
      .mockImplementationOnce(() => primul.promisiune)
      .mockImplementation(async (actiuni) => actiuni.map((a) => succes(a)));
    const s = new SincronizatorOffline(UID, trimite);

    const rulare = s.sincronizeaza();
    await vi.waitFor(() => expect(trimite).toHaveBeenCalledTimes(1));
    const a2 = await adaugaActiuneOffline(UID, { tip: 'FINALIZARE', misiuneId: 1, codConfirmare: '111111' });
    const rulare2 = s.sincronizeaza();
    primul.rezolva([succes({ ...a1 })]);

    const raport = await rulare;
    expect(await rulare2).toBe(raport);
    expect(trimite).toHaveBeenCalledTimes(2);
    expect(trimite.mock.calls[1][0].map((a) => a.id)).toEqual([a2.id]);
    expect(raport.rezultate.map((r) => r.id)).toEqual([a1.id, a2.id]);
    expect(await citesteCoadaOffline(UID)).toEqual([]);
  });

  it('la eroare de rețea, 401 sau 429 păstrează coada', async () => {
    await adaugaActiuneOffline(UID, { tip: 'PORNIRE', misiuneId: 1 });
    for (const [eroare, tip] of [
      [eroareRetea(), 'retea'],
      [eroareHttp(401), 'neautorizat'],
      [eroareHttp(429), 'tranzitorie'],
      [eroareHttp(500), 'tranzitorie'],
    ] as const) {
      const raport = await new SincronizatorOffline(UID, vi.fn<TrimiteActiuni>().mockRejectedValue(eroare)).sincronizeaza();
      expect(raport.oprit).toBe(tip);
      expect(await citesteCoadaOffline(UID)).toHaveLength(1);
    }
    expect(await citesteRezultateSync(UID)).toEqual([]);
  });

  it('nu trimite nimic când sesiunea nu permite (offline / token expirat)', async () => {
    await adaugaActiuneOffline(UID, { tip: 'PORNIRE', misiuneId: 1 });
    const trimite = vi.fn<TrimiteActiuni>();
    const raport = await new SincronizatorOffline(UID, trimite, () => false).sincronizeaza();
    expect(trimite).not.toHaveBeenCalled();
    expect(raport.oprit).toBe('neautorizat');
    expect(await citesteCoadaOffline(UID)).toHaveLength(1);
  });

  it('un lot respins cu 400 este izolat: doar acțiunea invalidă iese din coadă', async () => {
    const bun1 = await adaugaActiuneOffline(UID, { tip: 'PORNIRE', misiuneId: 1 });
    const rau = await adaugaActiuneOffline(UID, { tip: 'PORNIRE', misiuneId: 2 });
    const bun2 = await adaugaActiuneOffline(UID, { tip: 'PORNIRE', misiuneId: 3 });
    const trimite = vi.fn<TrimiteActiuni>(async (actiuni) => {
      if (actiuni.some((a) => a.id === rau.id)) throw eroareHttp(400, 'Id invalid');
      return actiuni.map((a) => succes(a));
    });

    const raport = await new SincronizatorOffline(UID, trimite).sincronizeaza();
    expect(raport.oprit).toBeUndefined();
    expect(raport.rezultate.map((r) => [r.id, r.succes])).toEqual([
      [bun1.id, true],
      [rau.id, false],
      [bun2.id, true],
    ]);
    expect(raport.rezultate[1].respinsaLocal).toBe(true);
    expect(raport.rezultate[1].mesaj).toContain('Id invalid');
    expect(await citesteCoadaOffline(UID)).toEqual([]);
  });

  it('„Conflict temporar” rămâne în coadă, iar celelalte rezultate se aplică', async () => {
    const a1 = await adaugaActiuneOffline(UID, { tip: 'PORNIRE', misiuneId: 1 });
    const a2 = await adaugaActiuneOffline(UID, { tip: 'PORNIRE', misiuneId: 2 });
    const trimite = vi.fn<TrimiteActiuni>(async (actiuni) => [
      succes(actiuni[0]),
      succes(actiuni[1], { succes: false, mesaj: 'Conflict temporar: reîncearcă.' }),
    ]);

    const raport = await new SincronizatorOffline(UID, trimite).sincronizeaza();
    expect(raport.oprit).toBe('tranzitorie');
    expect(raport.rezultate.map((r) => r.id)).toEqual([a1.id]);
    expect((await citesteCoadaOffline(UID)).map((a) => a.id)).toEqual([a2.id]);
    expect((await citesteRezultateSync(UID)).map((r) => r.id)).toEqual([a1.id]);
  });

  it('o acțiune fără rezultat în răspuns rămâne în coadă', async () => {
    const a1 = await adaugaActiuneOffline(UID, { tip: 'PORNIRE', misiuneId: 1 });
    const a2 = await adaugaActiuneOffline(UID, { tip: 'PORNIRE', misiuneId: 2 });
    const trimite = vi.fn<TrimiteActiuni>(async (actiuni) => [succes(actiuni[0])]);
    await new SincronizatorOffline(UID, trimite).sincronizeaza();
    expect((await citesteCoadaOffline(UID)).map((a) => a.id)).toEqual([a2.id]);
    expect((await citesteRezultateSync(UID)).map((r) => r.id)).toEqual([a1.id]);
  });

  it('un răspuns malformat nu golește coada', async () => {
    await adaugaActiuneOffline(UID, { tip: 'PORNIRE', misiuneId: 1 });
    const trimite = vi.fn<TrimiteActiuni>(async () => ({ nu: 'lista' }) as unknown as RezultatActiuneOfflineDto[]);
    const raport = await new SincronizatorOffline(UID, trimite).sincronizeaza();
    expect(raport.oprit).toBe('tranzitorie');
    expect(await citesteCoadaOffline(UID)).toHaveLength(1);
  });

  it(`împarte coada în loturi de ${DIMENSIUNE_LOT}, în ordine`, async () => {
    const total = DIMENSIUNE_LOT + 5;
    for (let i = 0; i < total; i++) {
      await adaugaActiuneOffline(UID, { tip: 'PORNIRE', misiuneId: i + 1 });
    }
    const trimite = vi.fn<TrimiteActiuni>(async (actiuni) => actiuni.map((a) => succes(a)));
    await new SincronizatorOffline(UID, trimite).sincronizeaza();
    expect(trimite.mock.calls.map((c) => c[0].length)).toEqual([DIMENSIUNE_LOT, 5]);
    const misiuniTrimise = trimite.mock.calls.flatMap((c) => c[0].map((a) => a.misiuneId));
    expect(misiuniTrimise).toEqual(Array.from({ length: total }, (_, i) => i + 1));
  });
});
