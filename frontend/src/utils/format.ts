import type {
  Abilitate,
  NivelUrgenta,
  StareVerificare,
  StatusCerere,
  StatusMisiune,
  TipAlerta,
  TipIncident,
  TipZonaHarta,
} from '../types/api';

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

/**
 * Sursă unică de adevăr pentru token-urile de culoare ale nivelurilor de urgență.
 * Toate perechile (textHex / fundalHex) respectă contrastul WCAG AA (>= 4.5:1),
 * iar roșul este rezervat exclusiv nivelului CRITIC (și urgenței 112).
 */
export interface TokenUrgenta {
  claseBadge: string;
  markerHex: string;
  fundalHex: string;
  textHex: string;
}

export const TOKENI_URGENTA: Record<NivelUrgenta, TokenUrgenta> = {
  CRITIC: {
    claseBadge: 'bg-red-100 text-red-800 border-red-300',
    markerHex: '#dc2626',
    fundalHex: '#fee2e2',
    textHex: '#991b1b',
  },
  RIDICAT: {
    claseBadge: 'bg-orange-100 text-orange-800 border-orange-300',
    markerHex: '#ea580c',
    fundalHex: '#ffedd5',
    textHex: '#9a3412',
  },
  MEDIU: {
    claseBadge: 'bg-amber-100 text-amber-800 border-amber-300',
    markerHex: '#d97706',
    fundalHex: '#fef3c7',
    textHex: '#92400e',
  },
  SCAZUT: {
    claseBadge: 'bg-sky-100 text-sky-800 border-sky-300',
    markerHex: '#0284c7',
    fundalHex: '#e0f2fe',
    textHex: '#075985',
  },
};

export const CLASE_NIVEL: Record<NivelUrgenta, string> = {
  CRITIC: TOKENI_URGENTA.CRITIC.claseBadge,
  RIDICAT: TOKENI_URGENTA.RIDICAT.claseBadge,
  MEDIU: TOKENI_URGENTA.MEDIU.claseBadge,
  SCAZUT: TOKENI_URGENTA.SCAZUT.claseBadge,
};

export const CULORI_NIVEL_HEX: Record<NivelUrgenta, string> = {
  CRITIC: TOKENI_URGENTA.CRITIC.markerHex,
  RIDICAT: TOKENI_URGENTA.RIDICAT.markerHex,
  MEDIU: TOKENI_URGENTA.MEDIU.markerHex,
  SCAZUT: TOKENI_URGENTA.SCAZUT.markerHex,
};

export const PALETA_BRAND = {
  bleumarinProfund: '#0f172a',
  portocaliuButon: '#c2410c',
  portocaliuReflectorizant: '#ea580c',
  rosuUrgenta112: '#b91c1c',
  alb: '#ffffff',
} as const;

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
  MEDIC: 'Medic',
  BARCA: 'Barcă / salvare apă',
  MASINA_4X4: 'Mașină 4x4',
  PSIHOLOG: 'Psiholog',
  INGINER_STRUCTURIST: 'Inginer structurist',
};

export const ETICHETE_ALERTA: Record<TipAlerta, string> = {
  STOC_SUB_PRAG: 'Stoc sub prag',
  PROGNOZA_EPUIZARE: 'Prognoză epuizare',
  MISIUNE_BLOCATA: 'Misiune blocată',
  LOT_EXPIRA_CURAND: 'Lot expiră curând (FEFO)',
  VOLUNTAR_FARA_CONFIRMARE: 'Voluntar fără confirmare',
};

export const ETICHETE_PLAN_B: Record<string, string> = {
  NICIUNUL: 'Standard (județ propriu)',
  JUDET_VECIN: 'Plan B — Județ vecin',
  IMPARTIT_DOUA_ADAPOSTURI: 'Plan B — Împărțit pe 2 adăposturi',
};

export function formateazaOreEpuizare(ore: number | null | undefined): string {
  if (ore === null || ore === undefined) return '—';
  if (ore < 1) return '< 1 oră';
  if (ore < 48) return `~${ore.toFixed(1)} ore`;
  return `~${(ore / 24).toFixed(1)} zile`;
}

export const ETICHETE_VERIFICARE: Record<StareVerificare, string> = {
  NEVERIFICATA: 'Neverificată',
  CONFIRMATA_TEREN: 'Confirmată din teren',
  CONFIRMATA_OFICIAL: 'Confirmată oficial',
};

export const CLASE_VERIFICARE: Record<StareVerificare, string> = {
  NEVERIFICATA: 'bg-slate-100 text-slate-700 border-slate-300',
  CONFIRMATA_TEREN: 'bg-sky-100 text-sky-900 border-sky-300',
  CONFIRMATA_OFICIAL: 'bg-emerald-100 text-emerald-900 border-emerald-300',
};

export const ETICHETE_TIP_INCIDENT: Record<TipIncident, string> = {
  INUNDATIE: 'Inundație',
  CUTREMUR: 'Cutremur',
  INCENDIU: 'Incendiu',
  EPIDEMIE: 'Epidemie',
  ACCIDENT_CHIMIC: 'Accident chimic',
  REFUGIATI: 'Flux umanitar / refugiați',
};

export const ETICHETE_ZONA_HARTA: Record<TipZonaHarta, string> = {
  INUNDATA: 'Zonă inundată',
  EVACUARE: 'Zonă evacuare',
  EXCLUDERE: 'Perimetru excludere',
  DRUM_BLOCAT: 'Drum blocat',
};

export const STIL_ZONA_HARTA: Record<TipZonaHarta, { color: string; fillColor: string; dashArray?: string }> = {
  INUNDATA: { color: '#0284c7', fillColor: '#38bdf8' },
  EVACUARE: { color: '#d97706', fillColor: '#fbbf24' },
  EXCLUDERE: { color: '#7c3aed', fillColor: '#a78bfa' },
  DRUM_BLOCAT: { color: '#dc2626', fillColor: '#ef4444', dashArray: '8 6' },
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

/** Link universal de navigare către aplicația de hărți a telefonului (Etapa 5). */
export function urlNavigareHarti(lat: number, lon: number): string {
  return `https://www.google.com/maps/dir/?api=1&destination=${encodeURIComponent(`${lat},${lon}`)}`;
}

/**
 * Compune local (funcționează și offline) mesajul scurt și uman al lui Grivei
 * la finalizarea unei misiuni (IMPLEMENTARE.md — Etapa 5).
 */
export function compuneMesajFinalizareGrivei(
  nrPersoane: number,
  resurseNume: string[],
  offline: boolean,
): string {
  if (offline) {
    return 'Misiune încheiată — se confirmă când revine semnalul.';
  }
  const persText = nrPersoane === 1 ? '1 persoană a primit' : `${nrPersoane} persoane au primit`;
  const resText = resurseNume.length > 0 ? resurseNume.slice(0, 2).join(' și ') : 'ajutorul necesar';
  return `Misiune încheiată — ${persText} ${resText}.`;
}

export const ETICHETE_TIP_CERERE: Record<string, string> = {
  PROVIZII: 'Provizii / resurse',
  EVACUARE: 'Evacuare / transport',
  SPRIJIN_PSIHOLOGIC: 'Sprijin psihologic',
  ANIMALE: 'Animale de companie / gospodărie',
  INSTITUTIONALA: 'Instituțională (Spital)',
};

export const ETICHETE_TIP_FACILITATE: Record<string, string> = {
  SPITAL: 'Spital',
  PUNCT_DISTRIBUTIE: 'Punct distribuție',
  CENTRU_TERMIC: 'Centru termic',
  PUNCT_INCARCARE: 'Punct încărcare',
};

export const ETICHETE_STARE_FACILITATE: Record<string, string> = {
  NORMAL: 'Normal',
  AGLOMERAT: 'Aglomerat',
  PLIN: 'Plin',
  INCHIS: 'Închis',
};

export const ETICHETE_STARE_CLADIRE: Record<string, string> = {
  SIGURA: 'Sigură (verde)',
  VERIFICARE: 'Necesită verificare (galben)',
  PERICULOASA: 'Periculoasă (roșu)',
};

export const ETICHETE_CATEGORIE_ANUNT: Record<string, string> = {
  GENERAL: 'Anunț general',
  ADAPOSTIRE_PE_LOC: 'Adăpostire pe loc (chimic)',
  REFUGIATI: 'Refugiați / sprijin umanitar',
  METEO: 'Avertizare meteo',
  EVACUARE: 'Evacuare',
};
