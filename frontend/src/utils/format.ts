import type { Abilitate, NivelUrgenta, StatusCerere, StatusMisiune, TipAlerta } from '../types/api';

export function formateazaData(iso: string | null | undefined): string {
  if (!iso) return '—';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return iso;
  return new Intl.DateTimeFormat('ro-RO', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  }).format(d);
}

export function formateazaMinute(minute: number | null | undefined): string {
  if (minute === null || minute === undefined) return '—';
  if (minute < 60) return `${minute} min`;
  const ore = Math.floor(minute / 60);
  const rest = minute % 60;
  return rest === 0 ? `${ore} h` : `${ore} h ${rest} min`;
}

export const ETICHETE_NIVEL: Record<NivelUrgenta, string> = {
  CRITIC: 'Critic',
  RIDICAT: 'Ridicat',
  MEDIU: 'Mediu',
  SCAZUT: 'Scăzut',
};

export const CLASE_NIVEL: Record<NivelUrgenta, string> = {
  CRITIC: 'bg-red-100 text-red-800 border-red-300',
  RIDICAT: 'bg-orange-100 text-orange-800 border-orange-300',
  MEDIU: 'bg-amber-100 text-amber-800 border-amber-300',
  SCAZUT: 'bg-sky-100 text-sky-800 border-sky-300',
};

export const CULORI_NIVEL_HEX: Record<NivelUrgenta, string> = {
  CRITIC: '#dc2626',
  RIDICAT: '#ea580c',
  MEDIU: '#d97706',
  SCAZUT: '#0284c7',
};

export const ETICHETE_STATUS_CERERE: Record<StatusCerere, string> = {
  NOUA: 'Nouă',
  ALOCATA: 'Alocată',
  IN_LIVRARE: 'În livrare',
  REZOLVATA: 'Rezolvată',
  DUPLICAT: 'Duplicat',
};

export const CLASE_STATUS_CERERE: Record<StatusCerere, string> = {
  NOUA: 'bg-slate-100 text-slate-800 border-slate-300',
  ALOCATA: 'bg-indigo-100 text-indigo-800 border-indigo-300',
  IN_LIVRARE: 'bg-amber-100 text-amber-800 border-amber-300',
  REZOLVATA: 'bg-emerald-100 text-emerald-800 border-emerald-300',
  DUPLICAT: 'bg-zinc-200 text-zinc-700 border-zinc-300',
};

export const ETICHETE_STATUS_MISIUNE: Record<StatusMisiune, string> = {
  ACTIVA: 'Activă',
  IN_LIVRARE: 'În livrare',
  FINALIZATA: 'Finalizată',
  ANULATA: 'Anulată',
};

export const CLASE_STATUS_MISIUNE: Record<StatusMisiune, string> = {
  ACTIVA: 'bg-indigo-100 text-indigo-800 border-indigo-300',
  IN_LIVRARE: 'bg-amber-100 text-amber-800 border-amber-300',
  FINALIZATA: 'bg-emerald-100 text-emerald-800 border-emerald-300',
  ANULATA: 'bg-zinc-200 text-zinc-700 border-zinc-300',
};

export const ETICHETE_ABILITATE: Record<Abilitate, string> = {
  SOFER: 'Șofer',
  PRIM_AJUTOR: 'Prim ajutor',
  LOGISTICA: 'Logistică',
};

export const ETICHETE_ALERTA: Record<TipAlerta, string> = {
  STOC_SUB_PRAG: 'Stoc sub prag',
  PROGNOZA_EPUIZARE: 'Prognoză epuizare',
  MISIUNE_BLOCATA: 'Misiune blocată',
};

export const COORDONATE_JUDETE: Record<string, [number, number]> = {
  GL: [45.4353, 28.008],
  B: [44.4268, 26.1025],
  CJ: [46.7712, 23.6236],
  TM: [45.7489, 21.2087],
  IS: [47.1585, 27.6014],
  CT: [44.1598, 28.6348],
  BV: [45.6427, 25.5887],
  SB: [45.7983, 24.1256],
};

export const CENTRU_ROMANIA: [number, number] = [45.9432, 24.9668];
