import { openDB, type DBSchema, type IDBPDatabase } from 'idb';
import type { CerereRequest } from '../types/api';
import { genereazaIdActiune } from './db';

export const CHEIE_CERERE_ACTIVA = 'resq_cerere_activa';

export interface CerereActivaLocal {
  codUrmarire: string;
  judetCod: string;
  salvataLa: string;
}

export interface CerereOfflineInCoada {
  idempotencyKey: string;
  payload: Omit<CerereRequest, 'captchaId' | 'captchaRaspuns'>;
  salvataLa: string;
}

interface ResqCetateanSchema extends DBSchema {
  cereri_offline: {
    key: string; // idempotencyKey (UUID)
    value: CerereOfflineInCoada;
  };
}

const NUME_DB = 'resq-cetatean-offline';
const VERSIUNE_DB = 1;

let dbPromise: Promise<IDBPDatabase<ResqCetateanSchema>> | null = null;

function getDb() {
  if (!dbPromise) {
    dbPromise = openDB<ResqCetateanSchema>(NUME_DB, VERSIUNE_DB, {
      upgrade(db) {
        if (!db.objectStoreNames.contains('cereri_offline')) {
          db.createObjectStore('cereri_offline', { keyPath: 'idempotencyKey' });
        }
      },
      blocking() {
        void dbPromise?.then((db) => db.close());
        dbPromise = null;
      },
    });
  }
  return dbPromise;
}

export async function resetCereriOfflinePentruTeste(): Promise<void> {
  if (dbPromise) {
    const db = await dbPromise;
    db.close();
  }
  dbPromise = null;
}

export async function salveazaCerereOffline(
  payload: Omit<CerereRequest, 'captchaId' | 'captchaRaspuns'>,
  idempotencyKey: string = genereazaIdActiune(),
): Promise<CerereOfflineInCoada> {
  const db = await getDb();
  const intrare: CerereOfflineInCoada = {
    idempotencyKey,
    payload,
    salvataLa: new Date().toISOString(),
  };
  await db.put('cereri_offline', intrare);
  return intrare;
}

export async function citesteCereriOffline(): Promise<CerereOfflineInCoada[]> {
  const db = await getDb();
  const lista = await db.getAll('cereri_offline');
  return lista.sort((a, b) => a.salvataLa.localeCompare(b.salvataLa));
}

export async function numaraCereriOffline(): Promise<number> {
  const db = await getDb();
  return db.count('cereri_offline');
}

export async function stergeCerereOffline(idempotencyKey: string): Promise<void> {
  const db = await getDb();
  await db.delete('cereri_offline', idempotencyKey);
}

/** Păstrează DOAR codul public de urmărire în localStorage (niciodată codul de confirmare!). */
export function salveazaCerereActiva(codUrmarire: string, judetCod: string): void {
  try {
    const valoare: CerereActivaLocal = {
      codUrmarire: codUrmarire.trim().toUpperCase(),
      judetCod,
      salvataLa: new Date().toISOString(),
    };
    localStorage.setItem(CHEIE_CERERE_ACTIVA, JSON.stringify(valoare));
  } catch {
    // localStorage indisponibil
  }
}

export function citesteCerereActiva(): CerereActivaLocal | null {
  try {
    const brut = localStorage.getItem(CHEIE_CERERE_ACTIVA);
    if (!brut) return null;
    const parsed = JSON.parse(brut) as Partial<CerereActivaLocal>;
    if (!parsed || typeof parsed.codUrmarire !== 'string') return null;
    return {
      codUrmarire: parsed.codUrmarire,
      judetCod: typeof parsed.judetCod === 'string' ? parsed.judetCod : '',
      salvataLa: typeof parsed.salvataLa === 'string' ? parsed.salvataLa : '',
    };
  } catch {
    return null;
  }
}

export function stergeCerereActiva(): void {
  try {
    localStorage.removeItem(CHEIE_CERERE_ACTIVA);
  } catch {
    // localStorage indisponibil
  }
}
