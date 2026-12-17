import { createContext, useCallback, useContext, useMemo, useState, type ReactNode } from 'react';
import { getAlerte } from '../api/endpoints';
import { useAuth } from '../auth/AuthContext';
import { usePolling } from '../hooks/usePolling';
import { useSseEvenimente } from '../hooks/useSseEvenimente';
import type { AlertaDto } from '../types/api';

interface AlerteContextValue {
  /** Alertele necitite (gol pentru alte roluri decât COORDONATOR). */
  alerte: AlertaDto[];
  /** true după primul răspuns de la server pentru sesiunea curentă. */
  incarcat: boolean;
  reincarca: () => Promise<void>;
  /** Ascunde imediat o alertă marcată ca citită, fără să aștepte următorul polling. */
  ascundeLocal: (id: number) => void;
}

const AlerteContext = createContext<AlerteContextValue | null>(null);

const INTERVAL_ALERTE_MS = 10_000;

/**
 * Un singur polling pentru `/alerte`, partajat de header (AlertePanel) și dashboard,
 * ca să nu existe două cereri paralele la fiecare 10 secunde.
 */
export function AlerteProvider({ children }: { children: ReactNode }) {
  const { utilizator, sesiuneExpirata } = useAuth();
  const activ = utilizator?.rol === 'COORDONATOR' && !sesiuneExpirata;

  const incarca = useCallback((semnal: AbortSignal) => getAlerte(semnal), []);
  const { date, reincarca } = usePolling(incarca, INTERVAL_ALERTE_MS, { activ });
  const [ascunse, setAscunse] = useState<ReadonlySet<number>>(() => new Set());

  // Reîncărcare instantă prin SSE când apare o alertă nouă; polling-ul la 10s rămâne rezervă.
  useSseEvenimente(
    useCallback(() => {
      void reincarca();
    }, [reincarca]),
    { activ, tipuri: ['ALERTA_NOUA'] },
  );

  const ascundeLocal = useCallback((id: number) => {
    setAscunse((prev) => new Set(prev).add(id));
  }, []);

  const valoare = useMemo<AlerteContextValue>(() => {
    const alerte = activ ? (date ?? []).filter((a) => !ascunse.has(a.id)) : [];
    return { alerte, incarcat: activ && date !== undefined, reincarca, ascundeLocal };
  }, [activ, date, ascunse, reincarca, ascundeLocal]);

  return <AlerteContext.Provider value={valoare}>{children}</AlerteContext.Provider>;
}

// eslint-disable-next-line react-refresh/only-export-components
export function useAlerte(): AlerteContextValue {
  const ctx = useContext(AlerteContext);
  if (!ctx) throw new Error('useAlerte trebuie folosit în interiorul AlerteProvider.');
  return ctx;
}
