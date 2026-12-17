import { openDB, type DBSchema, type IDBPDatabase } from 'idb';

/**
 * Criptare locală AES-256-GCM prin WebCrypto cu cheie neexportabilă (extractable: false)
 * păstrată în IndexedDB (IMPLEMENTARE.md — Etapa 7).
 * În medii non-HTTPS sau fără WebCrypto, degradează transparent fără să blocheze modul offline.
 */

interface CheiSchema extends DBSchema {
  chei: {
    key: string;
    value: CryptoKey;
  };
}

const DB_CHEI = 'resq-chei-locale';
const ID_CHEIE = 'aes-gcm-v1';
const PREFIX_CIFRAT = 'wc1:';

let dbCheiPromise: Promise<IDBPDatabase<CheiSchema>> | null = null;
let cheieMemorie: CryptoKey | null = null;

function areWebCrypto(): boolean {
  return typeof crypto !== 'undefined' && typeof crypto.subtle !== 'undefined' && typeof crypto.subtle.generateKey === 'function';
}

async function obtineCheieNeexportabila(): Promise<CryptoKey | null> {
  if (!areWebCrypto()) return null;
  if (cheieMemorie) return cheieMemorie;

  try {
    if (!dbCheiPromise) {
      dbCheiPromise = openDB<CheiSchema>(DB_CHEI, 1, {
        upgrade(db) {
          if (!db.objectStoreNames.contains('chei')) {
            db.createObjectStore('chei');
          }
        },
      });
    }
    const db = await dbCheiPromise;
    const existenta = await db.get('chei', ID_CHEIE);
    if (existenta) {
      cheieMemorie = existenta;
      return existenta;
    }
    const noua = await crypto.subtle.generateKey({ name: 'AES-GCM', length: 256 }, false, ['encrypt', 'decrypt']);
    await db.put('chei', noua, ID_CHEIE);
    cheieMemorie = noua;
    return noua;
  } catch {
    // În fake-indexeddb (teste Vitest/Node), stocarea CryptoKey în IDB nu este suportată: generăm cheia în memorie.
    try {
      const noua = await crypto.subtle.generateKey({ name: 'AES-GCM', length: 256 }, false, ['encrypt', 'decrypt']);
      cheieMemorie = noua;
      return noua;
    } catch {
      return null;
    }
  }
}

function bytesLaBase64(bytes: Uint8Array): string {
  let bin = '';
  for (let i = 0; i < bytes.length; i++) bin += String.fromCharCode(bytes[i]);
  return btoa(bin);
}

function base64LaBytes(b64: string): Uint8Array {
  const bin = atob(b64);
  const out = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
  return out;
}

export async function cripteazaTextLocal(clar: string): Promise<string> {
  if (!clar || clar.startsWith(PREFIX_CIFRAT)) return clar;
  const cheie = await obtineCheieNeexportabila();
  if (!cheie) return clar;
  try {
    const iv = crypto.getRandomValues(new Uint8Array(12));
    const date = new TextEncoder().encode(clar);
    const cifrat = new Uint8Array(await crypto.subtle.encrypt({ name: 'AES-GCM', iv }, cheie, date));
    const combinat = new Uint8Array(iv.length + cifrat.length);
    combinat.set(iv, 0);
    combinat.set(cifrat, iv.length);
    return PREFIX_CIFRAT + bytesLaBase64(combinat);
  } catch {
    return clar;
  }
}

export async function decripteazaTextLocal(valoare: string): Promise<string> {
  if (!valoare || !valoare.startsWith(PREFIX_CIFRAT)) return valoare;
  const cheie = await obtineCheieNeexportabila();
  if (!cheie) return valoare;
  try {
    const combinat = base64LaBytes(valoare.slice(PREFIX_CIFRAT.length));
    const iv = combinat.slice(0, 12);
    const cifrat = combinat.slice(12);
    const clar = await crypto.subtle.decrypt({ name: 'AES-GCM', iv }, cheie, cifrat);
    return new TextDecoder().decode(clar);
  } catch {
    return valoare;
  }
}

export function esteTextCriptatLocal(valoare: string): boolean {
  return typeof valoare === 'string' && valoare.startsWith(PREFIX_CIFRAT);
}

export function resetCheieLocalaPentruTeste(): void {
  cheieMemorie = null;
  dbCheiPromise = null;
}
