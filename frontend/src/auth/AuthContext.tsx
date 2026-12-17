import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from 'react';
import { Navigate, useLocation, useNavigate } from 'react-router-dom';
import {
  citesteSesiune,
  esteSesiuneExpirata,
  EVENIMENT_DELOGARE,
  salveazaSesiune,
  stergeSesiune,
} from '../api/client';
import { loginApi, logoutApi } from '../api/endpoints';
import { stergeDateLocaleUtilizator } from '../offline/db';
import type { LoginDto, Rol } from '../types/api';

export interface StareLocatieLogin {
  from?: string;
  motiv?: 'expirat';
}

interface AuthContextValue {
  utilizator: LoginDto | null;
  /** true dacă tokenul a expirat, dar sesiunea e păstrată pentru modul offline. */
  sesiuneExpirata: boolean;
  login: (email: string, parola: string) => Promise<LoginDto>;
  /**
   * Delogare explicită: anunță serverul (best effort), șterge datele locale ale utilizatorului
   * (misiuni, profil, rezultate) și, doar dacă `stergeCoada` este true, coada de acțiuni nesincronizate.
   */
  logout: (optiuni?: { stergeCoada?: boolean }) => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

// Cel mai mare delay acceptat de setTimeout (~24,8 zile).
const MAX_TIMEOUT_MS = 2_147_483_647;

// eslint-disable-next-line react-refresh/only-export-components
export function rutaAcasaPentruRol(rol: Rol): string {
  switch (rol) {
    case 'ADMIN':
      return '/admin';
    case 'COORDONATOR':
      return '/coordonator';
    case 'VOLUNTAR':
      return '/voluntar';
    case 'SPITAL':
      return '/spital';
    case 'PARTENER':
      return '/partener';
    case 'INGINER':
      return '/inginer';
  }
}

function locatieCurenta(): string {
  return `${window.location.pathname}${window.location.search}`;
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [utilizator, setUtilizator] = useState<LoginDto | null>(() => citesteSesiune());
  const [sesiuneExpirata, setSesiuneExpirata] = useState<boolean>(() => {
    const s = citesteSesiune();
    return s !== null && esteSesiuneExpirata(s);
  });
  const navigate = useNavigate();

  const trimiteLaLogin = useCallback(
    (motiv?: 'expirat') => {
      const stare: StareLocatieLogin = { from: locatieCurenta(), ...(motiv ? { motiv } : {}) };
      navigate('/login', { replace: true, state: stare });
    },
    [navigate],
  );

  const logout = useCallback(
    async (optiuni?: { stergeCoada?: boolean }) => {
      const sesiune = citesteSesiune();
      if (sesiune && !esteSesiuneExpirata(sesiune) && navigator.onLine) {
        try {
          await logoutApi();
        } catch {
          // Best effort: delogarea locală continuă și fără server (offline, 404 pe un backend vechi etc.).
        }
      }
      if (sesiune) {
        try {
          await stergeDateLocaleUtilizator(sesiune.id, { inclusivCoada: optiuni?.stergeCoada === true });
        } catch (err) {
          console.warn('Nu s-au putut șterge datele offline la delogare.', err);
        }
      }
      stergeSesiune();
      setUtilizator(null);
      setSesiuneExpirata(false);
      navigate('/login', { replace: true });
    },
    [navigate],
  );

  // 401 de la server: tokenul a expirat sau a fost invalidat. Coada offline rămâne în IndexedDB
  // și se trimite după reautentificare.
  useEffect(() => {
    const laDelogare = () => {
      setUtilizator(null);
      setSesiuneExpirata(false);
      trimiteLaLogin('expirat');
    };
    window.addEventListener(EVENIMENT_DELOGARE, laDelogare);
    return () => window.removeEventListener(EVENIMENT_DELOGARE, laDelogare);
  }, [trimiteLaLogin]);

  // Expirarea tokenului: offline păstrăm sesiunea (voluntarul lucrează din cache și pune acțiuni
  // în coadă); online trimitem la login, fără să atingem coada.
  useEffect(() => {
    if (!utilizator) return;
    const verifica = () => {
      const expirata = esteSesiuneExpirata(utilizator);
      setSesiuneExpirata(expirata);
      if (expirata && navigator.onLine) {
        stergeSesiune();
        setUtilizator(null);
        setSesiuneExpirata(false);
        trimiteLaLogin('expirat');
      }
    };
    verifica();

    let timer: number | undefined;
    const ramas = utilizator.expiraLa ? new Date(utilizator.expiraLa).getTime() - Date.now() : NaN;
    if (Number.isFinite(ramas) && ramas > 0 && ramas < MAX_TIMEOUT_MS) {
      timer = window.setTimeout(verifica, ramas + 1000);
    }
    window.addEventListener('online', verifica);
    return () => {
      if (timer !== undefined) window.clearTimeout(timer);
      window.removeEventListener('online', verifica);
    };
  }, [utilizator, trimiteLaLogin]);

  const login = useCallback(async (email: string, parola: string) => {
    const sesiune = await loginApi(email, parola);
    salveazaSesiune(sesiune);
    setUtilizator(sesiune);
    setSesiuneExpirata(false);
    return sesiune;
  }, []);

  return (
    <AuthContext.Provider value={{ utilizator, sesiuneExpirata, login, logout }}>
      {children}
    </AuthContext.Provider>
  );
}

// eslint-disable-next-line react-refresh/only-export-components
export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth trebuie folosit în interiorul AuthProvider.');
  return ctx;
}

export function RutaProtejata({
  roluri,
  children,
}: {
  roluri: Rol[];
  children: ReactNode;
}) {
  const { utilizator } = useAuth();
  const location = useLocation();

  if (!utilizator) {
    const stare: StareLocatieLogin = { from: `${location.pathname}${location.search}` };
    return <Navigate to="/login" state={stare} replace />;
  }
  if (!roluri.includes(utilizator.rol)) {
    return <Navigate to={rutaAcasaPentruRol(utilizator.rol)} replace />;
  }
  return <>{children}</>;
}
