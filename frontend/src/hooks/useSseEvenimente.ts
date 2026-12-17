import { useEffect, useRef, useState } from 'react';
import { tokenValid } from '../api/client';

export interface EvenimentSsePayload {
  tip: string;
  judetCod: string | null;
  entitateId: number | null;
  mesaj: string;
  timestamp: string;
}

const TIPURI_IMPLICITE = [
  'CERERE_NOUA',
  'CERERE_ACTUALIZATA',
  'ALOCARE_CONFIRMATA',
  'MISIUNE_ACTUALIZATA',
  'ALERTA_NOUA',
  'NOTITA_NOUA',
];

/**
 * Abonare Server-Sent Events (/api/evenimente/stream) pentru actualizări în timp real pe coadă,
 * hartă și alerte (IMPLEMENTARE.md — Etapa 3). Polling-ul la 10s rămâne rezervă automată dacă
 * conexiunea SSE cade sau lipsește suportul EventSource.
 */
export function useSseEvenimente(
  onEveniment: (ev: EvenimentSsePayload) => void,
  optiuni?: { activ?: boolean; tipuri?: string[] },
) {
  const activ = optiuni?.activ ?? true;
  const tipuriCheie = (optiuni?.tipuri ?? TIPURI_IMPLICITE).join(',');
  const [conectat, setConectat] = useState(false);
  const callbackRef = useRef(onEveniment);

  useEffect(() => {
    callbackRef.current = onEveniment;
  }, [onEveniment]);

  useEffect(() => {
    if (!activ || typeof EventSource === 'undefined') {
      setConectat(false);
      return;
    }
    const token = tokenValid();
    if (!token) {
      setConectat(false);
      return;
    }

    const baseUrl = import.meta.env.VITE_API_URL || '/api';
    const url = `${baseUrl.replace(/\/$/, '')}/evenimente/stream?token=${encodeURIComponent(token)}`;
    const sursa = new EventSource(url);

    sursa.addEventListener('CONECTAT', () => setConectat(true));
    sursa.onopen = () => setConectat(true);
    sursa.onerror = () => setConectat(false);

    const tipuri = tipuriCheie.split(',').filter(Boolean);
    const handler = (e: MessageEvent) => {
      try {
        const parsed = JSON.parse(String(e.data)) as EvenimentSsePayload;
        callbackRef.current(parsed);
      } catch {
        callbackRef.current({
          tip: e.type || 'MESAJ',
          judetCod: null,
          entitateId: null,
          mesaj: String(e.data ?? ''),
          timestamp: new Date().toISOString(),
        });
      }
    };

    for (const tip of tipuri) {
      sursa.addEventListener(tip, handler);
    }

    return () => {
      for (const tip of tipuri) {
        sursa.removeEventListener(tip, handler);
      }
      sursa.close();
      setConectat(false);
    };
  }, [activ, tipuriCheie]);

  return { conectat };
}
