import axios from 'axios';
import type { EroareDto, LoginDto } from '../types/api';

export const CHEIE_AUTH = 'resq_auth';
export const EVENIMENT_DELOGARE = 'resq:delogare';

/**
 * Citește sesiunea salvată, CHIAR DACĂ tokenul a expirat. Un voluntar offline cu tokenul expirat
 * trebuie să-și vadă în continuare misiunile din cache și să poată pune acțiuni în coadă;
 * AuthProvider decide când sesiunea expirată duce la login (doar când există conexiune).
 */
export function citesteSesiune(): LoginDto | null {
  try {
    const brut = localStorage.getItem(CHEIE_AUTH);
    if (!brut) return null;
    const sesiune = JSON.parse(brut) as LoginDto;
    if (!sesiune || typeof sesiune.token !== 'string' || typeof sesiune.id !== 'number') {
      localStorage.removeItem(CHEIE_AUTH);
      return null;
    }
    return sesiune;
  } catch {
    localStorage.removeItem(CHEIE_AUTH);
    return null;
  }
}

export function esteSesiuneExpirata(sesiune: LoginDto | null, acum: number = Date.now()): boolean {
  if (!sesiune) return true;
  if (!sesiune.expiraLa) return false;
  const expiraLa = new Date(sesiune.expiraLa).getTime();
  return Number.isNaN(expiraLa) || expiraLa <= acum;
}

/** Tokenul sesiunii curente, doar dacă nu a expirat. */
export function tokenValid(): string | null {
  const sesiune = citesteSesiune();
  return sesiune && !esteSesiuneExpirata(sesiune) ? sesiune.token : null;
}

export function salveazaSesiune(sesiune: LoginDto): void {
  localStorage.setItem(CHEIE_AUTH, JSON.stringify(sesiune));
}

export function stergeSesiune(): void {
  localStorage.removeItem(CHEIE_AUTH);
}

const api = axios.create({
  baseURL: import.meta.env.VITE_API_URL || '/api',
  timeout: 15000,
  headers: {
    'Content-Type': 'application/json',
  },
});

api.interceptors.request.use((config) => {
  // Un token expirat nu se mai trimite: serverul l-ar respinge oricum.
  const token = tokenValid();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  try {
    const limba = localStorage.getItem('resq_limba');
    if (limba) {
      config.headers['Accept-Language'] = limba === 'ua' ? 'uk' : limba;
    }
  } catch {
    // localStorage indisponibil în teste Node
  }
  return config;
});

api.interceptors.response.use(
  (response) => response,
  (error) => {
    if (axios.isAxiosError(error) && error.response?.status === 401) {
      const url = error.config?.url || '';
      // La login e doar parolă greșită; la logout delogarea e oricum în curs.
      // La alte endpoint-uri tokenul a expirat sau a fost invalidat.
      if (!url.includes('/auth/login') && !url.includes('/auth/logout')) {
        stergeSesiune();
        window.dispatchEvent(new Event(EVENIMENT_DELOGARE));
      }
    }
    return Promise.reject(error);
  },
);

export function extrageMesajEroare(err: unknown, implicit = 'A apărut o eroare. Încearcă din nou.'): string {
  if (axios.isAxiosError(err)) {
    const data = err.response?.data as Partial<EroareDto> | undefined;
    if (data?.mesaj) return data.mesaj;
    if (!err.response) {
      return 'Nu există conexiune la server.';
    }
  }
  if (err instanceof Error && err.message) {
    return err.message;
  }
  return implicit;
}

export function esteEroareDeRetea(err: unknown): boolean {
  if (!navigator.onLine) return true;
  return axios.isAxiosError(err) && !err.response;
}

export default api;
