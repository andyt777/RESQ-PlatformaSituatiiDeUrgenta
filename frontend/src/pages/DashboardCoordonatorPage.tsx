import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  executaTransferStoc,
  getAdaposturi,
  getCoadaCereri,
  getJudete,
  getMlHealth,
  getPredareTura,
  getPrognozaZone,
  getRezumatTuraAi,
  getStocuriAdapost,
  getSugestiiTransferStoc,
} from '../api/endpoints';
import { extrageMesajEroare } from '../api/client';
import { useAlerte } from '../alerte/AlerteContext';
import { ButonFeedbackAi } from '../components/ButonFeedbackAi';
import { HartaLeaflet, type StareStocAdapost } from '../components/HartaLeaflet';
import { BadgeUrgenta } from '../components/Badge';
import { Grivei } from '../components/Grivei';
import { usePolling } from '../hooks/usePolling';
import { useSseEvenimente } from '../hooks/useSseEvenimente';
import type {
  AdapostDto,
  CerereCoadaDto,
  JudetDto,
  MlHealthDto,
  PredareTuraDto,
  PrognozaZonaDto,
  RezumatNaturalDto,
  StocDto,
  SugestieTransferStocDto,
} from '../types/api';
import {
  CENTRU_ROMANIA,
  COORDONATE_JUDETE,
  ETICHETE_ALERTA,
  formateazaData,
  formateazaOreEpuizare,
} from '../utils/format';

function evalueazaStareStoc(stocuri: StocDto[]): StareStocAdapost {
  if (stocuri.some((s) => s.cantitate === 0 || (s.zileRamase !== null && s.zileRamase < 1))) {
    return 'rosu';
  }
  if (stocuri.some((s) => s.subPrag || (s.zileRamase !== null && s.zileRamase < 2))) {
    return 'galben';
  }
  return 'verde';
}

interface DateDashboard {
  cereriNoi: CerereCoadaDto[];
  cereriAlocate: CerereCoadaDto[];
  cereriInLivrare: CerereCoadaDto[];
  adaposturi: AdapostDto[];
  stareStocuri: Record<number, StareStocAdapost>;
}

const FARA_CERERI: CerereCoadaDto[] = [];
const FARA_ADAPOSTURI: AdapostDto[] = [];
const FARA_STARI: Record<number, StareStocAdapost> = {};

export function DashboardCoordonatorPage() {
  const navigate = useNavigate();
  const [judete, setJudete] = useState<JudetDto[]>([]);
  const [judetCod, setJudetCod] = useState<string>('GL');
  const [mlHealth, setMlHealth] = useState<MlHealthDto | null>(null);
  const [orePredare, setOrePredare] = useState<number>(8);
  const [predare, setPredare] = useState<PredareTuraDto | null>(null);
  const [incarcaPredare, setIncarcaPredare] = useState(false);
  const [rezumatNatural, setRezumatNatural] = useState<RezumatNaturalDto | null>(null);
  const [genereazaRezumat, setGenereazaRezumat] = useState(false);
  const [prognozaZone, setPrognozaZone] = useState<PrognozaZonaDto[]>([]);
  const [sugestiiTransfer, setSugestiiTransfer] = useState<SugestieTransferStocDto[]>([]);
  const [transferMesaj, setTransferMesaj] = useState<string | null>(null);
  const [transferInCurs, setTransferInCurs] = useState<number | null>(null);
  // Alertele vin din AlerteProvider (același polling ca header-ul), nu dintr-o cerere separată.
  const { alerte } = useAlerte();

  const incarcaDate = useCallback(
    async (semnal: AbortSignal): Promise<DateDashboard> => {
      const filtruJudet = judetCod || undefined;
      const [cereriNoi, cereriAlocate, cereriInLivrare, adaposturi] = await Promise.all([
        getCoadaCereri({ judet: filtruJudet, status: 'NOUA' }, semnal),
        getCoadaCereri({ judet: filtruJudet, status: 'ALOCATA' }, semnal),
        getCoadaCereri({ judet: filtruJudet, status: 'IN_LIVRARE' }, semnal),
        getAdaposturi(filtruJudet, semnal),
      ]);

      // Evaluăm starea stocurilor fiecărui adăpost (verde/galben/roșu pe hartă)
      const perechi = await Promise.all(
        adaposturi.map(async (a) => {
          try {
            const stocuri = await getStocuriAdapost(a.id, semnal);
            return [a.id, evalueazaStareStoc(stocuri)] as const;
          } catch {
            return [a.id, 'verde'] as const;
          }
        }),
      );
      return { cereriNoi, cereriAlocate, cereriInLivrare, adaposturi, stareStocuri: Object.fromEntries(perechi) };
    },
    [judetCod],
  );

  const { date, eroare: eroarePolling, incarca, ultimaActualizare, reincarca } = usePolling(incarcaDate, 10_000);
  const eroare = eroarePolling ? extrageMesajEroare(eroarePolling) : null;

  const incarcaPredareTura = useCallback(async (ore: number) => {
    setIncarcaPredare(true);
    try {
      const rez = await getPredareTura(ore);
      setPredare(rez);
    } catch {
      // Nu blocăm dashboard-ul dacă sumarul turei eșuează temporar
    } finally {
      setIncarcaPredare(false);
    }
  }, []);

  useEffect(() => {
    void incarcaPredareTura(orePredare);
  }, [incarcaPredareTura, orePredare]);

  const incarcaMlExtins = useCallback(async () => {
    const filtru = judetCod || undefined;
    try {
      const [zone, transf] = await Promise.all([getPrognozaZone(filtru), getSugestiiTransferStoc(filtru)]);
      setPrognozaZone(zone);
      setSugestiiTransfer(transf);
    } catch {
      // non-critic
    }
  }, [judetCod]);

  useEffect(() => {
    void incarcaMlExtins();
  }, [incarcaMlExtins]);

  const handleGenereazaRezumatAi = async () => {
    setGenereazaRezumat(true);
    try {
      setRezumatNatural(await getRezumatTuraAi(orePredare));
    } finally {
      setGenereazaRezumat(false);
    }
  };

  const handleConfirmaTransfer = async (s: SugestieTransferStocDto) => {
    setTransferInCurs(s.stocDestinatieId);
    setTransferMesaj(null);
    try {
      await executaTransferStoc(s.stocSursaId, s.stocDestinatieId, s.cantitateSugerata);
      setTransferMesaj(
        `Transfer confirmat: ${s.cantitateSugerata} ${s.unitateMasura} ${s.resursaNume} din „${s.adapostSursaNume}” către „${s.adapostDestinatieNume}”.`,
      );
      reincarca();
      await incarcaMlExtins();
    } catch (err) {
      setTransferMesaj(extrageMesajEroare(err));
    } finally {
      setTransferInCurs(null);
    }
  };

  const { conectat: sseConectat } = useSseEvenimente(
    useCallback(() => {
      reincarca();
      void incarcaPredareTura(orePredare);
    }, [reincarca, incarcaPredareTura, orePredare]),
    { tipuri: ['CERERE_NOUA', 'CERERE_ACTUALIZATA', 'ALOCARE_CONFIRMATA', 'MISIUNE_ACTUALIZATA', 'ALERTA_NOUA'] },
  );
  const cereriNoi = date?.cereriNoi ?? FARA_CERERI;
  const cereriAlocate = date?.cereriAlocate ?? FARA_CERERI;
  const cereriInLivrare = date?.cereriInLivrare ?? FARA_CERERI;
  const adaposturi = date?.adaposturi ?? FARA_ADAPOSTURI;
  const stareStocuri = date?.stareStocuri ?? FARA_STARI;

  useEffect(() => {
    void getJudete().then(setJudete).catch(() => {});
    void getMlHealth().then(setMlHealth).catch(() => setMlHealth(null));
  }, []);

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

  // Centrul hărții depinde doar de județ, nu de datele care se reîmprospătează la fiecare polling,
  // ca harta să nu sară înapoi în timp ce coordonatorul o mută. Pentru un județ fără coordonate
  // cunoscute folosim primul adăpost (valoarea se schimbă doar dacă se schimbă acel adăpost).
  const primLat = adaposturi[0]?.latitudine;
  const primLon = adaposturi[0]?.longitudine;
  const centruHarta = useMemo<[number, number]>(() => {
    if (!judetCod) return CENTRU_ROMANIA;
    if (COORDONATE_JUDETE[judetCod]) return COORDONATE_JUDETE[judetCod];
    if (primLat !== undefined && primLon !== undefined) return [primLat, primLon];
    return CENTRU_ROMANIA;
  }, [judetCod, primLat, primLon]);

  const onClickCerere = useCallback((id: number) => navigate(`/coordonator/alocare/${id}`), [navigate]);
  const onClickAdapost = useCallback((id: number) => navigate(`/adaposturi?selectat=${id}`), [navigate]);

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <div className="flex flex-wrap items-center gap-2.5">
            <h1 className="text-2xl font-bold text-slate-900">Dashboard operațional</h1>
            <span
              className={`inline-flex items-center gap-1.5 rounded-full px-2.5 py-0.5 text-xs font-semibold ${
                sseConectat ? 'bg-emerald-100 text-emerald-800' : 'bg-slate-200 text-slate-700'
              }`}
              title={
                sseConectat
                  ? 'Conectat în timp real prin Server-Sent Events (SSE)'
                  : 'Rezervă automată: actualizare la 10 secunde'
              }
            >
              <span className={`h-2 w-2 rounded-full ${sseConectat ? 'bg-emerald-600' : 'bg-slate-500'}`} />
              {sseConectat ? 'Live (SSE)' : 'Polling 10s'}
            </span>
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
            {sseConectat ? 'Actualizare în timp real (SSE) + rezervă la 10s' : 'Actualizare automată la 10 secunde'}
            {ultimaActualizare ? ` • Ultima actualizare: ${ultimaActualizare.toLocaleTimeString('ro-RO')}` : ''}
            {eroare && ultimaActualizare ? ' • datele pot fi învechite' : ''}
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
        <Grivei ipostaza="calm" ton="calm" compact dimensiune="mic" titlu="Eroare la actualizarea tabloului" mesaj={eroare} />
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

          {incarca && (
            <div role="status" className="mb-3">
              <Grivei
                ipostaza="alearga"
                ton="jucaus"
                compact
                dimensiune="mic"
                mesaj="Grivei actualizează harta operativă și starea stocurilor din adăposturi..."
              />
            </div>
          )}
          <HartaLeaflet
            centru={centruHarta}
            zoom={judetCod ? 11 : 7}
            inaltime="h-[420px]"
            adaposturi={adaposturi}
            stareStocAdaposturi={stareStocuri}
            cereri={toateCererileActive}
            onClickCerere={onClickCerere}
            onClickAdapost={onClickAdapost}
          />
        </div>

        <div className="space-y-6">
          <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
            <div className="flex items-center justify-between">
              <h2 className="text-base font-bold text-slate-900">Top cereri noi</h2>
              <Link to="/coordonator/coada" className="text-xs font-semibold text-orange-700 hover:underline">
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
                      className="font-semibold text-orange-700 hover:underline"
                    >
                      Alocă →
                    </Link>
                  </div>
                </div>
              ))}
              {cereriNoi.length === 0 && (
                <Grivei
                  ipostaza="multumit"
                  ton="jucaus"
                  compact
                  dimensiune="mic"
                  mesaj="Nu există cereri noi nealocate în acest județ."
                />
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
                <Grivei
                  ipostaza="multumit"
                  ton="jucaus"
                  compact
                  dimensiune="mic"
                  mesaj="Nicio alertă activă — stocurile și misiunile sunt în parametri."
                />
              )}
            </div>
          </div>
        </div>
      </div>

      {/* Predarea turei (sumar determinist, fără LLM) */}
      <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
        <div className="flex flex-wrap items-center justify-between gap-3 border-b border-slate-100 pb-3">
          <div>
            <h2 className="text-base font-bold text-slate-900">Predarea turei — rezumat operațional</h2>
            <p className="text-xs text-slate-500">
              Rezumat determinist pentru schimbul de tură: cereri, misiuni blocate, stocuri în scădere și loturi FEFO.
            </p>
          </div>
          <div className="flex items-center gap-2">
            <label htmlFor="ore-predare" className="text-xs font-semibold text-slate-600">
              Interval:
            </label>
            <select
              id="ore-predare"
              value={orePredare}
              onChange={(e) => setOrePredare(Number(e.target.value))}
              className="rounded-xl border border-slate-300 bg-white px-2.5 py-1.5 text-xs font-semibold"
            >
              <option value={4}>Ultimele 4 ore</option>
              <option value={8}>Ultimele 8 ore (o tură)</option>
              <option value={12}>Ultimele 12 ore</option>
              <option value={24}>Ultimele 24 ore</option>
            </select>
            <button
              type="button"
              onClick={() => void incarcaPredareTura(orePredare)}
              className="rounded-xl border border-slate-200 px-2.5 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
            >
              {incarcaPredare ? '...' : 'Actualizează'}
            </button>
            <button
              type="button"
              disabled={genereazaRezumat}
              onClick={() => void handleGenereazaRezumatAi()}
              className="rounded-xl bg-slate-900 px-3 py-1.5 text-xs font-semibold text-white hover:bg-slate-800 disabled:opacity-50"
            >
              {genereazaRezumat ? 'Se redactează...' : 'Rezumat Grivei (AI)'}
            </button>
          </div>
        </div>

        {rezumatNatural && (
          <div className="mt-3 rounded-xl border border-indigo-200 bg-indigo-50/70 p-3 text-xs text-indigo-950">
            <div className="flex items-center justify-between gap-2 font-bold">
              <span>Rezumat în limbaj natural ({rezumatNatural.furnizor})</span>
              <span className="text-[10px] font-normal opacity-80">{formateazaData(rezumatNatural.generatLa)}</span>
            </div>
            <p className="mt-1 leading-relaxed">{rezumatNatural.text}</p>
          </div>
        )}

        {!predare ? (
          <p className="mt-3 text-xs text-slate-500">Se calculează sumarul turei...</p>
        ) : (
          <div className="mt-4 space-y-4">
            <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-5">
              <div className="rounded-xl bg-slate-50 p-3">
                <div className="text-[11px] font-semibold uppercase text-slate-500">Cereri primite</div>
                <div className="mt-1 text-xl font-extrabold text-slate-900">{predare.cereriPrimite}</div>
              </div>
              <div className="rounded-xl bg-emerald-50/70 p-3">
                <div className="text-[11px] font-semibold uppercase text-emerald-700">Cereri rezolvate</div>
                <div className="mt-1 text-xl font-extrabold text-emerald-900">{predare.cereriRezolvate}</div>
              </div>
              <div className="rounded-xl bg-red-50/70 p-3">
                <div className="text-[11px] font-semibold uppercase text-red-700">Critice active</div>
                <div className="mt-1 text-xl font-extrabold text-red-900">{predare.cereriCriticeActive}</div>
              </div>
              <div className="rounded-xl bg-amber-50/70 p-3">
                <div className="text-[11px] font-semibold uppercase text-amber-800">Misiuni blocate</div>
                <div className="mt-1 text-xl font-extrabold text-amber-900">{predare.misiuniBlocate}</div>
              </div>
              <div className="rounded-xl bg-orange-50/70 p-3">
                <div className="text-[11px] font-semibold uppercase text-orange-800">Incidente active</div>
                <div className="mt-1 text-xl font-extrabold text-orange-900">{predare.incidenteActive}</div>
              </div>
            </div>

            <div className="grid gap-4 lg:grid-cols-2">
              <div>
                <h3 className="text-xs font-bold uppercase tracking-wide text-slate-600">
                  Puncte de atenție pentru tura următoare
                </h3>
                <ul className="mt-2 space-y-1.5 text-xs text-slate-700">
                  {predare.puncteAtentie.map((p, idx) => (
                    <li key={idx} className="rounded-lg border border-slate-200 bg-slate-50 px-3 py-2">
                      • {p}
                    </li>
                  ))}
                  {predare.loturiExpiraCurand.map((lot, idx) => (
                    <li
                      key={`lot-${idx}`}
                      className="rounded-lg border border-orange-200 bg-orange-50 px-3 py-2 text-orange-900"
                    >
                      ⏳ Lot FEFO expiră curând: {lot}
                    </li>
                  ))}
                </ul>
              </div>

              <div>
                <h3 className="text-xs font-bold uppercase tracking-wide text-slate-600">
                  Stocuri în scădere ({predare.stocuriInScadere.length})
                </h3>
                {predare.stocuriInScadere.length === 0 ? (
                  <p className="mt-2 text-xs text-slate-500">Niciun stoc sub prag sau în epuizare rapidă.</p>
                ) : (
                  <ul className="mt-2 max-h-44 space-y-1.5 overflow-y-auto text-xs">
                    {predare.stocuriInScadere.map((s) => (
                      <li
                        key={s.stocId}
                        className="flex items-center justify-between gap-2 rounded-lg border border-amber-200 bg-amber-50/60 px-3 py-2"
                      >
                        <div>
                          <span className="font-semibold text-slate-900">{s.resursaNume}</span> — {s.adapostNume} (
                          {s.judetCod})
                        </div>
                        <div className="shrink-0 text-right font-semibold text-amber-900">
                          {s.cantitate} {s.unitateMasura}
                          {s.oreRamaseEstimat != null && (
                            <span className="ml-1.5 text-red-700">({formateazaOreEpuizare(s.oreRamaseEstimat)})</span>
                          )}
                        </div>
                      </li>
                    ))}
                  </ul>
                )}
              </div>
            </div>
          </div>
        )}
      </div>

      {/* Prognoza cererilor pe zone + Sugestii de mutare stocuri (Etapa 4 — cu confirmare umană) */}
      <div className="grid gap-6 lg:grid-cols-2">
        <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
          <div className="flex items-center justify-between gap-2 border-b border-slate-100 pb-2.5">
            <div>
              <h2 className="text-base font-bold text-slate-900">Prognoza cererilor pe zone (6h)</h2>
              <p className="text-xs text-slate-500">Recomandări de poziționare preventivă a voluntarilor.</p>
            </div>
            <Link to="/coordonator/copilot" className="text-xs font-semibold text-orange-700 hover:underline">
              Copilot Grivei →
            </Link>
          </div>
          {prognozaZone.length === 0 ? (
            <p className="mt-3 text-xs text-slate-500">Nicio zonă cu presiune ridicată estimată în județul selectat.</p>
          ) : (
            <ul className="mt-3 space-y-2 text-xs">
              {prognozaZone.slice(0, 5).map((z) => (
                <li key={z.localitateId} className="rounded-xl border border-slate-200 bg-slate-50/70 p-3">
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-bold text-slate-900">
                      {z.localitate} ({z.judetCod})
                    </span>
                    <span className="rounded-full bg-orange-100 px-2 py-0.5 font-bold text-orange-900">
                      ~{z.cereriEstimate6h} cereri / 6h
                    </span>
                  </div>
                  <p className="mt-1 text-slate-700">{z.recomandare}</p>
                </li>
              ))}
            </ul>
          )}
        </div>

        <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
          <div className="border-b border-slate-100 pb-2.5">
            <h2 className="text-base font-bold text-slate-900">Sugestii mutare stocuri între adăposturi</h2>
            <p className="text-xs text-slate-500">Doar recomandări; transferul se execută exclusiv la confirmarea ta.</p>
          </div>
          {transferMesaj && (
            <div className="mt-3 rounded-xl border border-emerald-200 bg-emerald-50 px-3 py-2 text-xs text-emerald-900">
              {transferMesaj}
            </div>
          )}
          {sugestiiTransfer.length === 0 ? (
            <p className="mt-3 text-xs text-slate-500">Nu există transferuri de stoc necesare în acest moment.</p>
          ) : (
            <ul className="mt-3 space-y-2 text-xs">
              {sugestiiTransfer.slice(0, 4).map((s) => (
                <li key={`${s.stocSursaId}-${s.stocDestinatieId}`} className="rounded-xl border border-amber-200 bg-amber-50/60 p-3">
                  <div className="font-bold text-slate-900">
                    {s.resursaNume}: {s.cantitateSugerata} {s.unitateMasura} · {s.adapostSursaNume} →{' '}
                    {s.adapostDestinatieNume} ({s.distantaKm} km)
                  </div>
                  <p className="mt-1 text-slate-700">{s.motiv}</p>
                  <div className="mt-2 flex flex-wrap items-center justify-between gap-2">
                    <ButonFeedbackAi tipSugestie="STOC_TRANSFER" entitateId={s.stocDestinatieId} />
                    <button
                      type="button"
                      disabled={transferInCurs === s.stocDestinatieId}
                      onClick={() => void handleConfirmaTransfer(s)}
                      className="rounded-lg bg-orange-700 px-3 py-1 font-semibold text-white hover:bg-orange-800 disabled:opacity-50"
                    >
                      {transferInCurs === s.stocDestinatieId ? 'Se transferă...' : 'Confirmă transferul'}
                    </button>
                  </div>
                </li>
              ))}
            </ul>
          )}
        </div>
      </div>
    </div>
  );
}
