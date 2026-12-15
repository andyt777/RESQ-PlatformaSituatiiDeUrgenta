import { useTranslation } from 'react-i18next';
import { GriveiIlustratie } from './Grivei';

function UrmaLabuta({ activa }: { activa: boolean }) {
  return (
    <svg
      xmlns="http://www.w3.org/2000/svg"
      viewBox="0 0 24 24"
      className={`h-4 w-4 transition-colors ${activa ? 'text-orange-600' : 'text-slate-300'}`}
      fill="currentColor"
      aria-hidden="true"
    >
      <circle cx="7.5" cy="8.5" r="2.1" />
      <circle cx="12" cy="6.5" r="2.2" />
      <circle cx="16.5" cy="8.5" r="2.1" />
      <path d="M12 11.2c-3.1 0-5.4 2.2-5.4 4.6 0 1.6 1.2 2.7 2.8 2.7 1 0 1.8-.4 2.6-.4s1.6.4 2.6.4c1.6 0 2.8-1.1 2.8-2.7 0-2.4-2.3-4.6-5.4-4.6Z" />
    </svg>
  );
}

/**
 * Bara de progres a formularului cetățeanului cu Grivei și urme de lăbuțe (IMPLEMENTARE.md — Etapa 1).
 * Când formularul se trimite, Grivei trece în ipostaza „alearga” (~1,5s non-blocant față de coduri).
 */
export function ProgresGrivei({
  pasCurent,
  totalPasi,
  inTrimitere,
  etichetePasi,
}: {
  pasCurent: number;
  totalPasi: number;
  inTrimitere: boolean;
  etichetePasi: string[];
}) {
  const { t } = useTranslation();
  const procent = inTrimitere
    ? 100
    : Math.max(0, Math.min(100, ((pasCurent - 1) / Math.max(1, totalPasi - 1)) * 100));

  const cheieMesaj = inTrimitere
    ? 'cerere.progresGrivei.trimite'
    : pasCurent <= 1
      ? 'cerere.progresGrivei.pas1'
      : pasCurent === 2
        ? 'cerere.progresGrivei.pas2'
        : pasCurent === 3
          ? 'cerere.progresGrivei.pas3'
          : 'cerere.progresGrivei.pas4';

  return (
    <div className="mb-6 rounded-2xl border border-slate-200 bg-white p-4 shadow-xs">
      <div className="flex items-center gap-3">
        <div className={inTrimitere ? 'grivei-animat' : undefined}>
          <GriveiIlustratie
            ipostaza={inTrimitere ? 'alearga' : 'calm'}
            className="h-12 w-12 shrink-0"
          />
        </div>
        <div className="min-w-0 flex-1">
          <div className="flex items-center justify-between gap-2 text-xs font-semibold text-slate-600">
            <span>{t(cheieMesaj)}</span>
            <span className="shrink-0 font-mono text-orange-800">
              {pasCurent}/{totalPasi}
            </span>
          </div>
          {/* Pistă cu urme de lăbuțe */}
          <div className="relative mt-2.5 flex items-center justify-between" aria-hidden="true">
            <div className="absolute inset-x-0 top-1/2 h-1 -translate-y-1/2 rounded-full bg-slate-200" />
            <div
              className="absolute left-0 top-1/2 h-1 -translate-y-1/2 rounded-full bg-orange-600 transition-all duration-300"
              style={{ width: `${procent}%` }}
            />
            {Array.from({ length: totalPasi }, (_, idx) => {
              const numar = idx + 1;
              const atins = inTrimitere || numar <= pasCurent;
              return (
                <span
                  key={numar}
                  className={`relative z-10 flex h-7 w-7 items-center justify-center rounded-full border-2 bg-white transition ${
                    atins ? 'border-orange-600' : 'border-slate-300'
                  }`}
                >
                  <UrmaLabuta activa={atins} />
                </span>
              );
            })}
          </div>
        </div>
      </div>

      {/* Etichete accesibile pentru pași */}
      <ol
        className={`mt-3 grid gap-1.5 ${totalPasi === 4 ? 'grid-cols-2 sm:grid-cols-4' : 'grid-cols-3 sm:grid-cols-6'}`}
        aria-label="Pașii formularului"
      >
        {etichetePasi.map((eticheta, idx) => {
          const numar = idx + 1;
          const activ = !inTrimitere && pasCurent === numar;
          const gata = inTrimitere || pasCurent > numar;
          return (
            <li
              key={eticheta}
              aria-current={activ ? 'step' : undefined}
              className={`rounded-xl border px-2.5 py-1.5 text-center text-xs font-semibold ${
                activ
                  ? 'border-orange-600 bg-orange-50 text-orange-900'
                  : gata
                    ? 'border-emerald-300 bg-emerald-50 text-emerald-800'
                    : 'border-slate-200 bg-slate-50 text-slate-500'
              }`}
            >
              {eticheta}
            </li>
          );
        })}
      </ol>
    </div>
  );
}
