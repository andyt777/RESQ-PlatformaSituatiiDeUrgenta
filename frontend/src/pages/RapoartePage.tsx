import { useEffect, useMemo, useState } from 'react';
import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { getAdaposturi, getCoadaCereri, getJudete } from '../api/endpoints';
import { extrageMesajEroare } from '../api/client';
import type { AdapostDto, CerereCoadaDto, JudetDto, NivelUrgenta } from '../types/api';
import { ETICHETE_NIVEL } from '../utils/format';

export function RapoartePage() {
  const [judete, setJudete] = useState<JudetDto[]>([]);
  const [judet, setJudet] = useState('GL');
  const [de, setDe] = useState('');
  const [pana, setPana] = useState('');

  const [adaposturi, setAdaposturi] = useState<AdapostDto[]>([]);
  const [cereriActive, setCereriActive] = useState<CerereCoadaDto[]>([]);
  const [incarca, setIncarca] = useState(true);
  const [eroare, setEroare] = useState<string | null>(null);

  useEffect(() => {
    void getJudete().then(setJudete).catch(() => {});
  }, []);

  useEffect(() => {
    let activ = true;
    setIncarca(true);
    const cod = judet || undefined;
    Promise.all([
      getAdaposturi(cod),
      getCoadaCereri({ judet: cod, status: 'NOUA' }),
      getCoadaCereri({ judet: cod, status: 'ALOCATA' }),
      getCoadaCereri({ judet: cod, status: 'IN_LIVRARE' }),
    ])
      .then(([ad, noi, alocate, livrare]) => {
        if (!activ) return;
        setAdaposturi(ad);
        setCereriActive([...noi, ...alocate, ...livrare]);
        setEroare(null);
      })
      .catch((err) => {
        if (activ) setEroare(extrageMesajEroare(err));
      })
      .finally(() => {
        if (activ) setIncarca(false);
      });
    return () => {
      activ = false;
    };
  }, [judet]);

  const dateUrgenta = useMemo(() => {
    const nivele: NivelUrgenta[] = ['CRITIC', 'RIDICAT', 'MEDIU', 'SCAZUT'];
    return nivele.map((n) => ({
      nivel: ETICHETE_NIVEL[n],
      cereri: cereriActive.filter((c) => c.nivelUrgenta === n).length,
    }));
  }, [cereriActive]);

  const dateAdaposturi = useMemo(
    () =>
      adaposturi.map((a) => ({
        nume: a.nume.length > 18 ? `${a.nume.slice(0, 18)}…` : a.nume,
        ocupare: a.ocupare,
        capacitate: a.capacitate,
      })),
    [adaposturi],
  );

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Rapoarte operaționale</h1>
          <p className="text-sm text-slate-600">
            Situația adăposturilor și distribuția cererilor active pe județ.
          </p>
        </div>
      </div>

      <div className="grid gap-3 rounded-2xl border border-slate-200 bg-white p-4 shadow-sm sm:grid-cols-3">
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
            <option value="">Toate județele</option>
            {judete.map((j) => (
              <option key={j.id} value={j.cod}>
                {j.nume} ({j.cod})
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
      </div>

      <div className="rounded-xl border border-blue-200 bg-blue-50 px-4 py-3 text-xs text-blue-900">
        Exportul CSV complet și statisticile istorice pe perioadă (<code>/api/rapoarte</code> și{' '}
        <code>/api/rapoarte/csv</code>) se conectează în Etapa 6. Graficele de mai jos afișează datele live curente.
      </div>

      {eroare && (
        <div className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">{eroare}</div>
      )}

      {incarca ? (
        <div className="rounded-2xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
          Se încarcă datele pentru grafice...
        </div>
      ) : (
        <div className="grid gap-6 lg:grid-cols-2">
          <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
            <h2 className="text-base font-bold text-slate-900">Cereri active după nivel de urgență</h2>
            <div className="mt-4 h-72">
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={dateUrgenta}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
                  <XAxis dataKey="nivel" fontSize={12} />
                  <YAxis allowDecimals={false} fontSize={12} />
                  <Tooltip />
                  <Bar dataKey="cereri" fill="#b91c1c" radius={[6, 6, 0, 0]} name="Cereri active" />
                </BarChart>
              </ResponsiveContainer>
            </div>
          </div>

          <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
            <h2 className="text-base font-bold text-slate-900">Ocupare vs. capacitate adăposturi</h2>
            <div className="mt-4 h-72">
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={dateAdaposturi}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
                  <XAxis dataKey="nume" fontSize={11} />
                  <YAxis allowDecimals={false} fontSize={12} />
                  <Tooltip />
                  <Bar dataKey="ocupare" fill="#d97706" radius={[6, 6, 0, 0]} name="Ocupare" />
                  <Bar dataKey="capacitate" fill="#cbd5e1" radius={[6, 6, 0, 0]} name="Capacitate" />
                </BarChart>
              </ResponsiveContainer>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
