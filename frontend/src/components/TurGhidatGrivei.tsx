import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Grivei } from './Grivei';
import { CHEIE_TUR_GHIDAT, PASI_TUR_GRIVEI } from './turGhidatDate';

interface TurGhidatProps {
  deschis: boolean;
  onInchide: () => void;
}

export function TurGhidatGrivei({ deschis, onInchide }: TurGhidatProps) {
  const [pasIndex, setPasIndex] = useState(0);
  const navigate = useNavigate();

  useEffect(() => {
    if (deschis) setPasIndex(0);
  }, [deschis]);

  if (!deschis) return null;

  const pas = PASI_TUR_GRIVEI[pasIndex];
  const esteUltimul = pasIndex === PASI_TUR_GRIVEI.length - 1;

  const finalizeaza = () => {
    try {
      localStorage.setItem(CHEIE_TUR_GHIDAT, '1');
    } catch {
      // ignoră
    }
    onInchide();
  };

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-label="Tur ghidat de Grivei"
      className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/60 p-4 backdrop-blur-xs"
    >
      <div className="w-full max-w-lg rounded-2xl border border-slate-200 bg-white p-5 shadow-2xl space-y-4">
        <div className="flex items-center justify-between text-xs text-slate-500">
          <span className="font-bold uppercase tracking-wide text-orange-700">
            Tur ghidat de Grivei · Pasul {pasIndex + 1} / {PASI_TUR_GRIVEI.length}
          </span>
          <button type="button" onClick={finalizeaza} className="font-semibold text-slate-500 hover:text-slate-900">
            Sari peste ✕
          </button>
        </div>

        {/* Indicator progres */}
        <div className="flex gap-1.5">
          {PASI_TUR_GRIVEI.map((_, i) => (
            <div
              key={i}
              className={`h-1.5 flex-1 rounded-full transition ${i <= pasIndex ? 'bg-orange-600' : 'bg-slate-200'}`}
            />
          ))}
        </div>

        <Grivei ipostaza={pas.ipostaza} ton={pas.ton} titlu={pas.titlu} mesaj={pas.mesaj} />

        <div className="flex flex-wrap items-center justify-between gap-2 pt-1">
          <div className="flex gap-2">
            {pasIndex > 0 && (
              <button
                type="button"
                onClick={() => setPasIndex((i) => Math.max(0, i - 1))}
                className="rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
              >
                ← Înapoi
              </button>
            )}
            {pas.ruta && pas.etichetaActiune && (
              <button
                type="button"
                onClick={() => {
                  finalizeaza();
                  navigate(pas.ruta!);
                }}
                className="rounded-xl border border-orange-300 bg-orange-50 px-3.5 py-2 text-xs font-semibold text-orange-900 hover:bg-orange-100"
              >
                {pas.etichetaActiune} →
              </button>
            )}
          </div>

          {esteUltimul ? (
            <button
              type="button"
              onClick={finalizeaza}
              className="rounded-xl bg-emerald-700 px-5 py-2 text-xs font-bold text-white hover:bg-emerald-800"
            >
              Gata, am înțeles ✓
            </button>
          ) : (
            <button
              type="button"
              onClick={() => setPasIndex((i) => Math.min(PASI_TUR_GRIVEI.length - 1, i + 1))}
              className="rounded-xl bg-slate-900 px-5 py-2 text-xs font-bold text-white hover:bg-slate-800"
            >
              Următorul →
            </button>
          )}
        </div>
      </div>
    </div>
  );
}
