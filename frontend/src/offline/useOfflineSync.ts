import { useCallback, useEffect, useRef, useState } from 'react';
import { esteSesiuneExpirata, citesteSesiune, extrageMesajEroare } from '../api/client';
import { sincronizeazaOffline } from '../api/endpoints';
import type { TipActiuneOffline } from '../types/api';
import {
  adaugaActiuneOffline,
  citesteCoadaOffline,
  citesteRezultateSync,
  stergeRezultateSync,
  type ActiuneInCoada,
  type RezultatSincronizareLocal,
} from './db';
import { SincronizatorOffline, type RaportSincronizare } from './sincronizare';

/** Interval de reîncercare cât timp există acțiuni în coadă și suntem online. */
const INTERVAL_REINCERCARE_MS = 30_000;

// Un singur sincronizator per utilizator la nivel de modul: garda de reintrare rămâne validă
// chiar dacă pagina se demontează și se remontează (StrictMode, navigare) în timpul unei sincronizări.
const sincronizatoare = new Map<number, SincronizatorOffline>();

function poateTrimite(): boolean {
  return navigator.onLine && !esteSesiuneExpirata(citesteSesiune());
}

function obtineSincronizator(utilizatorId: number): SincronizatorOffline {
  let s = sincronizatoare.get(utilizatorId);
  if (!s) {
    s = new SincronizatorOffline(utilizatorId, sincronizeazaOffline, poateTrimite);
    sincronizatoare.set(utilizatorId, s);
  }
  return s;
}

export interface RezultatInregistrare {
  actiune: ActiuneInCoada;
  /** Rezultatul serverului, dacă acțiunea a fost deja sincronizată; altfel a rămas în coadă. */
  rezultat?: RezultatSincronizareLocal;
}

export interface OfflineSync {
  online: boolean;
  coada: ActiuneInCoada[];
  rezultate: RezultatSincronizareLocal[];
  sincronizeazaInCurs: boolean;
  eroareSync: string | null;
  /** Pune acțiunea în coadă și, dacă suntem online, o trimite imediat prin endpointul idempotent. */
  inregistreazaActiune: (
    tip: TipActiuneOffline,
    misiuneId: number,
    codConfirmare?: string,
  ) => Promise<RezultatInregistrare>;
  sincronizeaza: () => Promise<RaportSincronizare | null>;
  inchideRezultate: () => Promise<void>;
  marcheazaOffline: () => void;
}

/**
 * Starea modului offline al voluntarului: coada din IndexedDB, rezultatele ultimelor sincronizări
 * și declanșarea sincronizării (la montare, la evenimentul `online`, periodic și după fiecare acțiune).
 */
export function useOfflineSync(
  utilizatorId: number,
  laSincronizare?: (raport: RaportSincronizare) => void | Promise<void>,
): OfflineSync {
  const [online, setOnline] = useState<boolean>(navigator.onLine);
  const [coada, setCoada] = useState<ActiuneInCoada[]>([]);
  const [rezultate, setRezultate] = useState<RezultatSincronizareLocal[]>([]);
  const [sincronizeazaInCurs, setSincronizeazaInCurs] = useState(false);
  const [eroareSync, setEroareSync] = useState<string | null>(null);

  const laSincronizareRef = useRef(laSincronizare);
  useEffect(() => {
    laSincronizareRef.current = laSincronizare;
  }, [laSincronizare]);

  const reincarcaLocal = useCallback(async () => {
    if (!utilizatorId) return;
    const [lista, rez] = await Promise.all([citesteCoadaOffline(utilizatorId), citesteRezultateSync(utilizatorId)]);
    setCoada(lista);
    setRezultate(rez);
  }, [utilizatorId]);

  const sincronizeaza = useCallback(async (): Promise<RaportSincronizare | null> => {
    if (!utilizatorId) return null;
    const sincronizator = obtineSincronizator(utilizatorId);
    setSincronizeazaInCurs(true);
    try {
      const raport = await sincronizator.sincronizeaza();
      if (raport.oprit === 'retea') {
        setOnline(false);
      } else {
        setOnline(navigator.onLine);
      }
      if (raport.oprit === 'tranzitorie') {
        setEroareSync(
          extrageMesajEroare(
            raport.eroare,
            'Serverul nu a putut procesa sincronizarea. Acțiunile rămân în coadă și se retrimit automat.',
          ),
        );
      } else if (!raport.oprit) {
        setEroareSync(null);
      }
      if (raport.rezultate.length > 0) {
        await laSincronizareRef.current?.(raport);
      }
      return raport;
    } catch (err) {
      // Eroare locală (ex. IndexedDB indisponibil): nu pierdem nimic, coada rămâne.
      setEroareSync(extrageMesajEroare(err, 'Eroare locală la sincronizare.'));
      return null;
    } finally {
      if (!sincronizator.ruleaza) setSincronizeazaInCurs(false);
      await reincarcaLocal().catch(() => undefined);
    }
  }, [utilizatorId, reincarcaLocal]);

  const inregistreazaActiune = useCallback(
    async (tip: TipActiuneOffline, misiuneId: number, codConfirmare?: string): Promise<RezultatInregistrare> => {
      const actiune = await adaugaActiuneOffline(utilizatorId, {
        tip,
        misiuneId,
        ...(codConfirmare !== undefined ? { codConfirmare } : {}),
      });
      await reincarcaLocal();
      if (!navigator.onLine) {
        setOnline(false);
        return { actiune };
      }
      const raport = await sincronizeaza();
      return { actiune, rezultat: raport?.rezultate.find((r) => r.id === actiune.id) };
    },
    [utilizatorId, reincarcaLocal, sincronizeaza],
  );

  const inchideRezultate = useCallback(async () => {
    setRezultate([]);
    if (utilizatorId) await stergeRezultateSync(utilizatorId);
  }, [utilizatorId]);

  const marcheazaOffline = useCallback(() => setOnline(false), []);

  // Încărcare inițială + sincronizare la montare
  useEffect(() => {
    if (!utilizatorId) return;
    void (async () => {
      await reincarcaLocal().catch(() => undefined);
      if (navigator.onLine) await sincronizeaza();
    })();
  }, [utilizatorId, reincarcaLocal, sincronizeaza]);

  // Evenimentele online/offline ale browserului
  useEffect(() => {
    const laOnline = () => {
      setOnline(true);
      void sincronizeaza();
    };
    const laOffline = () => setOnline(false);
    window.addEventListener('online', laOnline);
    window.addEventListener('offline', laOffline);
    return () => {
      window.removeEventListener('online', laOnline);
      window.removeEventListener('offline', laOffline);
    };
  }, [sincronizeaza]);

  // Reîncercare periodică (ex. după 5xx sau server inaccesibil deși browserul e online)
  // cât timp există acțiuni în așteptare.
  const areCoada = coada.length > 0;
  useEffect(() => {
    if (!areCoada) return;
    const timer = window.setInterval(() => {
      if (navigator.onLine) void sincronizeaza();
    }, INTERVAL_REINCERCARE_MS);
    return () => window.clearInterval(timer);
  }, [areCoada, sincronizeaza]);

  return {
    online,
    coada,
    rezultate,
    sincronizeazaInCurs,
    eroareSync,
    inregistreazaActiune,
    sincronizeaza,
    inchideRezultate,
    marcheazaOffline,
  };
}
