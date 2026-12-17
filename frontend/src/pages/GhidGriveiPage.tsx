import { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { getRucsacGrivei } from '../api/endpoints';
import { GriveiSfaturiPanel } from '../components/GriveiSfaturiPanel';
import { Grivei } from '../components/Grivei';
import { obtineRucsacOffline } from '../data/instructiuniOficialeOffline';
import type { CartonasSfatDto } from '../types/api';

const CHEIE_RUCSAC = 'resq:rucsac-grivei-bifat';

function incarcaBifate(): Record<string, boolean> {
  try {
    const raw = localStorage.getItem(CHEIE_RUCSAC);
    return raw ? (JSON.parse(raw) as Record<string, boolean>) : {};
  } catch {
    return {};
  }
}

/**
 * Pagina publică offline-first „Ghidul & Rucsacul lui Grivei” (IMPLEMENTARE.md — Etapa 4):
 * - Cartonașe oficiale verificate pe tip de urgență (disponibile și offline, fără AI)
 * - „Întreabă-l pe Grivei” (răspunde cuvânt cu cuvânt din sursa oficială sau trimite la 112)
 * - „Rucsacul lui Grivei” — listă interactivă de pregătire salvată local pe dispozitiv.
 */
export function GhidGriveiPage() {
  const { i18n } = useTranslation();
  const limba = (i18n.language || 'ro').toUpperCase();

  const [elementeRucsac, setElementeRucsac] = useState<CartonasSfatDto[]>(() => obtineRucsacOffline(limba));
  const [bifate, setBifate] = useState<Record<string, boolean>>(() => incarcaBifate());

  useEffect(() => {
    setElementeRucsac(obtineRucsacOffline(limba));
    let activ = true;
    void getRucsacGrivei(limba)
      .then((lista) => {
        if (activ && lista.length > 0) setElementeRucsac(lista);
      })
      .catch(() => {
        // Offline: păstrăm lista oficială precache-uită
      });
    return () => {
      activ = false;
    };
  }, [limba]);

  const toggleItem = (cod: string) => {
    setBifate((prev) => {
      const next = { ...prev, [cod]: !prev[cod] };
      try {
        localStorage.setItem(CHEIE_RUCSAC, JSON.stringify(next));
      } catch {
        // ignore
      }
      return next;
    });
  };

  const numarBifate = elementeRucsac.filter((e) => bifate[e.cod]).length;
  const procent = elementeRucsac.length === 0 ? 0 : Math.round((numarBifate / elementeRucsac.length) * 100);

  return (
    <div className="mx-auto max-w-4xl space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Ghidul și Rucsacul lui Grivei</h1>
        <p className="mt-1 text-sm text-slate-600">
          Instrucțiuni oficiale DSU/IGSU verificate de om, accesibile și fără internet, plus lista interactivă pentru
          trusa de urgență de acasă.
        </p>
      </div>

      <GriveiSfaturiPanel
        tipIncident="CUTREMUR"
        titlu="Sfaturi oficiale și „Întreabă-l pe Grivei”"
        arataIntrebare
        poateAscunde={false}
      />

      {/* Rucsacul lui Grivei */}
      <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
        <div className="flex flex-wrap items-center justify-between gap-3 border-b border-slate-100 pb-3">
          <div>
            <h2 className="text-lg font-bold text-slate-900">Rucsacul lui Grivei — trusa de urgență de acasă</h2>
            <p className="text-xs text-slate-500">
              Bifează elementele pregătite deja acasă; progresul se salvează local în browser, fără cont.
            </p>
          </div>
          <span className="rounded-full bg-emerald-100 px-3 py-1 text-xs font-bold text-emerald-800">
            {numarBifate} / {elementeRucsac.length} pregătite ({procent}%)
          </span>
        </div>

        <div className="mt-3 h-2.5 overflow-hidden rounded-full bg-slate-100">
          <div
            className="h-full bg-emerald-600 transition-all"
            style={{ width: `${procent}%` }}
          />
        </div>

        <ul className="mt-4 space-y-2.5">
          {elementeRucsac.map((item) => {
            const gata = Boolean(bifate[item.cod]);
            return (
              <li
                key={item.cod}
                className={`rounded-xl border p-3.5 transition ${
                  gata ? 'border-emerald-300 bg-emerald-50/50' : 'border-slate-200 bg-white hover:bg-slate-50'
                }`}
              >
                <label className="flex cursor-pointer items-start gap-3">
                  <input
                    type="checkbox"
                    checked={gata}
                    onChange={() => toggleItem(item.cod)}
                    className="mt-1 h-4 w-4 accent-emerald-700"
                  />
                  <div className="flex-1">
                    <div className={`text-sm font-bold ${gata ? 'text-emerald-900 line-through' : 'text-slate-900'}`}>
                      {item.titlu}
                    </div>
                    <p className="mt-0.5 text-xs text-slate-600">{item.continut}</p>
                    <div className="mt-1 text-[10px] text-slate-400">Sursă: {item.sursaOficiala}</div>
                  </div>
                </label>
              </li>
            );
          })}
        </ul>

        {procent === 100 && (
          <div className="mt-4">
            <Grivei
              ipostaza="multumit"
              ton="jucaus"
              compact
              dimensiune="mic"
              titlu="Rucsacul de urgență este pregătit!"
              mesaj="Bravo! Verifică o dată la 6 luni termenul de valabilitate al apei, alimentelor și medicamentelor."
            />
          </div>
        )}
      </section>
    </div>
  );
}
