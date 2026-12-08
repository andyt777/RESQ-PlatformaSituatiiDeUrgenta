import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from 'react';
import { Navigate, useLocation, useNavigate } from 'react-router-dom';
import { citesteSesiune, EVENIMENT_DELOGARE, salveazaSesiune, stergeSesiune } from '../api/client';
import { loginApi } from '../api/endpoints';
import type { LoginDto, Rol } from '../types/api';

interface AuthContextValue {
  utilizator: LoginDto | null;
  login: (email: string, parola: string) => Promise<LoginDto>;
  logout: () => void;
}

const AuthContext = createContext<AuthContextValue | null>(null);

// eslint-disable-next-line react-refresh/only-export-components
export function rutaAcasaPentruRol(rol: Rol): string {
  switch (rol) {
    case 'ADMIN':
      return '/admin';
    case 'COORDONATOR':
      return '/coordonator';
    case 'VOLUNTAR':
      return '/voluntar';
  }
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [utilizator, setUtilizator] = useState<LoginDto | null>(() => citesteSesiune());
  const navigate = useNavigate();

  const logout = useCallback(() => {
    stergeSesiune();
    setUtilizator(null);
    navigate('/login', { replace: true });
  }, [navigate]);

  useEffect(() => {
    const laDelogare = () => {
      setUtilizator(null);
      navigate('/login', { replace: true });
    };
    window.addEventListener(EVENIMENT_DELOGARE, laDelogare);
    return () => window.removeEventListener(EVENIMENT_DELOGARE, laDelogare);
  }, [navigate]);

  const login = useCallback(async (email: string, parola: string) => {
    const sesiune = await loginApi(email, parola);
    salveazaSesiune(sesiune);
    setUtilizator(sesiune);
    return sesiune;
  }, []);

  return (
    <AuthContext.Provider value={{ utilizator, login, logout }}>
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
    return <Navigate to="/login" state={{ from: location.pathname }} replace />;
  }
  if (!roluri.includes(utilizator.rol)) {
    return <Navigate to={rutaAcasaPentruRol(utilizator.rol)} replace />;
  }
  return <>{children}</>;
}
