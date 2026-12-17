import { openDB, type DBSchema, type IDBPDatabase } from 'idb';
import type { ActiuneOfflineRequest, MisiuneDto, RezultatActiuneOfflineDto, UtilizatorDto } from '../types/api';
import { cripteazaTextLocal, decripteazaTextLocal } from './criptareLocala';

export interface ActiuneInCoada extends ActiuneOfflineRequest {
  utilizatorId: number;
  ordine: number;
}

/** Rezultatul unei acțiuni sincronizate, așa cum îl păstrăm local pentru afișare. */
export interface RezultatSincronizareLocal extends RezultatActiuneOfflineDto {
  /** Momentul (ISO) la care telefonul a primit rezultatul. */
  primitLa: string;
  /** true dacă acțiunea a fost respinsă local după o eroare nereîncercabilă a întregii cereri. */
  respinsaLocal?: boolean;
}

/** Câte rezultate de sincronizare păstrăm per utilizator. */
export const MAX_REZULTATE_PASTRATE = 50;

interface ResqOfflineSchema extends DBSchema {
  misiuni: {
    key: number; // utilizatorId
    value: {
      utilizatorId: number;
      actualizatLa: string;
      misiuni: MisiuneDto[];
    };
  };
  profil: {
    key: number; // utilizatorId
    value: {
      utilizatorId: number;
      profil: UtilizatorDto;
    };
  };
  coada_actiuni: {
    key: string; // actiune.id (UUID)
    value: ActiuneInCoada;
    indexes: { 'dupa-utilizator': number };
  };
  rezultate_sync: {
    key: number; // utilizatorId
    value: {
      utilizatorId: number;
      rezultate: RezultatSincronizareLocal[];
    };
  };
}

const NUME_DB = 'resq-voluntar-offline';
const VERSIUNE_DB = 2;

let dbPromise: Promise<IDBPDatabase<ResqOfflineSchema>> | null = null;

function getDb() {
  if (!dbPromise) {
    dbPromise = openDB<ResqOfflineSchema>(NUME_DB, VERSIUNE_DB, {
      upgrade(db) {
        // Fiecare store se creează doar dacă lipsește: merge atât pentru instalări noi, cât și la upgrade v1 -> v2.
        if (!db.objectStoreNames.contains('misiuni')) {
          db.createObjectStore('misiuni', { keyPath: 'utilizatorId' });
        }
        if (!db.objectStoreNames.contains('profil')) {
          db.createObjectStore('profil', { keyPath: 'utilizatorId' });
        }
        if (!db.objectStoreNames.contains('coada_actiuni')) {
          const store = db.createObjectStore('coada_actiuni', { keyPath: 'id' });
          store.createIndex('dupa-utilizator', 'utilizatorId');
        }
        if (!db.objectStoreNames.contains('rezultate_sync')) {
          db.createObjectStore('rezultate_sync', { keyPath: 'utilizatorId' });
        }
      },
      blocking() {
        // O versiune nouă a aplicației (alt tab) vrea să facă upgrade: eliberăm conexiunea.
        void dbPromise?.then((db) => db.close());
        dbPromise = null;
      },
    });
  }
  return dbPromise;
}

/** Doar pentru teste: închide conexiunea, ca o nouă bază (fake-indexeddb) să poată fi folosită. */
export async function resetDbPentruTeste(): Promise<void> {
  if (dbPromise) {
    const db = await dbPromise;
    db.close();
  }
  dbPromise = null;
}

export function genereazaIdActiune(): string {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID();
  }
  // Fallback pentru contexte non-securizate (http pe IP local), unde randomUUID nu există.
  const octeti = new Uint8Array(16);
  crypto.getRandomValues(octeti);
  octeti[6] = (octeti[6] & 0x0f) | 0x40;
  octeti[8] = (octeti[8] & 0x3f) | 0x80;
  const hex = Array.from(octeti, (b) => b.toString(16).padStart(2, '0')).join('');
  return `${hex.slice(0, 8)}-${hex.slice(8, 12)}-${hex.slice(12, 16)}-${hex.slice(16, 20)}-${hex.slice(20)}`;
}

/** LocalDateTime ISO fără „Z”, compatibil direct cu Jackson LocalDateTime din backend. */
export function momentLocalIso(data: Date = new Date()): string {
  return new Date(data.getTime() - data.getTimezoneOffset() * 60000).toISOString().slice(0, 19);
}

async function cripteazaMisiuni(misiuni: MisiuneDto[]): Promise<MisiuneDto[]> {
  return Promise.all(
    misiuni.map(async (m) => ({
      ...m,
      adresa: await cripteazaTextLocal(m.adresa),
      descriere: await cripteazaTextLocal(m.descriere),
    })),
  );
}

async function decripteazaMisiuni(misiuni: MisiuneDto[]): Promise<MisiuneDto[]> {
  return Promise.all(
    misiuni.map(async (m) => ({
      ...m,
      adresa: await decripteazaTextLocal(m.adresa),
      descriere: await decripteazaTextLocal(m.descriere),
    })),
  );
}

export async function salveazaMisiuniCache(utilizatorId: number, misiuni: MisiuneDto[]): Promise<void> {
  const criptate = await cripteazaMisiuni(misiuni);
  const db = await getDb();
  await db.put('misiuni', {
    utilizatorId,
    actualizatLa: new Date().toISOString(),
    misiuni: criptate,
  });
}

export async function citesteMisiuniCache(
  utilizatorId: number,
): Promise<{ misiuni: MisiuneDto[]; actualizatLa: string } | null> {
  const db = await getDb();
  const inregistrare = await db.get('misiuni', utilizatorId);
  if (!inregistrare) return null;
  return { misiuni: await decripteazaMisiuni(inregistrare.misiuni), actualizatLa: inregistrare.actualizatLa };
}

/** Înlocuiește în cache misiunile actualizate primite de la server (ex. din rezultatele sincronizării). */
export async function actualizeazaMisiuniInCache(utilizatorId: number, actualizate: MisiuneDto[]): Promise<void> {
  if (actualizate.length === 0) return;
  const criptate = await cripteazaMisiuni(actualizate);
  const db = await getDb();
  const tx = db.transaction('misiuni', 'readwrite');
  const inregistrare = await tx.store.get(utilizatorId);
  if (inregistrare) {
    const dupaId = new Map(criptate.map((m) => [m.id, m]));
    await tx.store.put({
      ...inregistrare,
      misiuni: inregistrare.misiuni.map((m) => dupaId.get(m.id) ?? m),
    });
  }
  await tx.done;
}

export async function salveazaProfilCache(utilizatorId: number, profil: UtilizatorDto): Promise<void> {
  const db = await getDb();
  await db.put('profil', { utilizatorId, profil });
}

export async function citesteProfilCache(utilizatorId: number): Promise<UtilizatorDto | null> {
  const db = await getDb();
  const inregistrare = await db.get('profil', utilizatorId);
  return inregistrare?.profil ?? null;
}

/**
 * Adaugă o acțiune în coadă. Calculul lui `ordine` și inserarea se fac în aceeași tranzacție
 * readwrite, ca două acțiuni adăugate simultan (ex. două tab-uri) să nu primească aceeași ordine.
 */
export async function adaugaActiuneOffline(
  utilizatorId: number,
  actiune: Omit<ActiuneOfflineRequest, 'id' | 'moment'>,
): Promise<ActiuneInCoada> {
  const id = genereazaIdActiune();
  const moment = momentLocalIso();
  const codCriptat =
    actiune.codConfirmare !== undefined ? await cripteazaTextLocal(actiune.codConfirmare) : undefined;
  const db = await getDb();
  const tx = db.transaction('coada_actiuni', 'readwrite');
  const existente = await tx.store.index('dupa-utilizator').getAll(utilizatorId);
  const urmOrdine = existente.reduce((max, a) => Math.max(max, a.ordine), 0) + 1;

  const intrareDb: ActiuneInCoada = {
    id,
    tip: actiune.tip,
    misiuneId: actiune.misiuneId,
    ...(codCriptat !== undefined ? { codConfirmare: codCriptat } : {}),
    moment,
    utilizatorId,
    ordine: urmOrdine,
  };
  await tx.store.add(intrareDb);
  await tx.done;
  return {
    ...intrareDb,
    ...(actiune.codConfirmare !== undefined ? { codConfirmare: actiune.codConfirmare } : {}),
  };
}

export async function citesteCoadaOffline(utilizatorId: number): Promise<ActiuneInCoada[]> {
  const db = await getDb();
  const lista = await db.getAllFromIndex('coada_actiuni', 'dupa-utilizator', utilizatorId);
  const sortata = lista.sort((a, b) => a.ordine - b.ordine);
  return Promise.all(
    sortata.map(async (a) =>
      a.codConfirmare !== undefined
        ? { ...a, codConfirmare: await decripteazaTextLocal(a.codConfirmare) }
        : a,
    ),
  );
}

export async function numaraActiuniInCoada(utilizatorId: number): Promise<number> {
  const db = await getDb();
  return db.countFromIndex('coada_actiuni', 'dupa-utilizator', utilizatorId);
}

export async function stergeActiuniOffline(ids: string[]): Promise<void> {
  if (ids.length === 0) return;
  const db = await getDb();
  const tx = db.transaction('coada_actiuni', 'readwrite');
  await Promise.all([...ids.map((id) => tx.store.delete(id)), tx.done]);
}

export async function citesteRezultateSync(utilizatorId: number): Promise<RezultatSincronizareLocal[]> {
  const db = await getDb();
  const inregistrare = await db.get('rezultate_sync', utilizatorId);
  return inregistrare?.rezultate ?? [];
}

/** Adaugă rezultate noi (cele mai noi primele) și păstrează doar ultimele MAX_REZULTATE_PASTRATE. */
export async function adaugaRezultateSync(
  utilizatorId: number,
  noi: RezultatSincronizareLocal[],
): Promise<RezultatSincronizareLocal[]> {
  const db = await getDb();
  const tx = db.transaction('rezultate_sync', 'readwrite');
  const existente = (await tx.store.get(utilizatorId))?.rezultate ?? [];
  const idNoi = new Set(noi.map((r) => r.id));
  const rezultate = [...[...noi].reverse(), ...existente.filter((r) => !idNoi.has(r.id))].slice(
    0,
    MAX_REZULTATE_PASTRATE,
  );
  await tx.store.put({ utilizatorId, rezultate });
  await tx.done;
  return rezultate;
}

export async function stergeRezultateSync(utilizatorId: number): Promise<void> {
  const db = await getDb();
  await db.delete('rezultate_sync', utilizatorId);
}

/**
 * La delogare: șterge datele personale ale utilizatorului de pe dispozitiv (misiuni cu adrese,
 * profil, rezultate). Coada de acțiuni se șterge doar dacă utilizatorul a confirmat explicit.
 */
export async function stergeDateLocaleUtilizator(
  utilizatorId: number,
  optiuni: { inclusivCoada: boolean },
): Promise<void> {
  const db = await getDb();
  const tx = db.transaction(['misiuni', 'profil', 'rezultate_sync', 'coada_actiuni'], 'readwrite');
  const operatii: Promise<unknown>[] = [
    tx.objectStore('misiuni').delete(utilizatorId),
    tx.objectStore('profil').delete(utilizatorId),
    tx.objectStore('rezultate_sync').delete(utilizatorId),
  ];
  if (optiuni.inclusivCoada) {
    const coada = tx.objectStore('coada_actiuni');
    const chei = await coada.index('dupa-utilizator').getAllKeys(utilizatorId);
    operatii.push(...chei.map((cheie) => coada.delete(cheie)));
  }
  await Promise.all([...operatii, tx.done]);
}
