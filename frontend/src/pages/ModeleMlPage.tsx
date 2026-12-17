import { useCallback, useEffect, useState } from 'react';
import { Bar, BarChart, CartesianGrid, Legend, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { getMlCorecturi, getMlMetrici, getSumarFeedbackAi, reantreneazaUrgentaApi } from '../api/endpoints';
import { extrageMesajEroare } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { BadgeUrgenta } from '../components/Badge';
import { Grivei } from '../components/Grivei';
import type { CorecturaUrgentaDto, MetriciMlResponse, ReantrenareRezultatDto, SumarFeedbackDto } from '../types/api';
import { ETICHETE_NIVEL, formateazaData } from '../utils/format';

export function ModeleMlPage() {
  const { utilizator } = useAuth();
  const esteAdmin = utilizator?.rol === 'ADMIN';

  const [metrici, setMetrici] = useState<MetriciMlResponse | null>(null);
  const [corecturi, setCorecturi] = useState<CorecturaUrgentaDto[]>([]);
  const [sumarFeedback, setSumarFeedback] = useState<SumarFeedbackDto[]>([]);
  const [incarca, setIncarca] = useState(true);
  const [reantreneazaInCurs, setReantreneazaInCurs] = useState(false);
  const [rezultatReantrenare, setRezultatReantrenare] = useState<ReantrenareRezultatDto | null>(null);
  const [eroare, setEroare] = useState<string | null>(null);

  const incarcaDate = useCallback(async () => {
    setIncarca(true);
    try {
      const m = await getMlMetrici();
      setMetrici(m);
      void getSumarFeedbackAi().then(setSumarFeedback).catch(() => {});
      if (esteAdmin) {
        const c = await getMlCorecturi(true);
        setCorecturi(c);
      }
      setEroare(null);
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    } finally {
      setIncarca(false);
    }
  }, [esteAdmin]);

  useEffect(() => {
    void incarcaDate();
  }, [incarcaDate]);

  const handleReantrenare = async () => {
    setReantreneazaInCurs(true);
    setEroare(null);
    setRezultatReantrenare(null);
    try {
      const rez = await reantreneazaUrgentaApi();
      setRezultatReantrenare(rez);
      await incarcaDate();
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    } finally {
      setReantreneazaInCurs(false);
    }
  };

  const dateGraficComparatie = metrici?.disponibil
    ? [
        {
          model: 'Stoc (R²)',
          Model: Math.max(0, metrici.stoc?.model.r2 ?? 0),
          Baseline: Math.max(0, metrici.stoc?.baseline.r2 ?? 0),
        },
        {
          model: 'Urgență (F1)',
          Model: metrici.urgenta?.model.f1Macro ?? 0,
          Baseline: metrici.urgenta?.baseline.f1Macro ?? 0,
        },
        {
          model: 'Timp (R²)',
          Model: Math.max(0, metrici.timpRezolvare?.model.r2 ?? 0),
          Baseline: Math.max(0, metrici.timpRezolvare?.baseline.r2 ?? 0),
        },
        {
          model: 'Duplicate (F1)',
          Model: metrici.duplicate?.model.f1 ?? 0,
          Baseline: metrici.duplicate?.baseline.f1 ?? 0,
        },
      ]
    : [];

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Modele Machine Learning</h1>
          <p className="text-sm text-slate-600">
            Performanța modelelor comparată cu variante de bază simple. Toate datele inițiale de antrenare sunt simulate.
          </p>
        </div>

        <button
          type="button"
          onClick={() => void incarcaDate()}
          className="rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
        >
          Actualizează metrici
        </button>
      </div>

      {eroare && (
        <Grivei ipostaza="calm" ton="calm" compact dimensiune="mic" titlu="Atenție la comunicarea cu serviciul ML" mesaj={eroare} />
      )}

      {incarca ? (
        <Grivei
          ipostaza="alearga"
          ton="jucaus"
          titlu="Se încarcă metricile serviciului ML"
          mesaj="Grivei verifică modelele de prognoză, clasificare și detectare a duplicatelor..."
        />
      ) : !metrici || !metrici.disponibil ? (
        <Grivei
          ipostaza="doarme"
          ton="calm"
          dimensiune="mare"
          titlu="Grivei doarme — serviciul ML nu este activ momentan"
          mesaj={`${metrici?.mesaj ?? 'Nu s-a putut stabili conexiunea cu containerul ML.'} Platforma ResQ continuă să funcționeze complet pe regulile deterministe de prioritizare și alocare, fără nicio blocare.`}
        />
      ) : (
        <>
          {/* Stare + Grafic comparativ */}
          <div className="grid gap-6 lg:grid-cols-3">
            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm lg:col-span-2">
              <div className="flex items-center justify-between">
                <h2 className="text-base font-bold text-slate-900">Model ML vs. Variantă de bază (Baseline)</h2>
                <span className="rounded-full bg-emerald-100 px-2.5 py-0.5 text-xs font-semibold text-emerald-800">
                  Serviciu ML activ
                </span>
              </div>
              <div className="mt-4 h-64">
                <ResponsiveContainer width="100%" height="100%">
                  <BarChart data={dateGraficComparatie}>
                    <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
                    <XAxis dataKey="model" fontSize={12} />
                    <YAxis domain={[0, 1]} fontSize={12} />
                    <Tooltip />
                    <Legend />
                    <Bar dataKey="Model" fill="#7e22ce" radius={[6, 6, 0, 0]} />
                    <Bar dataKey="Baseline" fill="#94a3b8" radius={[6, 6, 0, 0]} />
                  </BarChart>
                </ResponsiveContainer>
              </div>
            </div>

            <div className="space-y-4 rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <h2 className="text-base font-bold text-slate-900">Rezumat antrenare</h2>
              <dl className="space-y-2 text-xs">
                <div className="flex justify-between">
                  <dt className="text-slate-500">Ultima actualizare</dt>
                  <dd className="font-semibold text-slate-800">{formateazaData(metrici.generatLa)}</dd>
                </div>
                <div className="flex justify-between">
                  <dt className="text-slate-500">Versiune model urgență</dt>
                  <dd className="font-semibold text-purple-800">v{metrici.urgenta?.versiune}</dd>
                </div>
                <div className="flex justify-between">
                  <dt className="text-slate-500">Corecturi incluse în model</dt>
                  <dd className="font-semibold text-slate-800">{metrici.urgenta?.corecturiIncluse ?? 0}</dd>
                </div>
                <div className="flex justify-between">
                  <dt className="text-slate-500">Sursă date</dt>
                  <dd className="font-semibold text-slate-800">Simulate (seed fix)</dd>
                </div>
              </dl>
              <Grivei
                ipostaza="atent"
                ton="jucaus"
                compact
                dimensiune="mic"
                mesaj="Toate predicțiile sunt afișate ca Sugestie AI; deciziile finale aparțin întotdeauna coordonatorului."
              />
            </div>
          </div>

          {/* Carduri detaliate pentru cele 4 modele */}
          <div className="grid gap-4 md:grid-cols-2">
            {metrici.stoc && (
              <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
                <div className="flex items-center justify-between">
                  <h3 className="text-base font-bold text-slate-900">1. Prognoza consumului de stoc</h3>
                  <span className="rounded bg-slate-100 px-2 py-0.5 text-xs font-mono">v{metrici.stoc.versiune}</span>
                </div>
                <p className="mt-1 text-xs text-slate-500">{metrici.stoc.algoritm}</p>
                <div className="mt-3 grid grid-cols-3 gap-2 text-center text-xs">
                  <div className="rounded-xl bg-slate-50 p-2.5">
                    <div className="text-slate-500">MAE</div>
                    <div className="mt-0.5 text-base font-bold text-slate-900">{metrici.stoc.model.mae}</div>
                    <div className="text-[10px] text-slate-400">base: {metrici.stoc.baseline.mae}</div>
                  </div>
                  <div className="rounded-xl bg-slate-50 p-2.5">
                    <div className="text-slate-500">RMSE</div>
                    <div className="mt-0.5 text-base font-bold text-slate-900">{metrici.stoc.model.rmse}</div>
                    <div className="text-[10px] text-slate-400">base: {metrici.stoc.baseline.rmse}</div>
                  </div>
                  <div className="rounded-xl bg-purple-50 p-2.5">
                    <div className="text-purple-700">R²</div>
                    <div className="mt-0.5 text-base font-bold text-purple-900">{metrici.stoc.model.r2}</div>
                    <div className="text-[10px] text-purple-600">base: {metrici.stoc.baseline.r2}</div>
                  </div>
                </div>
              </div>
            )}

            {metrici.timpRezolvare && (
              <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
                <div className="flex items-center justify-between">
                  <h3 className="text-base font-bold text-slate-900">2. Estimarea timpului de rezolvare</h3>
                  <span className="rounded bg-slate-100 px-2 py-0.5 text-xs font-mono">
                    v{metrici.timpRezolvare.versiune}
                  </span>
                </div>
                <p className="mt-1 text-xs text-slate-500">{metrici.timpRezolvare.algoritm}</p>
                <div className="mt-3 grid grid-cols-3 gap-2 text-center text-xs">
                  <div className="rounded-xl bg-slate-50 p-2.5">
                    <div className="text-slate-500">MAE (min)</div>
                    <div className="mt-0.5 text-base font-bold text-slate-900">{metrici.timpRezolvare.model.mae}</div>
                    <div className="text-[10px] text-slate-400">base: {metrici.timpRezolvare.baseline.mae}</div>
                  </div>
                  <div className="rounded-xl bg-slate-50 p-2.5">
                    <div className="text-slate-500">RMSE (min)</div>
                    <div className="mt-0.5 text-base font-bold text-slate-900">{metrici.timpRezolvare.model.rmse}</div>
                    <div className="text-[10px] text-slate-400">base: {metrici.timpRezolvare.baseline.rmse}</div>
                  </div>
                  <div className="rounded-xl bg-purple-50 p-2.5">
                    <div className="text-purple-700">R²</div>
                    <div className="mt-0.5 text-base font-bold text-purple-900">{metrici.timpRezolvare.model.r2}</div>
                    <div className="text-[10px] text-purple-600">base: {metrici.timpRezolvare.baseline.r2}</div>
                  </div>
                </div>
              </div>
            )}

            {metrici.duplicate && (
              <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
                <div className="flex items-center justify-between">
                  <h3 className="text-base font-bold text-slate-900">3. Detectarea cererilor duplicate</h3>
                  <span className="rounded bg-slate-100 px-2 py-0.5 text-xs font-mono">
                    v{metrici.duplicate.versiune}
                  </span>
                </div>
                <p className="mt-1 text-xs text-slate-500">{metrici.duplicate.algoritm}</p>
                <div className="mt-3 grid grid-cols-3 gap-2 text-center text-xs">
                  <div className="rounded-xl bg-slate-50 p-2.5">
                    <div className="text-slate-500">Precizie</div>
                    <div className="mt-0.5 text-base font-bold text-slate-900">
                      {(metrici.duplicate.model.precizie * 100).toFixed(1)}%
                    </div>
                    <div className="text-[10px] text-slate-400">
                      base: {(metrici.duplicate.baseline.precizie * 100).toFixed(1)}%
                    </div>
                  </div>
                  <div className="rounded-xl bg-slate-50 p-2.5">
                    <div className="text-slate-500">Recall</div>
                    <div className="mt-0.5 text-base font-bold text-slate-900">
                      {(metrici.duplicate.model.recall * 100).toFixed(1)}%
                    </div>
                    <div className="text-[10px] text-slate-400">
                      base: {(metrici.duplicate.baseline.recall * 100).toFixed(1)}%
                    </div>
                  </div>
                  <div className="rounded-xl bg-purple-50 p-2.5">
                    <div className="text-purple-700">F1</div>
                    <div className="mt-0.5 text-base font-bold text-purple-900">
                      {(metrici.duplicate.model.f1 * 100).toFixed(1)}%
                    </div>
                    <div className="text-[10px] text-purple-600">
                      base: {(metrici.duplicate.baseline.f1 * 100).toFixed(1)}%
                    </div>
                  </div>
                </div>
              </div>
            )}

            {metrici.urgenta && (
              <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
                <div className="flex items-center justify-between">
                  <h3 className="text-base font-bold text-slate-900">4. Clasificarea urgenței din text</h3>
                  <span className="rounded bg-purple-100 px-2 py-0.5 text-xs font-mono font-bold text-purple-800">
                    v{metrici.urgenta.versiune}
                  </span>
                </div>
                <p className="mt-1 text-xs text-slate-500">{metrici.urgenta.algoritm}</p>
                <div className="mt-3 grid grid-cols-2 gap-2 text-center text-xs">
                  <div className="rounded-xl bg-slate-50 p-2.5">
                    <div className="text-slate-500">Acuratețe</div>
                    <div className="mt-0.5 text-base font-bold text-slate-900">
                      {(metrici.urgenta.model.acuratete * 100).toFixed(1)}%
                    </div>
                    <div className="text-[10px] text-slate-400">
                      base: {(metrici.urgenta.baseline.acuratete * 100).toFixed(1)}%
                    </div>
                  </div>
                  <div className="rounded-xl bg-purple-50 p-2.5">
                    <div className="text-purple-700">F1 Macro</div>
                    <div className="mt-0.5 text-base font-bold text-purple-900">
                      {(metrici.urgenta.model.f1Macro * 100).toFixed(1)}%
                    </div>
                    <div className="text-[10px] text-purple-600">
                      base: {(metrici.urgenta.baseline.f1Macro * 100).toFixed(1)}%
                    </div>
                  </div>
                </div>
                <div className="mt-3 flex flex-wrap gap-1.5 text-[11px]">
                  {metrici.urgenta.model.etichete.map((clasa) => (
                    <span key={clasa} className="rounded-md bg-slate-100 px-2 py-0.5 text-slate-700">
                      {ETICHETE_NIVEL[clasa]}: F1 {(metrici.urgenta!.model.f1PeClase[clasa] * 100).toFixed(1)}%
                    </span>
                  ))}
                </div>
              </div>
            )}
          </div>

          {/* Matricea de confuzie pentru urgență */}
          {metrici.urgenta && (
            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <h2 className="text-base font-bold text-slate-900">Matricea de confuzie — Clasificare urgență</h2>
              <p className="mt-0.5 text-xs text-slate-500">Rânduri = clasă reală (test), Coloane = clasă prezisă</p>
              <div className="mt-4 overflow-x-auto">
                <table className="min-w-full border-collapse text-center text-xs">
                  <thead>
                    <tr>
                      <th className="border border-slate-200 bg-slate-50 px-3 py-2 text-left text-slate-500">
                        Real \ Prezis
                      </th>
                      {metrici.urgenta.model.etichete.map((et) => (
                        <th key={et} className="border border-slate-200 bg-slate-50 px-3 py-2 font-bold text-slate-700">
                          {ETICHETE_NIVEL[et]}
                        </th>
                      ))}
                    </tr>
                  </thead>
                  <tbody>
                    {metrici.urgenta.model.matriceConfuzie.map((rand, i) => (
                      <tr key={metrici.urgenta!.model.etichete[i]}>
                        <th className="border border-slate-200 bg-slate-50 px-3 py-2 text-left font-bold text-slate-700">
                          {ETICHETE_NIVEL[metrici.urgenta!.model.etichete[i]]}
                        </th>
                        {rand.map((val, j) => (
                          <td
                            key={j}
                            className={`border border-slate-200 px-3 py-2 font-mono ${
                              i === j
                                ? 'bg-emerald-50 font-bold text-emerald-900'
                                : val > 0
                                  ? 'bg-red-50 font-semibold text-red-700'
                                  : 'text-slate-400'
                            }`}
                          >
                            {val}
                          </td>
                        ))}
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          )}
        </>
      )}

      {/* Reantrenare din corecturi (doar ADMIN) */}
      {esteAdmin && (
        <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <h2 className="text-base font-bold text-slate-900">
                Corecturi ale coordonatorilor nefolosite ({corecturi.length})
              </h2>
              <p className="text-xs text-slate-500">
                La reantrenare, corecturile primesc pondere 3×. Modelul nou este acceptat doar dacă F1 macro nu scade.
              </p>
            </div>
            <button
              type="button"
              disabled={reantreneazaInCurs || corecturi.length === 0 || !metrici?.disponibil}
              onClick={() => void handleReantrenare()}
              className="rounded-xl bg-purple-700 px-5 py-2.5 text-sm font-semibold text-white hover:bg-purple-800 disabled:opacity-50"
            >
              {reantreneazaInCurs ? 'Se reantrenează...' : 'Reantrenează modelul de urgență'}
            </button>
          </div>

          {rezultatReantrenare && (
            <div
              className={`mt-4 rounded-xl border px-4 py-3 text-sm ${
                rezultatReantrenare.acceptat
                  ? 'border-emerald-200 bg-emerald-50 text-emerald-900'
                  : 'border-amber-200 bg-amber-50 text-amber-900'
              }`}
            >
              <div className="font-bold">
                {rezultatReantrenare.acceptat ? 'Model actualizat!' : 'Model păstrat (neactualizat)'}
              </div>
              <p className="mt-0.5 text-xs">{rezultatReantrenare.motiv}</p>
            </div>
          )}

          {corecturi.length > 0 && (
            <div className="mt-4 overflow-x-auto">
              <table className="min-w-full divide-y divide-slate-200 text-left text-xs">
                <thead className="bg-slate-50 uppercase text-slate-500">
                  <tr>
                    <th className="px-3 py-2">Data</th>
                    <th className="px-3 py-2">Descriere</th>
                    <th className="px-3 py-2">Sugestie ML</th>
                    <th className="px-3 py-2">Nivel ales</th>
                    <th className="px-3 py-2">Coordonator</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {corecturi.slice(0, 10).map((c) => (
                    <tr key={c.id}>
                      <td className="whitespace-nowrap px-3 py-2 text-slate-500">{formateazaData(c.data)}</td>
                      <td className="max-w-md px-3 py-2 text-slate-800">{c.descriere}</td>
                      <td className="px-3 py-2">
                        {c.nivelSugerat ? <BadgeUrgenta nivel={c.nivelSugerat} /> : <span className="text-slate-400">—</span>}
                      </td>
                      <td className="px-3 py-2">
                        <BadgeUrgenta nivel={c.nivelCorectat} />
                      </td>
                      <td className="px-3 py-2 text-slate-600">{c.utilizatorNume}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}

      {/* Sumar feedback 👍/👎 colectat pe sugestiile AI/ML (Etapa 4) */}
      {sumarFeedback.length > 0 && (
        <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
          <h2 className="text-base font-bold text-slate-900">Feedback coordonatori pe sugestii AI / ML (👍 / 👎)</h2>
          <p className="text-xs text-slate-500">
            Folosit pentru monitorizarea calității sugestiilor și prioritizarea reantrenărilor.
          </p>
          <div className="mt-3 grid gap-3 sm:grid-cols-2 lg:grid-cols-5">
            {sumarFeedback.map((f) => (
              <div key={f.tipSugestie} className="rounded-xl border border-slate-200 bg-slate-50 p-3 text-xs">
                <div className="font-bold text-slate-800">{f.tipSugestie}</div>
                <div className="mt-1 flex items-center gap-2 text-sm font-extrabold">
                  <span className="text-emerald-700">👍 {f.pozitive}</span>
                  <span className="text-red-700">👎 {f.negative}</span>
                </div>
                <div className="mt-1 text-[11px] text-slate-500">
                  {f.total > 0 ? `Aprobare: ${f.rataAprobareProcent}%` : 'Fără voturi încă'}
                </div>
              </div>
            ))}
          </div>
        </div>
      )}
    </div>
  );
}
