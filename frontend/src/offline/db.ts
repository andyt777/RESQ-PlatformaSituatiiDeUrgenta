import { openDB, type DBSchema, type IDBPDatabase } from 'idb';
import type { ActiuneOfflineRequest, MisiuneDto, UtilizatorDto } from '../types/api';

export interface ActiuneInCoada extends ActiuneOfflineRequest {
  utilizatorId: number;
  ordine: number;
}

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
}

let dbPromise: Promise<IDBPDatabase<ResqOfflineSchema>> | null = null;

function getDb() {
  if (!dbPromise) {
    dbPromise = openDB<ResqOfflineSchema>('resq-voluntar-offline', 1, {
      upgrade(db) {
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
      },
    });
  }
  return dbPromise;
}

export async function salveazaMisiuniCache(utilizatorId: number, misiuni: MisiuneDto[]): Promise<void> {
  const db = await getDb();
  await db.put('misiuni', {
    utilizatorId,
    actualizatLa: new Date().toISOString(),
    misiuni,
  });
}

export async function citesteMisiuniCache(
  utilizatorId: number,
): Promise<{ misiuni: MisiuneDto[]; actualizatLa: string } | null> {
  const db = await getDb();
  const inregistrare = await db.get('misiuni', utilizatorId);
  if (!inregistrare) return null;
  return { misiuni: inregistrare.misiuni, actualizatLa: inregistrare.actualizatLa };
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

export async function adaugaActiuneOffline(
  utilizatorId: number,
  actiune: Omit<ActiuneOfflineRequest, 'id' | 'moment'>,
): Promise<ActiuneInCoada> {
  const db = await getDb();
  const existente = await db.getAllFromIndex('coada_actiuni', 'dupa-utilizator', utilizatorId);
  const urmOrdine = existente.reduce((max, a) => Math.max(max, a.ordine), 0) + 1;
  const id = typeof crypto !== 'undefined' && crypto.randomUUID
    ? crypto.randomUUID()
    : `act-${Date.now()}-${Math.random().toString(36).slice(2, 10)}`;

  // LocalDateTime ISO fără „Z” pentru compatibilitate directă cu Jackson LocalDateTime din backend
  const acum = new Date();
  const moment = new Date(acum.getTime() - acum.getTimezoneOffset() * 60000).toISOString().slice(0, 19);

  const intrare: ActiuneInCoada = {
    id,
    tip: actiune.tip,
    misiuneId: actiune.misiuneId,
    codConfirmare: actiune.codConfirmare,
    moment,
    utilizatorId,
    ordine: urmOrdine,
  };
  await db.put('coada_actiuni', intrare);
  return intrare;
}

export async function citesteCoadaOffline(utilizatorId: number): Promise<ActiuneInCoada[]> {
  const db = await getDb();
  const lista = await db.getAllFromIndex('coada_actiuni', 'dupa-utilizator', utilizatorId);
  return lista.sort((a, b) => a.ordine - b.ordine);
}

export async function stergeActiuniOffline(ids: string[]): Promise<void> {
  const db = await getDb();
  const tx = db.transaction('coada_actiuni', 'readwrite');
  for (const id of ids) {
    await tx.store.delete(id);
  }
  await tx.done;
}
