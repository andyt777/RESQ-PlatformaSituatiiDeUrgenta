import { useCallback, useEffect, useRef, useState } from 'react';

export interface StarePolling<T> {
  /** Ultimele date primite pentru funcția curentă; `undefined` până la primul răspuns. */
  date: T | undefined;
  /** Eroarea ultimei cereri (dacă a eșuat); datele anterioare rămân disponibile. */
  eroare: unknown;
  /** true până la primul răspuns pentru funcția curentă (ex. după schimbarea filtrelor). */
  incarca: boolean;
  ultimaActualizare: Date | null;
  /** Cerere imediată; anulează cererea în curs (răspunsul ei vechi este ignorat). */
  reincarca: () => Promise<void>;
}

interface StareInterna<T> {
  date: T | undefined;
  eroare: unknown;
  incarca: boolean;
  ultimaActualizare: Date | null;
}

/**
 * Polling cu ordonarea cererilor: doar răspunsul ultimei cereri pornite se aplică, deci un
 * răspuns lent pentru filtre vechi nu poate suprascrie rezultatul pentru filtrele noi.
 *
 * - `fn` trebuie să fie stabilă (useCallback); când identitatea ei se schimbă, datele se resetează
 *   și se face imediat o cerere nouă.
 * - Pauză cât timp tab-ul este ascuns (`document.hidden`); la revenire se reîmprospătează imediat.
 * - Tick-urile nu se suprapun: dacă o cerere este încă în zbor, tick-ul se sare.
 */
export function usePolling<T>(
  fn: (semnal: AbortSignal) => Promise<T>,
  intervalMs: number,
  optiuni: { activ?: boolean } = {},
): StarePolling<T> {
  const activ = optiuni.activ ?? true;
  const [stare, setStare] = useState<StareInterna<T>>({
    date: undefined,
    eroare: null,
    incarca: activ,
    ultimaActualizare: null,
  });

  const secventaRef = useRef(0);
  const controllerRef = useRef<AbortController | null>(null);
  const inZborRef = useRef(false);

  const executa = useCallback(
    async (fortat: boolean) => {
      if (!fortat && inZborRef.current) return;
      controllerRef.current?.abort();
      const controller = new AbortController();
      controllerRef.current = controller;
      const secventa = ++secventaRef.current;
      inZborRef.current = true;
      try {
        const date = await fn(controller.signal);
        if (secventa !== secventaRef.current) return;
        setStare({ date, eroare: null, incarca: false, ultimaActualizare: new Date() });
      } catch (err) {
        if (secventa !== secventaRef.current) return;
        setStare((prev) => ({ ...prev, eroare: err, incarca: false }));
      } finally {
        if (secventa === secventaRef.current) {
          inZborRef.current = false;
        }
      }
    },
    [fn],
  );

  const invalideaza = useCallback(() => {
    secventaRef.current += 1;
    controllerRef.current?.abort();
    controllerRef.current = null;
    inZborRef.current = false;
  }, []);

  useEffect(() => {
    if (!activ) {
      invalideaza();
      return;
    }
    setStare({ date: undefined, eroare: null, incarca: true, ultimaActualizare: null });

    let timer: number | undefined;
    const porneste = () => {
      if (timer === undefined) {
        timer = window.setInterval(() => void executa(false), intervalMs);
      }
    };
    const opreste = () => {
      if (timer !== undefined) {
        window.clearInterval(timer);
        timer = undefined;
      }
    };
    const laSchimbareVizibilitate = () => {
      if (document.hidden) {
        opreste();
      } else {
        void executa(true);
        porneste();
      }
    };

    void executa(true);
    if (!document.hidden) porneste();
    document.addEventListener('visibilitychange', laSchimbareVizibilitate);
    return () => {
      opreste();
      document.removeEventListener('visibilitychange', laSchimbareVizibilitate);
      invalideaza();
    };
  }, [executa, intervalMs, activ, invalideaza]);

  const reincarca = useCallback(() => executa(true), [executa]);

  return { ...stare, reincarca };
}
