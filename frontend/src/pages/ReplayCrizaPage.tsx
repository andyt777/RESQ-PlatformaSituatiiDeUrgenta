import { useEffect, useMemo, useRef, useState } from 'react';
import L from 'leaflet';
import { getIncidente, getJudete, getReplayCriza, type ReplayRezultatDto } from '../api/endpoints';
import { extrageMesajEroare } from '../api/client';
import { Grivei } from '../components/Grivei';
import { OPTIUNI_TILE_OSM, URL_TILE_OSM } from '../components/tileOsm';
import type { IncidentDto, JudetDto } from '../types/api';
import { CENTRU_ROMANIA, CULORI_NIVEL_HEX, formateazaData } from '../utils/format';

const VITEZE = [1, 2, 5, 10] as const;

export function ReplayCrizaPage() {
  const [judete, setJudete] = useState<JudetDto[]>([]);
  const [incidente, setIncidente] = useState<IncidentDto[]>([]);
  const [judet, setJudet] = useState('');
  const [incidentId, setIncidentId] = useState<number | ''>('');

  const [replay, setReplay] = useState<ReplayRezultatDto | null>(null);
  const [cursor, setCursor] = useState(0);
  const [ruleaza, setRuleaza] = useState(false);
  const [viteza, setViteza] = useState<number>(2);
  const [eroare, setEroare] = useState<string | null>(null);

  const containerRef = useRef<HTMLDivElement | null>(null);
  const hartaRef = useRef<L.Map | null>(null);
  const stratRef = useRef<L.LayerGroup | null>(null);

  useEffect(() => {
    void Promise.all([getJudete(), getIncidente().catch(() => [] as IncidentDto[])]).then(([j, inc]) => {
      setJudete(j);
      setIncidente(inc);
    });
  }, []);

  useEffect(() => {
    setRuleaza(false);
    setEroare(null);
    void getReplayCriza({
      incidentId: incidentId === '' ? undefined : Number(incidentId),
      judet: judet || undefined,
    })
      .then((date) => {
        setReplay(date);
        setCursor(date.evenimente.length > 0 ? 1 : 0);
      })
      .catch((err) => setEroare(extrageMesajEroare(err)));
  }, [incidentId, judet]);

  // Inițializare hartă Leaflet
  useEffect(() => {
    if (!containerRef.current || hartaRef.current) return;
    const map = L.map(containerRef.current, { center: CENTRU_ROMANIA, zoom: 7 });
    L.tileLayer(URL_TILE_OSM, OPTIUNI_TILE_OSM).addTo(map);
    stratRef.current = L.layerGroup().addTo(map);
    hartaRef.current = map;
    return () => {
      map.remove();
      hartaRef.current = null;
      stratRef.current = null;
    };
  }, []);

  // Timer time-lapse cu viteză reglabilă (1x = 1200ms / pas)
  useEffect(() => {
    if (!ruleaza || !replay || replay.evenimente.length === 0) return;
    const intervalMs = Math.max(120, Math.round(1200 / viteza));
    const timer = window.setInterval(() => {
      setCursor((c) => {
        if (c >= replay.evenimente.length) {
          setRuleaza(false);
          return c;
        }
        return c + 1;
      });
    }, intervalMs);
    return () => window.clearInterval(timer);
  }, [ruleaza, viteza, replay]);

  const evenimenteVizibile = useMemo(
    () => (replay ? replay.evenimente.slice(0, cursor) : []),
    [replay, cursor],
  );

  // Calcul stare curentă per cerere pe hartă + contoare live
  const stareHarta = useMemo(() => {
    const peCerere = new Map<
      number,
      {
        cod: string;
        lat: number;
        lon: number;
        stare: 'APARUTA' | 'ALOCATA' | 'IN_LIVRARE' | 'REZOLVATA';
        nivel: string;
        culoare: string;
      }
    >();
    for (const ev of evenimenteVizibile) {
      let stare: 'APARUTA' | 'ALOCATA' | 'IN_LIVRARE' | 'REZOLVATA' = 'APARUTA';
      let culoare = CULORI_NIVEL_HEX[ev.nivelUrgenta] ?? '#ea580c';
      if (ev.tipEveniment === 'MISIUNE_ALOCATA') {
        stare = 'ALOCATA';
        culoare = '#4f46e5';
      } else if (ev.tipEveniment === 'VOLUNTAR_PORNIT') {
        stare = 'IN_LIVRARE';
        culoare = '#d97706';
      } else if (ev.tipEveniment === 'CERERE_REZOLVATA') {
        stare = 'REZOLVATA';
        culoare = '#10b981';
      }
      peCerere.set(ev.cerereId, {
        cod: ev.codUrmarire,
        lat: ev.latitudine,
        lon: ev.longitudine,
        stare,
        nivel: ev.nivelUrgenta,
        culoare,
      });
    }
    let noi = 0;
    let alocate = 0;
    let livrare = 0;
    let rezolvate = 0;
    for (const item of peCerere.values()) {
      if (item.stare === 'APARUTA') noi++;
      else if (item.stare === 'ALOCATA') alocate++;
      else if (item.stare === 'IN_LIVRARE') livrare++;
      else rezolvate++;
    }
    return { lista: Array.from(peCerere.values()), noi, alocate, livrare, rezolvate };
  }, [evenimenteVizibile]);

  // Redesenare markere pe hartă la fiecare pas al replay-ului
  useEffect(() => {
    const strat = stratRef.current;
    const map = hartaRef.current;
    if (!strat || !map) return;
    strat.clearLayers();
    const puncte: [number, number][] = [];
    for (const p of stareHarta.lista) {
      puncte.push([p.lat, p.lon]);
      const icon = L.divIcon({
        className: 'resq-replay-pin',
        html: `<div style="width:20px;height:20px;border-radius:9999px;background:${p.culoare};border:3px solid #fff;box-shadow:0 2px 6px rgba(15,23,42,.45);"></div>`,
        iconSize: [20, 20],
        iconAnchor: [10, 10],
      });
      L.marker([p.lat, p.lon], { icon })
        .bindTooltip(`<strong>${p.cod}</strong> · ${p.stare} (${p.nivel})`, { direction: 'top' })
        .addTo(strat);
    }
    if (cursor === 1 && puncte.length > 0) {
      map.setView(puncte[0], 11);
    }
  }, [stareHarta, cursor]);

  const total = replay?.evenimente.length ?? 0;
  const ultimulEv = evenimenteVizibile.length > 0 ? evenimenteVizibile[evenimenteVizibile.length - 1] : null;

  return (
    <div className="mx-auto max-w-6xl space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Replay al crizei (Time-Lapse)</h1>
          <p className="text-sm text-slate-600">
            Redă cronologic pe hartă evoluția intervenției: apariția cererilor, alocările, pornirea voluntarilor și
            rezolvarea.
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <select
            aria-label="Filtrează incident"
            value={incidentId}
            onChange={(e) => setIncidentId(e.target.value ? Number(e.target.value) : '')}
            className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs font-semibold"
          >
            <option value="">Toate incidentele</option>
            {incidente.map((i) => (
              <option key={i.id} value={i.id}>
                #{i.id} {i.nume} ({i.judetCod})
              </option>
            ))}
          </select>
          <select
            aria-label="Filtrează județ"
            value={judet}
            onChange={(e) => setJudet(e.target.value)}
            className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs font-semibold"
          >
            <option value="">Toate județele</option>
            {judete.map((j) => (
              <option key={j.cod} value={j.cod}>
                {j.cod} — {j.nume}
              </option>
            ))}
          </select>
        </div>
      </div>

      {eroare && <div className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">{eroare}</div>}

      {/* Controale player & contoare live */}
      <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              disabled={total === 0}
              onClick={() => {
                if (cursor >= total) setCursor(1);
                setRuleaza((v) => !v);
              }}
              className="rounded-xl bg-orange-700 px-4 py-2 text-xs font-bold text-white hover:bg-orange-800 disabled:opacity-50"
            >
              {ruleaza ? 'Pauză ❚❚' : cursor >= total && total > 0 ? 'Redă din nou ↻' : 'Pornește Replay ▶'}
            </button>
            <button
              type="button"
              disabled={total === 0}
              onClick={() => {
                setRuleaza(false);
                setCursor(total > 0 ? 1 : 0);
              }}
              className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
            >
              Reset
            </button>
            <div className="flex items-center gap-1 rounded-xl border border-slate-200 bg-slate-50 p-1 text-xs">
              <span className="px-1.5 text-slate-500">Viteză:</span>
              {VITEZE.map((v) => (
                <button
                  key={v}
                  type="button"
                  onClick={() => setViteza(v)}
                  className={`rounded-lg px-2 py-0.5 font-bold ${
                    viteza === v ? 'bg-slate-900 text-white' : 'text-slate-700 hover:bg-slate-200'
                  }`}
                >
                  {v}x
                </button>
              ))}
            </div>
          </div>

          <div className="flex flex-wrap gap-2 text-xs font-semibold">
            <span className="rounded-full bg-orange-100 px-2.5 py-1 text-orange-900">Noi: {stareHarta.noi}</span>
            <span className="rounded-full bg-indigo-100 px-2.5 py-1 text-indigo-900">Alocate: {stareHarta.alocate}</span>
            <span className="rounded-full bg-amber-100 px-2.5 py-1 text-amber-900">În livrare: {stareHarta.livrare}</span>
            <span className="rounded-full bg-emerald-100 px-2.5 py-1 text-emerald-900">Rezolvate: {stareHarta.rezolvate}</span>
          </div>
        </div>

        <div className="flex items-center gap-3 text-xs">
          <span className="font-mono font-semibold text-slate-700">
            {cursor} / {total}
          </span>
          <input
            type="range"
            aria-label="Cronologie replay"
            min={0}
            max={total}
            value={cursor}
            onChange={(e) => {
              setRuleaza(false);
              setCursor(Number(e.target.value));
            }}
            className="flex-1 accent-orange-700"
          />
          <span className="text-slate-500">{ultimulEv ? formateazaData(ultimulEv.moment) : '—'}</span>
        </div>
      </div>

      <div className="grid gap-5 lg:grid-cols-3">
        <div className="lg:col-span-2 overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm">
          <div ref={containerRef} className="h-[460px] w-full" />
        </div>

        <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm flex flex-col">
          <h2 className="text-sm font-bold text-slate-900">Cronologie evenimente ({evenimenteVizibile.length})</h2>
          {total === 0 ? (
            <div className="mt-3">
              <Grivei
                ipostaza="adulmeca"
                ton="calm"
                compact
                dimensiune="mic"
                mesaj="Nu există evenimente pentru filtrul selectat. Alege alt județ sau pornește simulatorul!"
              />
            </div>
          ) : (
            <ul className="mt-3 max-h-[410px] space-y-2 overflow-y-auto text-xs">
              {[...evenimenteVizibile].reverse().map((ev) => (
                <li
                  key={`${ev.ordine}-${ev.tipEveniment}`}
                  className="rounded-xl border border-slate-200 bg-slate-50 p-2.5"
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-bold text-slate-900">{ev.titlu}</span>
                    <span className="text-[10px] text-slate-400">#{ev.ordine}</span>
                  </div>
                  <div className="text-slate-600">{ev.detalii}</div>
                  <div className="mt-0.5 text-[10px] text-slate-400">{formateazaData(ev.moment)}</div>
                </li>
              ))}
            </ul>
          )}
        </div>
      </div>
    </div>
  );
}
