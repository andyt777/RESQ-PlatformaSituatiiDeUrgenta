import { useEffect, useState, type FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { getSfaturiGrivei, intreabaPeGrivei } from '../api/endpoints';
import { obtineSfaturiOffline } from '../data/instructiuniOficialeOffline';
import type { CartonasSfatDto, RaspunsIntrebareGriveiDto } from '../types/api';
import { GriveiIlustratie } from './Grivei';

const CHEIE_ASCUNS = 'resq:sfaturi-grivei-ascunse';

interface GriveiSfaturiPanelProps {
  tipIncident?: string;
  titlu?: string;
  arataIntrebare?: boolean;
  poateAscunde?: boolean;
}

/**
 * Cartonașe scurte și calme ale lui Grivei din surse oficiale verificate (IMPLEMENTARE.md — Etapa 4).
 * Afișează textul oficial cuvânt cu cuvânt cu sursa și funcționează 100% offline din bundle-ul PWA.
 */
export function GriveiSfaturiPanel({
  tipIncident = 'CUTREMUR',
  titlu = 'Sfaturile oficiale ale lui Grivei',
  arataIntrebare = false,
  poateAscunde = true,
}: GriveiSfaturiPanelProps) {
  const { i18n } = useTranslation();
  const limba = (i18n.language || 'ro').toUpperCase();

  const [ascuns, setAscuns] = useState<boolean>(() => {
    try {
      return poateAscunde && localStorage.getItem(CHEIE_ASCUNS) === '1';
    } catch {
      return false;
    }
  });
  const [tipCurent, setTipCurent] = useState<string>(tipIncident);
  const [sfaturi, setSfaturi] = useState<CartonasSfatDto[]>(() => obtineSfaturiOffline(tipIncident, limba));
  const [index, setIndex] = useState(0);

  const [intrebare, setIntrebare] = useState('');
  const [raspuns, setRaspuns] = useState<RaspunsIntrebareGriveiDto | null>(null);
  const [cauta, setCauta] = useState(false);

  useEffect(() => {
    setTipCurent(tipIncident);
  }, [tipIncident]);

  useEffect(() => {
    const offline = obtineSfaturiOffline(tipCurent, limba);
    setSfaturi(offline);
    setIndex(0);

    let activ = true;
    void getSfaturiGrivei(tipCurent, limba)
      .then((server) => {
        if (activ && server.length > 0) {
          setSfaturi(server);
        }
      })
      .catch(() => {
        // Offline sau server indisponibil: rămânem pe textul oficial verificat precache-uit
      });
    return () => {
      activ = false;
    };
  }, [tipCurent, limba]);

  const toggleAscunde = (val: boolean) => {
    setAscuns(val);
    try {
      localStorage.setItem(CHEIE_ASCUNS, val ? '1' : '0');
    } catch {
      // ignore
    }
  };

  const handleIntreaba = async (e: FormEvent) => {
    e.preventDefault();
    const q = intrebare.trim();
    if (!q) return;
    setCauta(true);
    try {
      const rez = await intreabaPeGrivei(q, limba);
      setRaspuns(rez);
    } catch {
      // Căutare simplă offline în cartonașele oficiale precache-uite
      const toate = obtineSfaturiOffline(undefined, limba);
      const norm = q
        .normalize('NFD')
        .replace(/\p{M}+/gu, '')
        .toLowerCase();
      const gasit = toate.find((s) => {
        const t = `${s.tipIncident} ${s.titlu} ${s.continut}`
          .normalize('NFD')
          .replace(/\p{M}+/gu, '')
          .toLowerCase();
        return norm.split(/\s+/).some((w) => w.length >= 4 && t.includes(w));
      });
      setRaspuns(
        gasit
          ? { gasit: true, mesaj: gasit.continut, cartonas: gasit }
          : {
              gasit: false,
              mesaj: 'Nu știu sigur — pentru orice pericol imediat sună la 112.',
              cartonas: null,
            },
      );
    } finally {
      setCauta(false);
    }
  };

  if (ascuns) {
    return (
      <div className="rounded-xl border border-slate-200 bg-white px-4 py-2.5 text-xs text-slate-600 flex items-center justify-between">
        <span>Sfaturile oficiale ale lui Grivei sunt ascunse.</span>
        <button
          type="button"
          onClick={() => toggleAscunde(false)}
          className="font-semibold text-orange-700 hover:underline"
        >
          Arată sfaturile
        </button>
      </div>
    );
  }

  const curent = sfaturi[index] ?? sfaturi[0] ?? null;

  return (
    <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
      <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-100 pb-2.5">
        <div className="flex items-center gap-2.5">
          <GriveiIlustratie ipostaza="calm" className="h-10 w-10 shrink-0" />
          <div>
            <h2 className="text-sm font-bold text-slate-900">{titlu}</h2>
            <p className="text-[11px] text-slate-500">
              Text oficial verificat de om (disponibil și offline, fără reformulare AI)
            </p>
          </div>
        </div>
        {poateAscunde && (
          <button
            type="button"
            onClick={() => toggleAscunde(true)}
            className="text-xs font-medium text-slate-500 hover:text-slate-800"
          >
            Ascunde
          </button>
        )}
      </div>

      <div className="mt-3 flex flex-wrap gap-1.5">
        {(['CUTREMUR', 'INUNDATIE', 'INCENDIU', 'ACCIDENT_CHIMIC'] as const).map((t) => (
          <button
            key={t}
            type="button"
            onClick={() => setTipCurent(t)}
            className={`rounded-full px-2.5 py-1 text-[11px] font-semibold transition ${
              tipCurent === t
                ? 'bg-slate-900 text-white'
                : 'border border-slate-200 bg-slate-50 text-slate-700 hover:bg-slate-100'
            }`}
          >
            {t === 'CUTREMUR'
              ? 'Cutremur'
              : t === 'INUNDATIE'
                ? 'Inundație'
                : t === 'INCENDIU'
                  ? 'Incendiu / Fum'
                  : 'Chimic / Excludere'}
          </button>
        ))}
      </div>

      {curent && (
        <div className="mt-3 rounded-xl border border-orange-200 bg-orange-50/50 p-3.5">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <span className="text-xs font-bold text-orange-950">{curent.titlu}</span>
            <span className="rounded bg-white px-2 py-0.5 font-mono text-[10px] font-semibold text-slate-600 ring-1 ring-slate-200">
              {curent.cod} · {curent.limbaAfisata}
            </span>
          </div>
          <p className="mt-2 text-sm leading-relaxed text-slate-800">{curent.continut}</p>
          <div className="mt-2.5 flex flex-wrap items-center justify-between gap-2 text-[11px] text-slate-500">
            <span>Sursă: {curent.sursaOficiala}</span>
            {sfaturi.length > 1 && (
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={() => setIndex((i) => (i - 1 + sfaturi.length) % sfaturi.length)}
                  className="rounded-lg border border-slate-300 bg-white px-2 py-0.5 font-semibold text-slate-700 hover:bg-slate-50"
                >
                  ← Anterior
                </button>
                <span>
                  {index + 1} / {sfaturi.length}
                </span>
                <button
                  type="button"
                  onClick={() => setIndex((i) => (i + 1) % sfaturi.length)}
                  className="rounded-lg border border-slate-300 bg-white px-2 py-0.5 font-semibold text-slate-700 hover:bg-slate-50"
                >
                  Următor →
                </button>
              </div>
            )}
          </div>
        </div>
      )}

      {arataIntrebare && (
        <div className="mt-4 border-t border-slate-100 pt-3">
          <form onSubmit={handleIntreaba} className="flex gap-2">
            <input
              type="text"
              value={intrebare}
              onChange={(e) => setIntrebare(e.target.value)}
              placeholder="Întreabă-l pe Grivei (ex. Ce fac dacă simt fum sau la cutremur?)"
              className="flex-1 rounded-xl border border-slate-300 px-3 py-2 text-xs"
            />
            <button
              type="submit"
              disabled={cauta || !intrebare.trim()}
              className="rounded-xl bg-slate-900 px-4 py-2 text-xs font-semibold text-white hover:bg-slate-800 disabled:opacity-50"
            >
              {cauta ? '...' : 'Întreabă'}
            </button>
          </form>
          {raspuns && (
            <div
              className={`mt-2.5 rounded-xl border p-3 text-xs ${
                raspuns.gasit
                  ? 'border-emerald-200 bg-emerald-50 text-emerald-950'
                  : 'border-red-200 bg-red-50 text-red-900'
              }`}
            >
              {raspuns.cartonas && <div className="font-bold">{raspuns.cartonas.titlu}</div>}
              <p className="mt-1 leading-relaxed">{raspuns.mesaj}</p>
              {raspuns.cartonas && (
                <div className="mt-1.5 text-[11px] opacity-80">
                  Sursă oficială: {raspuns.cartonas.sursaOficiala} ({raspuns.cartonas.cod})
                </div>
              )}
            </div>
          )}
        </div>
      )}
    </div>
  );
}
