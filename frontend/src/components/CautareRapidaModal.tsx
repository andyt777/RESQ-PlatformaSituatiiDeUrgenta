import { useEffect, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { cautaRapid } from '../api/endpoints';
import type { CautareRapidaDto } from '../types/api';

const ETICHETA_TIP: Record<string, { label: string; clase: string }> = {
  CERERE: { label: 'Cerere', clase: 'bg-orange-100 text-orange-900' },
  ADAPOST: { label: 'Adăpost', clase: 'bg-emerald-100 text-emerald-900' },
  VOLUNTAR: { label: 'Voluntar', clase: 'bg-sky-100 text-sky-900' },
  INCIDENT: { label: 'Incident', clase: 'bg-purple-100 text-purple-900' },
};

interface CautareRapidaModalProps {
  deschis: boolean;
  onInchide: () => void;
}

/** Căutare rapidă globală (Ctrl+K) după cod, localitate, adăpost, voluntar sau incident (Etapa 3). */
export function CautareRapidaModal({ deschis, onInchide }: CautareRapidaModalProps) {
  const navigate = useNavigate();
  const [interogare, setInterogare] = useState('');
  const [rezultate, setRezultate] = useState<CautareRapidaDto['rezultate']>([]);
  const [incarca, setIncarca] = useState(false);
  const [indexActiv, setIndexActiv] = useState(0);
  const inputRef = useRef<HTMLInputElement | null>(null);

  useEffect(() => {
    if (!deschis) return;
    setInterogare('');
    setRezultate([]);
    setIndexActiv(0);
    const id = window.setTimeout(() => inputRef.current?.focus(), 20);
    return () => window.clearTimeout(id);
  }, [deschis]);

  useEffect(() => {
    if (!deschis) return;
    const text = interogare.trim();
    if (text.length < 2) {
      setRezultate([]);
      setIncarca(false);
      return;
    }
    let anulat = false;
    setIncarca(true);
    const timer = window.setTimeout(() => {
      cautaRapid(text)
        .then((r) => {
          if (anulat) return;
          setRezultate(r.rezultate);
          setIndexActiv(0);
        })
        .catch(() => {
          if (!anulat) setRezultate([]);
        })
        .finally(() => {
          if (!anulat) setIncarca(false);
        });
    }, 200);

    return () => {
      anulat = true;
      window.clearTimeout(timer);
    };
  }, [deschis, interogare]);

  if (!deschis) return null;

  const deschideRezultat = (ruta: string) => {
    onInchide();
    navigate(ruta);
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-start justify-center bg-slate-950/60 px-4 pt-20 backdrop-blur-xs"
      role="dialog"
      aria-modal="true"
      aria-label="Căutare rapidă ResQ"
      onClick={onInchide}
    >
      <div
        className="w-full max-w-xl overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-2xl"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center gap-2 border-b border-slate-200 px-4 py-3">
          <span className="text-sm text-slate-400" aria-hidden="true">
            🔎
          </span>
          <input
            ref={inputRef}
            type="search"
            value={interogare}
            onChange={(e) => setInterogare(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === 'Escape') {
                e.preventDefault();
                onInchide();
              } else if (e.key === 'ArrowDown' && rezultate.length > 0) {
                e.preventDefault();
                setIndexActiv((i) => (i + 1) % rezultate.length);
              } else if (e.key === 'ArrowUp' && rezultate.length > 0) {
                e.preventDefault();
                setIndexActiv((i) => (i - 1 + rezultate.length) % rezultate.length);
              } else if (e.key === 'Enter' && rezultate[indexActiv]) {
                e.preventDefault();
                deschideRezultat(rezultate[indexActiv].ruta);
              }
            }}
            placeholder="Caută cod RQ-..., localitate, adăpost, voluntar sau incident..."
            className="w-full bg-transparent text-sm text-slate-900 outline-none placeholder:text-slate-400"
          />
          <kbd className="rounded border border-slate-200 bg-slate-100 px-1.5 py-0.5 font-mono text-[10px] text-slate-600">
            ESC
          </kbd>
        </div>

        <div className="max-h-80 overflow-y-auto p-2">
          {interogare.trim().length < 2 ? (
            <p className="px-3 py-6 text-center text-xs text-slate-500">
              Introdu cel puțin 2 caractere (ex. <span className="font-mono font-semibold">RQ-</span>,{' '}
              <span className="font-semibold">Galați</span>, <span className="font-semibold">Tecuci</span>,{' '}
              <span className="font-semibold">Dunărea</span>).
            </p>
          ) : incarca ? (
            <p className="px-3 py-6 text-center text-xs text-slate-500">Se caută în județele tale...</p>
          ) : rezultate.length === 0 ? (
            <p className="px-3 py-6 text-center text-xs text-slate-500">
              Niciun rezultat pentru „{interogare.trim()}”.
            </p>
          ) : (
            <ul className="space-y-1">
              {rezultate.map((r, idx) => {
                const badge = ETICHETA_TIP[r.tip] ?? { label: r.tip, clase: 'bg-slate-100 text-slate-700' };
                const activ = idx === indexActiv;
                return (
                  <li key={`${r.tip}-${r.id}`}>
                    <button
                      type="button"
                      onMouseEnter={() => setIndexActiv(idx)}
                      onClick={() => deschideRezultat(r.ruta)}
                      className={`flex w-full items-start justify-between gap-3 rounded-xl px-3 py-2.5 text-left transition ${
                        activ ? 'bg-orange-50 ring-1 ring-orange-200' : 'hover:bg-slate-50'
                      }`}
                    >
                      <div className="min-w-0">
                        <div className="truncate text-xs font-bold text-slate-900">{r.titlu}</div>
                        <div className="truncate text-[11px] text-slate-600">{r.subtitlu}</div>
                      </div>
                      <span className={`shrink-0 rounded-full px-2 py-0.5 text-[10px] font-bold ${badge.clase}`}>
                        {badge.label}
                      </span>
                    </button>
                  </li>
                );
              })}
            </ul>
          )}
        </div>

        <div className="flex items-center justify-between border-t border-slate-100 bg-slate-50 px-4 py-2 text-[11px] text-slate-500">
          <span>↑↓ navigare · Enter deschide · Esc închide</span>
          <span>Ctrl+K</span>
        </div>
      </div>
    </div>
  );
}
