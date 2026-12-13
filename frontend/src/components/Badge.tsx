import type { NivelUrgenta, StatusCerere, StatusMisiune } from '../types/api';
import {
  CLASE_NIVEL,
  CLASE_STATUS_CERERE,
  CLASE_STATUS_MISIUNE,
  ETICHETE_NIVEL,
  ETICHETE_STATUS_CERERE,
  ETICHETE_STATUS_MISIUNE,
} from '../utils/format';

export function BadgeUrgenta({ nivel }: { nivel: NivelUrgenta }) {
  return (
    <span className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-semibold ${CLASE_NIVEL[nivel]}`}>
      {ETICHETE_NIVEL[nivel]}
    </span>
  );
}

export function BadgeStatusCerere({ status }: { status: StatusCerere }) {
  return (
    <span className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-medium ${CLASE_STATUS_CERERE[status]}`}>
      {ETICHETE_STATUS_CERERE[status]}
    </span>
  );
}

export function BadgeStatusMisiune({ status, blocata }: { status: StatusMisiune; blocata?: boolean }) {
  if (blocata) {
    return (
      <span className="inline-flex items-center rounded-full border border-red-400 bg-red-600 px-2.5 py-0.5 text-xs font-semibold text-white">
        Blocată
      </span>
    );
  }
  return (
    <span className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-medium ${CLASE_STATUS_MISIUNE[status]}`}>
      {ETICHETE_STATUS_MISIUNE[status]}
    </span>
  );
}

export function BadgeSugestieAi({
  nivel,
  incredere,
}: {
  nivel: NivelUrgenta;
  incredere: number | null;
}) {
  const procent = incredere !== null ? ` (${Math.round(incredere * 100)}%)` : '';
  return (
    <span
      title="Sugestie generată automat de modelul ML — coordonatorul decide nivelul final"
      className="inline-flex items-center gap-1 rounded-full border border-purple-300 bg-purple-50 px-2 py-0.5 text-xs font-medium text-purple-800"
    >
      <span className="font-semibold">Sugestie AI:</span> {ETICHETE_NIVEL[nivel]}
      {procent}
    </span>
  );
}

/** Eticheta standard pentru orice rezultat ML (SPEC 7.2): sugestie, nu dată sigură. */
export function EtichetaSugestieAi({ titlu }: { titlu?: string }) {
  return (
    <span
      title={titlu ?? 'Sugestie generată automat de un model ML; verifică înainte de a decide.'}
      className="inline-flex items-center rounded-full border border-purple-300 bg-purple-50 px-2 py-0.5 text-[11px] font-semibold text-purple-800"
    >
      Sugestie AI
    </span>
  );
}

export function Paginare({
  pagina,
  totalPagini,
  totalElemente,
  onSchimba,
}: {
  pagina: number;
  totalPagini: number;
  totalElemente: number;
  onSchimba: (p: number) => void;
}) {
  if (totalPagini <= 1) {
    return (
      <div className="mt-3 text-xs text-slate-500">
        Total: <span className="font-medium text-slate-700">{totalElemente}</span> înregistrări
      </div>
    );
  }
  return (
    <div className="mt-4 flex flex-wrap items-center justify-between gap-2 text-sm">
      <span className="text-xs text-slate-500">
        Pagina <span className="font-semibold text-slate-700">{pagina + 1}</span> din {totalPagini} ({totalElemente}{' '}
        înregistrări)
      </span>
      <div className="flex gap-1.5">
        <button
          type="button"
          disabled={pagina <= 0}
          onClick={() => onSchimba(pagina - 1)}
          className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50 disabled:cursor-not-allowed disabled:opacity-40"
        >
          Anterior
        </button>
        <button
          type="button"
          disabled={pagina >= totalPagini - 1}
          onClick={() => onSchimba(pagina + 1)}
          className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50 disabled:cursor-not-allowed disabled:opacity-40"
        >
          Următor
        </button>
      </div>
    </div>
  );
}
