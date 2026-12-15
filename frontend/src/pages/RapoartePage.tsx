import { useEffect, useMemo, useRef, useState, type FormEvent } from 'react';
import { Bar, BarChart, CartesianGrid, Legend, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { descarcaRaportCsv, getIncidente, getJudete, getRaport } from '../api/endpoints';
import { extrageMesajEroare } from '../api/client';
import { Grivei } from '../components/Grivei';
import type { IncidentDto, JudetDto, NivelUrgenta, RaportDto } from '../types/api';
import { ETICHETE_NIVEL, formateazaMinute } from '../utils/format';

/** Data calendaristică LOCALĂ (YYYY-MM-DD); toISOString() ar da data UTC (greșită după miezul nopții în România). */
function dataLocala(offsetZile: number): string {
  const d = new Date();
  d.setDate(d.getDate() + offsetZile);
  const an = d.getFullYear();
  const luna = String(d.getMonth() + 1).padStart(2, '0');
  const zi = String(d.getDate()).padStart(2, '0');
  return `${an}-${luna}-${zi}`;
}

interface FiltreRaport {
  judet: string;
  incidentId: number | '';
  de: string;
  pana: string;
}

function parametri(f: FiltreRaport) {
  return {
    judet: f.judet || undefined,
    incidentId: f.incidentId !== '' ? f.incidentId : undefined,
    de: f.de || undefined,
    pana: f.pana || undefined,
  };
}

export function RapoartePage() {
  const [judete, setJudete] = useState<JudetDto[]>([]);
  const [incidente, setIncidente] = useState<IncidentDto[]>([]);
  // Filtrele din formular (ciornă) și cele aplicate efectiv; raportul se cere doar la „Aplică”.
  const [judet, setJudet] = useState('GL');
  const [incidentId, setIncidentId] = useState<number | ''>('');
  const [de, setDe] = useState(() => dataLocala(-30));
  const [pana, setPana] = useState(() => dataLocala(0));
  const [aplicate, setAplicate] = useState<FiltreRaport>(() => ({
    judet: 'GL',
    incidentId: '',
    de: dataLocala(-30),
    pana: dataLocala(0),
  }));

  const [raport, setRaport] = useState<RaportDto | null>(null);
  const [incarca, setIncarca] = useState(true);
  const [exporta, setExporta] = useState(false);
  const [eroare, setEroare] = useState<string | null>(null);
  const secventaRef = useRef(0);

  useEffect(() => {
    void getJudete().then(setJudete).catch(() => {});
    void getIncidente().then(setIncidente).catch(() => {});
  }, []);

  useEffect(() => {
    const secventa = ++secventaRef.current;
    setIncarca(true);
    getRaport(parametri(aplicate))
      .then((date) => {
        if (secventa !== secventaRef.current) return;
        setRaport(date);
        setEroare(null);
      })
      .catch((err: unknown) => {
        if (secventa !== secventaRef.current) return;
        setEroare(extrageMesajEroare(err));
      })
      .finally(() => {
        if (secventa === secventaRef.current) setIncarca(false);
      });
  }, [aplicate]);

  const filtreModificate =
    judet !== aplicate.judet || incidentId !== aplicate.incidentId || de !== aplicate.de || pana !== aplicate.pana;

  const handleAplica = (e: FormEvent) => {
    e.preventDefault();
    if (de && pana && de > pana) {
      setEroare('Data de început trebuie să fie înainte de data de sfârșit.');
      return;
    }
    setEroare(null);
    setAplicate({ judet, incidentId, de, pana });
  };

  const handleExportCsv = async () => {
    setExporta(true);
    setEroare(null);
    try {
      // Exportul folosește filtrele aplicate, ca CSV-ul să corespundă graficelor afișate.
      await descarcaRaportCsv(parametri(aplicate));
    } catch (err) {
      setEroare(extrageMesajEroare(err, 'Nu s-a putut descărca fișierul CSV.'));
    } finally {
      setExporta(false);
    }
  };

  const dateUrgenta = useMemo(() => {
    if (!raport) return [];
    const nivele: NivelUrgenta[] = ['CRITIC', 'RIDICAT', 'MEDIU', 'SCAZUT'];
    return nivele.map((n) => ({
      nivel: ETICHETE_NIVEL[n],
      cereri: raport.cereriPeNivel[n] ?? 0,
    }));
  }, [raport]);

  const dateResurse = useMemo(
    () =>
      (raport?.resurseDistribuite ?? []).map((r) => ({
        resursa: r.resursaNume.length > 16 ? `${r.resursaNume.slice(0, 16)}…` : r.resursaNume,
        cantitate: r.cantitateDistribuita,
      })),
    [raport],
  );

  const dateAdaposturi = useMemo(
    () =>
      (raport?.adaposturi ?? []).map((a) => ({
        // `eticheta` (backend nou) e unică per adăpost; nu o trunchiem ca axa să nu comaseze adăposturi omonime.
        nume: a.eticheta ?? (a.nume.length > 18 ? `${a.nume.slice(0, 18)}…` : a.nume),
        ocupare: a.ocupare,
        capacitate: a.capacitate,
      })),
    [raport],
  );

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Rapoarte operaționale</h1>
          <p className="text-sm text-slate-600">
            Indicatori pe județ și perioadă, resurse distribuite, grad de ocupare și export CSV.
          </p>
        </div>

        <button
          type="button"
          disabled={exporta || incarca}
          onClick={() => void handleExportCsv()}
          className="rounded-xl bg-slate-900 px-4 py-2.5 text-sm font-semibold text-white hover:bg-slate-800 disabled:opacity-50"
        >
          {exporta ? 'Se generează CSV...' : 'Descarcă raport CSV'}
        </button>
      </div>

      {/* Filtre */}
      <form
        onSubmit={handleAplica}
        className="grid gap-3 rounded-2xl border border-slate-200 bg-white p-4 shadow-sm sm:grid-cols-5 sm:items-end"
      >
        <div>
          <label className="block text-xs font-semibold text-slate-600" htmlFor="rap-judet">
            Județ
          </label>
          <select
            id="rap-judet"
            value={judet}
            onChange={(e) => setJudet(e.target.value)}
            className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
          >
            <option value="">Toate județele mele</option>
            {judete.map((j) => (
              <option key={j.id} value={j.cod}>
                {j.nume} ({j.cod})
              </option>
            ))}
          </select>
        </div>
        <div>
          <label className="block text-xs font-semibold text-slate-600" htmlFor="rap-incident">
            Incident (opțional)
          </label>
          <select
            id="rap-incident"
            value={incidentId}
            onChange={(e) => {
              const val = e.target.value ? Number(e.target.value) : '';
              setIncidentId(val);
              if (val !== '') {
                const inc = incidente.find((i) => i.id === val);
                if (inc) setJudet(inc.judetCod);
              }
            }}
            className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
          >
            <option value="">Toate incidentele</option>
            {incidente.map((inc) => (
              <option key={inc.id} value={inc.id}>
                {inc.nume} ({inc.judetCod})
              </option>
            ))}
          </select>
        </div>
        <div>
          <label className="block text-xs font-semibold text-slate-600" htmlFor="rap-de">
            De la data
          </label>
          <input
            id="rap-de"
            type="date"
            value={de}
            onChange={(e) => setDe(e.target.value)}
            className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
          />
        </div>
        <div>
          <label className="block text-xs font-semibold text-slate-600" htmlFor="rap-pana">
            Până la data
          </label>
          <input
            id="rap-pana"
            type="date"
            value={pana}
            onChange={(e) => setPana(e.target.value)}
            className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
          />
        </div>
        <button
          type="submit"
          disabled={incarca && !filtreModificate}
          className="rounded-xl bg-orange-700 px-4 py-2 text-sm font-semibold text-white hover:bg-orange-800 disabled:opacity-50"
        >
          {filtreModificate ? 'Aplică filtrele' : 'Reîncarcă'}
        </button>
      </form>

      {eroare && (
        <Grivei ipostaza="calm" ton="calm" compact dimensiune="mic" titlu="Nu s-a putut genera raportul" mesaj={eroare} />
      )}

      {incarca || !raport ? (
        <Grivei
          ipostaza="alearga"
          ton="jucaus"
          titlu="Grivei centralizează raportul operațional"
          mesaj="Calculăm indicatorii pe perioadă, distribuția pe niveluri de urgență și resursele ieșite din stoc..."
        />
      ) : (
        <>
          {/* Indicatori cheie */}
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <div className="text-xs font-semibold uppercase text-slate-500">Cereri primite</div>
              <div className="mt-2 text-3xl font-extrabold text-slate-900">{raport.cereriPrimite}</div>
              <div className="mt-1 text-xs text-slate-500">
                {raport.incidentNume ? `${raport.incidentNume} · ` : ''}
                {raport.judetNume} ({raport.de} → {raport.pana})
              </div>
            </div>

            <div className="rounded-2xl border border-emerald-200 bg-emerald-50/50 p-5 shadow-sm">
              <div className="text-xs font-semibold uppercase text-emerald-800">Cereri rezolvate</div>
              <div className="mt-2 text-3xl font-extrabold text-emerald-900">{raport.cereriRezolvate}</div>
              <div className="mt-1 text-xs text-emerald-800">
                Rată rezolvare:{' '}
                {raport.cereriPrimite > 0 ? Math.round((raport.cereriRezolvate / raport.cereriPrimite) * 100) : 0}%
              </div>
            </div>

            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <div className="text-xs font-semibold uppercase text-slate-500">Timp mediu rezolvare</div>
              <div className="mt-2 text-3xl font-extrabold text-slate-900">
                {raport.timpMediuRezolvareMinute !== null
                  ? formateazaMinute(Math.round(raport.timpMediuRezolvareMinute))
                  : '—'}
              </div>
              <div className="mt-1 text-xs text-slate-500">Calculat pentru cererile finalizate</div>
            </div>

            <div className="rounded-2xl border border-amber-200 bg-amber-50/50 p-5 shadow-sm">
              <div className="text-xs font-semibold uppercase text-amber-800">Grad mediu ocupare</div>
              <div className="mt-2 text-3xl font-extrabold text-amber-900">
                {(raport.gradMediuOcupare * 100).toFixed(1)}%
              </div>
              <div className="mt-1 text-xs text-amber-800">{raport.adaposturi.length} adăposturi în raport</div>
            </div>
          </div>

          {/* Grafice */}
          <div className="grid gap-6 lg:grid-cols-2">
            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <h2 className="text-base font-bold text-slate-900">Cereri primite după nivel de urgență</h2>
              <div className="mt-4 h-64">
                <ResponsiveContainer width="100%" height="100%">
                  <BarChart data={dateUrgenta}>
                    <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
                    <XAxis dataKey="nivel" fontSize={12} />
                    <YAxis allowDecimals={false} fontSize={12} />
                    <Tooltip />
                    <Bar dataKey="cereri" fill="#ea580c" radius={[6, 6, 0, 0]} name="Cereri" />
                  </BarChart>
                </ResponsiveContainer>
              </div>
            </div>

            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <h2 className="text-base font-bold text-slate-900">Resurse distribuite în perioadă (IEȘIRI)</h2>
              {dateResurse.length === 0 ? (
                <div className="flex h-64 items-center justify-center">
                  <Grivei
                    ipostaza="multumit"
                    ton="calm"
                    compact
                    dimensiune="mic"
                    mesaj="Nicio distribuire (ieșire din stoc) înregistrată în intervalul selectat."
                  />
                </div>
              ) : (
                <div className="mt-4 h-64">
                  <ResponsiveContainer width="100%" height="100%">
                    <BarChart data={dateResurse}>
                      <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
                      <XAxis dataKey="resursa" fontSize={11} />
                      <YAxis allowDecimals={false} fontSize={12} />
                      <Tooltip />
                      <Bar dataKey="cantitate" fill="#0f766e" radius={[6, 6, 0, 0]} name="Cantitate distribuită" />
                    </BarChart>
                  </ResponsiveContainer>
                </div>
              )}
            </div>

            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm lg:col-span-2">
              <h2 className="text-base font-bold text-slate-900">Ocupare vs. capacitate adăposturi</h2>
              <div className="mt-4 h-64">
                <ResponsiveContainer width="100%" height="100%">
                  <BarChart data={dateAdaposturi}>
                    <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
                    <XAxis dataKey="nume" fontSize={11} />
                    <YAxis allowDecimals={false} fontSize={12} />
                    <Tooltip />
                    <Legend />
                    <Bar dataKey="ocupare" fill="#d97706" radius={[6, 6, 0, 0]} name="Ocupare" />
                    <Bar dataKey="capacitate" fill="#cbd5e1" radius={[6, 6, 0, 0]} name="Capacitate" />
                  </BarChart>
                </ResponsiveContainer>
              </div>
            </div>
          </div>

          {/* Tabel detalii resurse distribuite & stocuri pe județe */}
          <div className="grid gap-6 lg:grid-cols-2">
            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <h2 className="text-base font-bold text-slate-900">Detalii resurse distribuite</h2>
              <div className="mt-3 overflow-x-auto">
                <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
                  <thead className="bg-slate-50 text-xs uppercase text-slate-500">
                    <tr>
                      <th className="px-3 py-2">Resursă</th>
                      <th className="px-3 py-2">Tip</th>
                      <th className="px-3 py-2 text-right">Distribuit</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {raport.resurseDistribuite.length === 0 ? (
                      <tr>
                        <td colSpan={3} className="px-3 py-4 text-center text-xs text-slate-500">
                          Fără mișcări de ieșire în această perioadă.
                        </td>
                      </tr>
                    ) : (
                      raport.resurseDistribuite.map((r) => (
                        <tr key={r.resursaId}>
                          <td className="px-3 py-2 font-medium text-slate-900">{r.resursaNume}</td>
                          <td className="px-3 py-2 text-xs text-slate-500">{r.tipResursa}</td>
                          <td className="px-3 py-2 text-right font-bold text-slate-900">
                            {r.cantitateDistribuita} {r.unitateMasura}
                          </td>
                        </tr>
                      ))
                    )}
                  </tbody>
                </table>
              </div>
            </div>

            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <h2 className="text-base font-bold text-slate-900">Stocuri cumulate pe județe</h2>
              <div className="mt-3 flex flex-wrap gap-2">
                {Object.entries(raport.stocuriPeJudete).map(([cod, total]) => (
                  <div key={cod} className="rounded-xl border border-slate-200 bg-slate-50 px-4 py-2.5 text-xs">
                    <span className="font-mono font-bold text-slate-900">{cod}</span>:{' '}
                    <span className="font-semibold text-slate-700">{total} unități</span>
                  </div>
                ))}
              </div>
            </div>
          </div>
        </>
      )}
    </div>
  );
}
