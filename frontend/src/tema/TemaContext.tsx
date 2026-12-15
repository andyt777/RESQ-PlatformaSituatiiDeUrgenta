import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import { useAuth } from '../auth/AuthContext';

export const CHEIE_TEMA_DISPECERAT = 'resq_tema_dispecerat';

interface TemaContextValue {
  /** Preferința coordonatorului pentru modul întunecat „Dispecerat” (persistată în localStorage). */
  modDispecerat: boolean;
  /** true când modul „Dispecerat” este activ efectiv pe ecranul curent. */
  activPeEcran: boolean;
  comutaModDispecerat: () => void;
}

const TemaContext = createContext<TemaContextValue | null>(null);

function citestePreferinta(): boolean {
  try {
    return localStorage.getItem(CHEIE_TEMA_DISPECERAT) === 'dispecerat';
  } catch {
    return false;
  }
}

/**
 * Modul întunecat „Dispecerat” (IMPLEMENTARE.md §5): gândit pentru turele lungi ale
 * coordonatorilor. Pe ecranele publice de criză (neautentificat) pagina rămâne luminoasă.
 */
export function TemaProvider({ children }: { children: ReactNode }) {
  const { utilizator } = useAuth();
  const [modDispecerat, setModDispecerat] = useState<boolean>(citestePreferinta);

  const comutaModDispecerat = useCallback(() => {
    setModDispecerat((prev) => {
      const urmator = !prev;
      try {
        localStorage.setItem(CHEIE_TEMA_DISPECERAT, urmator ? 'dispecerat' : 'zi');
      } catch {
        // localStorage indisponibil
      }
      return urmator;
    });
  }, []);

  const eligibilDispecerat = utilizator?.rol === 'COORDONATOR' || utilizator?.rol === 'ADMIN';
  const activPeEcran = Boolean(eligibilDispecerat && modDispecerat);

  useEffect(() => {
    const radacina = document.documentElement;
    if (activPeEcran) {
      radacina.setAttribute('data-tema', 'dispecerat');
    } else {
      radacina.removeAttribute('data-tema');
    }
  }, [activPeEcran]);

  const valoare = useMemo<TemaContextValue>(
    () => ({ modDispecerat, activPeEcran, comutaModDispecerat }),
    [modDispecerat, activPeEcran, comutaModDispecerat],
  );

  return <TemaContext.Provider value={valoare}>{children}</TemaContext.Provider>;
}

// eslint-disable-next-line react-refresh/only-export-components
export function useTema(): TemaContextValue {
  const ctx = useContext(TemaContext);
  if (!ctx) {
    throw new Error('useTema trebuie folosit în interiorul TemaProvider.');
  }
  return ctx;
}
