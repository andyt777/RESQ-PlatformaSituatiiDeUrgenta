import { createContext, useCallback, useContext, useMemo, useState, type ReactNode } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { getAlerte } from '../api/endpoints';
import { useAuth } from '../auth/AuthContext';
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
 * TanStack Query + SSE pentru `/alerte` (Etapa 7 — înlocuiește polling-ul manual),
 * partajat de header (AlertePanel) și dashboard.
 */
export function AlerteProvider({ children }: { children: ReactNode }) {
  const { utilizator, sesiuneExpirata } = useAuth();
  const activ = utilizator?.rol === 'COORDONATOR' && !sesiuneExpirata;
  const queryClient = useQueryClient();

  const { data: date, refetch } = useQuery({
    queryKey: ['alerte-necitite', utilizator?.id ?? 0],
    queryFn: ({ signal }) => getAlerte(signal),
    enabled: activ,
    refetchInterval: activ ? INTERVAL_ALERTE_MS : false,
    staleTime: 5_000,
  });

  const [ascunse, setAscunse] = useState<ReadonlySet<number>>(() => new Set());

  const reincarca = useCallback(async () => {
    await refetch();
  }, [refetch]);

  // Reîncărcare instantă prin SSE când apare o alertă nouă; TanStack Query rămâne rezervă.
  useSseEvenimente(
    useCallback(() => {
      void queryClient.invalidateQueries({ queryKey: ['alerte-necitite'] });
    }, [queryClient]),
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
