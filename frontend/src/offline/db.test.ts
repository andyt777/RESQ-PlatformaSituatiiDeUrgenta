import 'fake-indexeddb/auto';
import { IDBFactory } from 'fake-indexeddb';
import { beforeEach, describe, expect, it } from 'vitest';
import type { MisiuneDto, UtilizatorDto } from '../types/api';
import {
  adaugaActiuneOffline,
  adaugaRezultateSync,
  citesteCoadaOffline,
  citesteMisiuniCache,
  citesteProfilCache,
  citesteRezultateSync,
  MAX_REZULTATE_PASTRATE,
  numaraActiuniInCoada,
  resetDbPentruTeste,
  salveazaMisiuniCache,
  salveazaProfilCache,
  stergeActiuniOffline,
  stergeDateLocaleUtilizator,
  type RezultatSincronizareLocal,
} from './db';

const misiune = (id: number): MisiuneDto => ({ id, status: 'ACTIVA' }) as unknown as MisiuneDto;
const profil = (id: number): UtilizatorDto => ({ id, nume: `u${id}` }) as unknown as UtilizatorDto;

function rezultat(id: string): RezultatSincronizareLocal {
  return {
    id,
    misiuneId: 1,
    tip: 'PORNIRE',
    succes: true,
    duplicat: false,
    mesaj: 'ok',
    misiune: null,
    primitLa: new Date().toISOString(),
  };
}

beforeEach(async () => {
  await resetDbPentruTeste();
  globalThis.indexedDB = new IDBFactory();
});

describe('coada de acțiuni offline', () => {
  it('atribuie ordini unice și consecutive chiar la adăugări concurente', async () => {
    const adaugate = await Promise.all(
      Array.from({ length: 8 }, (_, i) => adaugaActiuneOffline(1, { tip: 'PORNIRE', misiuneId: i + 1 })),
    );
    const ordini = adaugate.map((a) => a.ordine).sort((a, b) => a - b);
    expect(ordini).toEqual([1, 2, 3, 4, 5, 6, 7, 8]);
    expect(new Set(adaugate.map((a) => a.id)).size).toBe(8);
  });

  it('citește coada în ordinea adăugării și separat pe utilizator', async () => {
    const a1 = await adaugaActiuneOffline(1, { tip: 'PORNIRE', misiuneId: 10 });
    await adaugaActiuneOffline(2, { tip: 'PORNIRE', misiuneId: 99 });
    const a2 = await adaugaActiuneOffline(1, { tip: 'FINALIZARE', misiuneId: 10, codConfirmare: '123456' });

    const coada = await citesteCoadaOffline(1);
    expect(coada.map((a) => a.id)).toEqual([a1.id, a2.id]);
    expect(coada[1].codConfirmare).toBe('123456');
    expect(coada[0].moment).toMatch(/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}$/);
    expect(await numaraActiuniInCoada(1)).toBe(2);
    expect(await numaraActiuniInCoada(2)).toBe(1);
  });

  it('după ștergere, ordinea continuă de la maximul rămas', async () => {
    const a1 = await adaugaActiuneOffline(1, { tip: 'PORNIRE', misiuneId: 1 });
    await adaugaActiuneOffline(1, { tip: 'PORNIRE', misiuneId: 2 });
    await stergeActiuniOffline([a1.id]);
    const a3 = await adaugaActiuneOffline(1, { tip: 'PORNIRE', misiuneId: 3 });
    expect(a3.ordine).toBe(3);
  });
});

describe('rezultatele sincronizării', () => {
  it('păstrează cele mai noi rezultate primele și limitează numărul', async () => {
    await adaugaRezultateSync(1, [rezultat('a'), rezultat('b')]);
    const lista = await adaugaRezultateSync(1, [rezultat('c')]);
    expect(lista.map((r) => r.id)).toEqual(['c', 'b', 'a']);

    const multe = Array.from({ length: MAX_REZULTATE_PASTRATE + 10 }, (_, i) => rezultat(`r${i}`));
    await adaugaRezultateSync(1, multe);
    expect((await citesteRezultateSync(1)).length).toBe(MAX_REZULTATE_PASTRATE);
  });
});

describe('ștergerea datelor la delogare', () => {
  beforeEach(async () => {
    for (const uid of [1, 2]) {
      await salveazaMisiuniCache(uid, [misiune(uid)]);
      await salveazaProfilCache(uid, profil(uid));
      await adaugaRezultateSync(uid, [rezultat(`r${uid}`)]);
      await adaugaActiuneOffline(uid, { tip: 'PORNIRE', misiuneId: uid });
    }
  });

  it('fără confirmare păstrează coada, dar șterge misiunile, profilul și rezultatele', async () => {
    await stergeDateLocaleUtilizator(1, { inclusivCoada: false });
    expect(await citesteMisiuniCache(1)).toBeNull();
    expect(await citesteProfilCache(1)).toBeNull();
    expect(await citesteRezultateSync(1)).toEqual([]);
    expect(await numaraActiuniInCoada(1)).toBe(1);
  });

  it('cu confirmare șterge și coada; datele altui utilizator rămân neatinse', async () => {
    await stergeDateLocaleUtilizator(1, { inclusivCoada: true });
    expect(await numaraActiuniInCoada(1)).toBe(0);

    expect(await citesteMisiuniCache(2)).not.toBeNull();
    expect(await citesteProfilCache(2)).not.toBeNull();
    expect(await citesteRezultateSync(2)).toHaveLength(1);
    expect(await numaraActiuniInCoada(2)).toBe(1);
  });
});
