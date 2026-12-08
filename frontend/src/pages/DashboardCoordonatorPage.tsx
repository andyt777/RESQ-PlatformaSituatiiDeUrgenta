import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  getAdaposturi,
  getAlerte,
  getCoadaCereri,
  getJudete,
  getMlHealth,
  getStocuriAdapost,
} from '../api/endpoints';
import { extrageMesajEroare } from '../api/client';
import { HartaLeaflet, type StareStocAdapost } from '../components/HartaLeaflet';
import { BadgeUrgenta } from '../components/Badge';
import type { AdapostDto, AlertaDto, CerereCoadaDto, JudetDto, MlHealthDto, StocDto } from '../types/api';
import { CENTRU_ROMANIA, COORDONATE_JUDETE, ETICHETE_ALERTA, formateazaData } from '../utils/format';

function evalueazaStareStoc(stocuri: StocDto[]): StareStocAdapost {
  if (stocuri.some((s) => s.cantitate === 0 || (s.zileRamase !== null && s.zileRamase < 1))) {
    return 'rosu';
  }
  if (stocuri.some((s) => s.subPrag || (s.zileRamase !== null && s.zileRamase < 2))) {
    return 'galben';
  }
  return 'verde';
}

export function DashboardCoordonatorPage() {
  const navigate = useNavigate();
  const [judete, setJudete] = useState<JudetDto[]>([]);
  const [judetCod, setJudetCod] = useState<string>('GL');
  const [cereriNoi, setCereriNoi] = useState<CerereCoadaDto[]>([]);
  const [cereriAlocate, setCereriAlocate] = useState<CerereCoadaDto[]>([]);
  const [cereriInLivrare, setCereriInLivrare] = useState<CerereCoadaDto[]>([]);
  const [adaposturi, setAdaposturi] = useState<AdapostDto[]>([]);
  const [stareStocuri, setStareStocuri] = useState<Record<number, StareStocAdapost>>({});
  const [alerte, setAlerte] = useState<AlertaDto[]>([]);
  const [mlHealth, setMlHealth] = useState<MlHealthDto | null>(null);
  const [incarca, setIncarca] = useState(true);
  const [eroare, setEroare] = useState<string | null>(null);
  const [ultimaActualizare, setUltimaActualizare] = useState<Date | null>(null);

  const incarcaDate = useCallback(async () => {
    try {
      const filtruJudet = judetCod || undefined;
      const [noi, alocate, inLivrare, listaAdaposturi, listaAlerte] = await Promise.all([
        getCoadaCereri({ judet: filtruJudet, status: 'NOUA' }),
        getCoadaCereri({ judet: filtruJudet, status: 'ALOCATA' }),
        getCoadaCereri({ judet: filtruJudet, status: 'IN_LIVRARE' }),
        getAdaposturi(filtruJudet),
        getAlerte(),
      ]);
      setCereriNoi(noi);
      setCereriAlocate(alocate);
      setCereriInLivrare(inLivrare);
      setAdaposturi(listaAdaposturi);
      setAlerte(listaAlerte);

      // Evaluăm starea stocurilor fiecărui adăpost (verde/galben/roșu pe hartă)
      const perechi = await Promise.all(
        listaAdaposturi.map(async (a) => {
          try {
            const stocuri = await getStocuriAdapost(a.id);
            return [a.id, evalueazaStareStoc(stocuri)] as const;
          } catch {
            return [a.id, 'verde'] as const;
          }
        }),
      );
      setStareStocuri(Object.fromEntries(perechi));
      setUltimaActualizare(new Date());
      setEroare(null);
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    } finally {
      setIncarca(false);
    }
  }, [judetCod]);

  useEffect(() => {
    void getJudete().then(setJudete).catch(() => {});
    void getMlHealth().then(setMlHealth).catch(() => setMlHealth(null));
  }, []);

  useEffect(() => {
    setIncarca(true);
    void incarcaDate();
    const timer = window.setInterval(() => void incarcaDate(), 10000);
    return () => window.clearInterval(timer);
  }, [incarcaDate]);

  const toateCererileActive = useMemo(
    () => [...cereriNoi, ...cereriAlocate, ...cereriInLivrare],
    [cereriNoi, cereriAlocate, cereriInLivrare],
  );

  const critice = useMemo(
    () => toateCererileActive.filter((c) => c.nivelUrgenta === 'CRITIC').length,
    [toateCererileActive],
  );

  const adaposturiPline = useMemo(
    () => adaposturi.filter((a) => a.gradOcupare >= 0.9).length,
    [adaposturi],
  );

  const centruHarta = useMemo<[number, number]>(() => {
    if (judetCod && COORDONATE_JUDETE[judetCod]) {
      return COORDONATE_JUDETE[judetCod];
    }
    if (adaposturi.length > 0) {
      return [adaposturi[0].latitudine, adaposturi[0].longitudine];
    }
    if (toateCererileActive.length > 0) {
      return [toateCererileActive[0].latitudine, toateCererileActive[0].longitudine];
    }
    return CENTRU_ROMANIA;
  }, [judetCod, adaposturi, toateCererileActive]);

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <div className="flex flex-wrap items-center gap-2.5">
            <h1 className="text-2xl font-bold text-slate-900">Dashboard operațional</h1>
            {mlHealth && (
              <Link
                to="/ml"
                className={`inline-flex items-center gap-1.5 rounded-full px-2.5 py-0.5 text-xs font-semibold ${
                  mlHealth.disponibil
                    ? 'bg-purple-100 text-purple-800 hover:bg-purple-200'
                    : 'bg-slate-200 text-slate-700 hover:bg-slate-300'
                }`}
              >
                <span
                  className={`h-2 w-2 rounded-full ${mlHealth.disponibil ? 'bg-purple-600' : 'bg-slate-500'}`}
                />
                {mlHealth.disponibil ? `ML activ (v${mlHealth.versiuneUrgenta})` : 'ML indisponibil (mod de bază)'}
              </Link>
            )}
          </div>
          <p className="mt-0.5 text-xs text-slate-500">
            Actualizare automată la 10 secunde
            {ultimaActualizare ? ` • Ultima actualizare: ${ultimaActualizare.toLocaleTimeString('ro-RO')}` : ''}
          </p>
        </div>

        <div className="flex items-center gap-3">
          <label className="text-xs font-semibold text-slate-600" htmlFor="filtru-judet-dash">
            Județ:
          </label>
          <select
            id="filtru-judet-dash"
            value={judetCod}
            onChange={(e) => setJudetCod(e.target.value)}
            className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
          >
            <option value="">Toate județele</option>
            {judete.map((j) => (
              <option key={j.id} value={j.cod}>
                {j.nume} ({j.cod})
              </option>
            ))}
          </select>
        </div>
      </div>

      {eroare && (
        <div className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">{eroare}</div>
      )}

      {/* Indicatori KPI */}
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
          <div className="text-xs font-semibold uppercase tracking-wide text-slate-500">Cereri active</div>
          <div className="mt-2 text-3xl font-extrabold text-slate-900">{toateCererileActive.length}</div>
          <div className="mt-1 text-xs text-slate-500">
            {cereriNoi.length} noi • {cereriAlocate.length} alocate • {cereriInLivrare.length} în livrare
          </div>
        </div>

        <div className="rounded-2xl border border-red-200 bg-red-50/70 p-5 shadow-sm">
          <div className="text-xs font-semibold uppercase tracking-wide text-red-700">Cereri critice</div>
          <div className="mt-2 text-3xl font-extrabold text-red-800">{critice}</div>
          <Link to="/coordonator/coada" className="mt-1 inline-block text-xs font-semibold text-red-700 underline">
            Deschide coada de prioritate →
          </Link>
        </div>

        <div className="rounded-2xl border border-amber-200 bg-amber-50/60 p-5 shadow-sm">
          <div className="text-xs font-semibold uppercase tracking-wide text-amber-800">Adăposturi aproape pline</div>
          <div className="mt-2 text-3xl font-extrabold text-amber-900">
            {adaposturiPline} <span className="text-base font-medium text-amber-700">/ {adaposturi.length}</span>
          </div>
          <div className="mt-1 text-xs text-amber-800">Grad de ocupare ≥ 90%</div>
        </div>

        <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
          <div className="text-xs font-semibold uppercase tracking-wide text-slate-500">Alerte necitite</div>
          <div className="mt-2 text-3xl font-extrabold text-slate-900">{alerte.length}</div>
          <div className="mt-1 text-xs text-slate-500">Stocuri sub prag / misiuni blocate</div>
        </div>
      </div>

      {/* Harta + Top cereri / Alerte */}
      <div className="grid gap-6 lg:grid-cols-3">
        <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm lg:col-span-2">
          <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
            <h2 className="text-base font-bold text-slate-900">Harta operativă</h2>
            <div className="flex flex-wrap items-center gap-3 text-[11px] text-slate-600">
              <span>🏠 Adăpost: 🟢 OK • 🟡 Sub prag • 🔴 Critic</span>
              <span>🚨 Cereri: colorate după urgență</span>
            </div>
          </div>

          {incarca && adaposturi.length === 0 ? (
            <div className="flex h-96 items-center justify-center text-sm text-slate-500">Se încarcă harta...</div>
          ) : (
            <HartaLeaflet
              centru={centruHarta}
              zoom={judetCod ? 11 : 7}
              inaltime="h-[420px]"
              adaposturi={adaposturi}
              stareStocAdaposturi={stareStocuri}
              cereri={toateCererileActive}
              onClickCerere={(id) => navigate(`/coordonator/alocare/${id}`)}
              onClickAdapost={(id) => navigate(`/adaposturi?selectat=${id}`)}
            />
          )}
        </div>

        <div className="space-y-6">
          <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
            <div className="flex items-center justify-between">
              <h2 className="text-base font-bold text-slate-900">Top cereri noi</h2>
              <Link to="/coordonator/coada" className="text-xs font-semibold text-red-700 hover:underline">
                Toată coada
              </Link>
            </div>
            <div className="mt-3 space-y-2.5">
              {cereriNoi.slice(0, 5).map((c) => (
                <div
                  key={c.id}
                  className={`rounded-xl border p-3 ${
                    c.nivelUrgenta === 'CRITIC' ? 'border-red-200 bg-red-50/50' : 'border-slate-200 bg-slate-50/50'
                  }`}
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-mono text-xs font-bold text-slate-900">{c.codUrmarire}</span>
                    <BadgeUrgenta nivel={c.nivelUrgenta} />
                  </div>
                  <p className="mt-1 line-clamp-2 text-xs text-slate-700">{c.descriere}</p>
                  <div className="mt-2 flex items-center justify-between text-[11px] text-slate-500">
                    <span>Scor: {c.scor.toFixed(1)}</span>
                    <Link
                      to={`/coordonator/alocare/${c.id}`}
                      className="font-semibold text-red-700 hover:underline"
                    >
                      Alocă →
                    </Link>
                  </div>
                </div>
              ))}
              {cereriNoi.length === 0 && (
                <p className="py-4 text-center text-xs text-slate-500">Nu există cereri noi în acest județ.</p>
              )}
            </div>
          </div>

          <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
            <h2 className="text-base font-bold text-slate-900">Ultimele alerte</h2>
            <div className="mt-3 space-y-2">
              {alerte.slice(0, 4).map((a) => (
                <div key={a.id} className="rounded-xl border border-slate-200 bg-slate-50 p-2.5 text-xs">
                  <div className="flex items-center justify-between">
                    <span className="font-bold text-amber-800">{ETICHETE_ALERTA[a.tip]}</span>
                    <span className="text-[10px] text-slate-500">{formateazaData(a.data)}</span>
                  </div>
                  <p className="mt-1 text-slate-700">{a.mesaj}</p>
                </div>
              ))}
              {alerte.length === 0 && (
                <p className="py-3 text-center text-xs text-slate-500">Nicio alertă activă.</p>
              )}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
