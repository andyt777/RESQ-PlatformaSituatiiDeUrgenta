import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { actualizeazaVerificareCerere, getCoadaCereri, getJudete, schimbaNivelCerere } from '../api/endpoints';
import { extrageMesajEroare } from '../api/client';
import { BadgeStatusCerere, BadgeSugestieAi, BadgeUrgenta, Paginare } from '../components/Badge';
import { ButonFeedbackAi } from '../components/ButonFeedbackAi';
import { Grivei } from '../components/Grivei';
import { usePolling } from '../hooks/usePolling';
import { useSseEvenimente } from '../hooks/useSseEvenimente';
import type { CerereCoadaDto, JudetDto, NivelUrgenta, StatusCerere } from '../types/api';
import { CLASE_VERIFICARE, ETICHETE_NIVEL, ETICHETE_VERIFICARE, formateazaMinute } from '../utils/format';

type CheieSortare = 'scor' | 'minuteAsteptare' | 'nrPersoane';

const PE_PAGINA = 10;

export function CoadaCereriPage() {
  const navigate = useNavigate();
  const [judete, setJudete] = useState<JudetDto[]>([]);
  const [judet, setJudet] = useState('');
  const [nivel, setNivel] = useState<NivelUrgenta | ''>('');
  const [status, setStatus] = useState<StatusCerere>('NOUA');
  const [cautare, setCautare] = useState('');
  const [sortCheie, setSortCheie] = useState<CheieSortare>('scor');
  const [sortAsc, setSortAsc] = useState(false);
  const [pagina, setPagina] = useState(0);
  const [indexSelectat, setIndexSelectat] = useState(0);
  const [explicatieDeschisaId, setExplicatieDeschisaId] = useState<number | null>(null);

  const [eroareActiune, setEroareActiune] = useState<string | null>(null);
  const [mesaj, setMesaj] = useState<string | null>(null);
  // Modificări locale (schimbare de nivel) aplicate peste ultimul răspuns până la următorul polling
  const [suprascrieri, setSuprascrieri] = useState<Record<number, { cerere: CerereCoadaDto; la: number }>>({});

  // Identitatea funcției se schimbă cu filtrele; usePolling ignoră răspunsurile pentru filtrele vechi.
  const incarcaCoada = useCallback(
    (semnal: AbortSignal) => getCoadaCereri({ judet: judet || undefined, nivel, status }, semnal),
    [judet, nivel, status],
  );
  const { date, eroare: eroarePolling, incarca, ultimaActualizare, reincarca } = usePolling(incarcaCoada, 10_000);
  const { conectat: sseConectat } = useSseEvenimente(
    useCallback(() => {
      void reincarca();
    }, [reincarca]),
    { tipuri: ['CERERE_NOUA', 'CERERE_ACTUALIZATA', 'ALOCARE_CONFIRMATA', 'MISIUNE_ACTUALIZATA'] },
  );

  const cereri = useMemo(() => {
    const momentDate = ultimaActualizare?.getTime() ?? 0;
    return (date ?? []).map((c) => {
      const s = suprascrieri[c.id];
      return s && s.la > momentDate ? s.cerere : c;
    });
  }, [date, ultimaActualizare, suprascrieri]);

  const eroare = eroareActiune ?? (eroarePolling ? extrageMesajEroare(eroarePolling) : null);

  useEffect(() => {
    void getJudete().then(setJudete).catch(() => {});
  }, []);

  const handleSchimbaNivel = async (id: number, nivelNou: NivelUrgenta) => {
    setMesaj(null);
    setEroareActiune(null);
    try {
      const actualizata = await schimbaNivelCerere(id, nivelNou);
      setSuprascrieri((prev) => ({ ...prev, [id]: { cerere: actualizata, la: Date.now() } }));
      setMesaj(`Nivelul cererii ${actualizata.codUrmarire} a fost schimbat în ${ETICHETE_NIVEL[nivelNou]}.`);
      void reincarca();
    } catch (err) {
      setEroareActiune(extrageMesajEroare(err));
    }
  };

  const handleConfirmaOficial = async (id: number) => {
    setMesaj(null);
    setEroareActiune(null);
    try {
      const actualizata = await actualizeazaVerificareCerere(id, 'CONFIRMATA_OFICIAL');
      setSuprascrieri((prev) => ({ ...prev, [id]: { cerere: actualizata, la: Date.now() } }));
      setMesaj(`Cererea ${actualizata.codUrmarire} a fost confirmată oficial.`);
      void reincarca();
    } catch (err) {
      setEroareActiune(extrageMesajEroare(err));
    }
  };

  const filtrateSiOrdonate = useMemo(() => {
    const q = cautare.trim().toLowerCase();
    const filtrate = q
      ? cereri.filter(
          (c) =>
            c.codUrmarire.toLowerCase().includes(q) ||
            c.descriere.toLowerCase().includes(q) ||
            c.adresa.toLowerCase().includes(q),
        )
      : cereri;

    return [...filtrate].sort((a, b) => {
      const dif = a[sortCheie] - b[sortCheie];
      return sortAsc ? dif : -dif;
    });
  }, [cereri, cautare, sortCheie, sortAsc]);

  const totalPagini = Math.max(1, Math.ceil(filtrateSiOrdonate.length / PE_PAGINA));
  const paginaCurenta = Math.min(pagina, totalPagini - 1);
  const randuri = useMemo(
    () => filtrateSiOrdonate.slice(paginaCurenta * PE_PAGINA, (paginaCurenta + 1) * PE_PAGINA),
    [filtrateSiOrdonate, paginaCurenta],
  );

  // Scurtături tastatură în coadă (Etapa 3): J = jos, K = sus, A = alocă cererea selectată.
  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      const target = e.target as HTMLElement | null;
      if (target && (target.tagName === 'INPUT' || target.tagName === 'SELECT' || target.tagName === 'TEXTAREA')) {
        return;
      }
      if (e.ctrlKey || e.metaKey || e.altKey || randuri.length === 0) return;
      const key = e.key.toLowerCase();
      if (key === 'j') {
        e.preventDefault();
        setIndexSelectat((i) => Math.min(randuri.length - 1, i + 1));
      } else if (key === 'k') {
        e.preventDefault();
        setIndexSelectat((i) => Math.max(0, i - 1));
      } else if (key === 'a') {
        const curent = randuri[Math.min(indexSelectat, randuri.length - 1)];
        if (curent && curent.status === 'NOUA') {
          e.preventDefault();
          navigate(`/coordonator/alocare/${curent.id}`);
        }
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [randuri, indexSelectat, navigate]);

  const toggleSort = (cheie: CheieSortare) => {
    if (sortCheie === cheie) {
      setSortAsc((v) => !v);
    } else {
      setSortCheie(cheie);
      setSortAsc(false);
    }
  };

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <div className="flex flex-wrap items-center gap-2">
            <h1 className="text-2xl font-bold text-slate-900">Coada de cereri</h1>
            <span
              className={`inline-flex items-center gap-1 rounded-full px-2.5 py-0.5 text-[11px] font-semibold ${
                sseConectat ? 'bg-emerald-100 text-emerald-900' : 'bg-slate-200 text-slate-700'
              }`}
            >
              <span className={`h-1.5 w-1.5 rounded-full ${sseConectat ? 'bg-emerald-600' : 'bg-slate-500'}`} />
              {sseConectat ? 'Live (SSE)' : 'Polling 10s'}
            </span>
          </div>
          <p className="text-xs text-slate-500">
            Ordonare dinamică după scor · Scurtături:{' '}
            <kbd className="rounded border border-slate-300 bg-white px-1 font-mono text-[10px]">J</kbd>/
            <kbd className="rounded border border-slate-300 bg-white px-1 font-mono text-[10px]">K</kbd> navigare,{' '}
            <kbd className="rounded border border-slate-300 bg-white px-1 font-mono text-[10px]">A</kbd> alocă.
          </p>
        </div>
        <button
          type="button"
          onClick={() => void reincarca()}
          className="rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
        >
          Reîmprospătează
        </button>
      </div>

      {/* Filtre */}
      <div className="grid gap-3 rounded-2xl border border-slate-200 bg-white p-4 shadow-sm sm:grid-cols-2 lg:grid-cols-4">
        <input
          type="search"
          value={cautare}
          onChange={(e) => {
            setCautare(e.target.value);
            setPagina(0);
          }}
          placeholder="Caută după cod, descriere sau adresă..."
          aria-label="Caută după cod, descriere sau adresă"
          className="rounded-xl border border-slate-300 px-3 py-2 text-sm"
        />
        <select
          value={judet}
          onChange={(e) => {
            setJudet(e.target.value);
            setPagina(0);
          }}
          aria-label="Filtru județ"
          className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
        >
          <option value="">Toate județele</option>
          {judete.map((j) => (
            <option key={j.id} value={j.cod}>
              {j.nume} ({j.cod})
            </option>
          ))}
        </select>
        <select
          value={nivel}
          onChange={(e) => {
            setNivel(e.target.value as NivelUrgenta | '');
            setPagina(0);
          }}
          aria-label="Filtru nivel de urgență"
          className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
        >
          <option value="">Toate nivelurile</option>
          <option value="CRITIC">Critic</option>
          <option value="RIDICAT">Ridicat</option>
          <option value="MEDIU">Mediu</option>
          <option value="SCAZUT">Scăzut</option>
        </select>
        <select
          value={status}
          onChange={(e) => {
            setStatus(e.target.value as StatusCerere);
            setPagina(0);
          }}
          aria-label="Filtru status"
          className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
        >
          <option value="NOUA">Status: Nouă</option>
          <option value="ALOCATA">Status: Alocată</option>
          <option value="IN_LIVRARE">Status: În livrare</option>
        </select>
      </div>

      {mesaj && (
        <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-800">
          {mesaj}
        </div>
      )}
      {eroare && (
        <Grivei ipostaza="calm" ton="calm" compact dimensiune="mic" titlu="Atenție la actualizarea cozii" mesaj={eroare} />
      )}

      <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white shadow-sm">
        <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
          <thead className="bg-slate-50 text-xs uppercase text-slate-500">
            <tr>
              <th className="px-4 py-3">
                <button type="button" onClick={() => toggleSort('scor')} className="font-semibold hover:text-slate-900">
                  Scor {sortCheie === 'scor' ? (sortAsc ? '↑' : '↓') : ''}
                </button>
              </th>
              <th className="px-4 py-3">Cerere & Descriere</th>
              <th className="px-4 py-3">Urgență / AI</th>
              <th className="px-4 py-3">
                <button
                  type="button"
                  onClick={() => toggleSort('nrPersoane')}
                  className="font-semibold hover:text-slate-900"
                >
                  Persoane {sortCheie === 'nrPersoane' ? (sortAsc ? '↑' : '↓') : ''}
                </button>
              </th>
              <th className="px-4 py-3">
                <button
                  type="button"
                  onClick={() => toggleSort('minuteAsteptare')}
                  className="font-semibold hover:text-slate-900"
                >
                  Așteptare {sortCheie === 'minuteAsteptare' ? (sortAsc ? '↑' : '↓') : ''}
                </button>
              </th>
              <th className="px-4 py-3 text-right">Acțiuni</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {incarca ? (
              <tr>
                <td colSpan={6} className="px-4 py-6">
                  <Grivei
                    ipostaza="alearga"
                    ton="jucaus"
                    titlu="Se încarcă coada de prioritate"
                    mesaj="Grivei ordonează cererile active după scorul de urgență și timpul de așteptare..."
                  />
                </td>
              </tr>
            ) : randuri.length === 0 ? (
              <tr>
                <td colSpan={6} className="px-4 py-6">
                  <Grivei
                    ipostaza="multumit"
                    ton="jucaus"
                    titlu="Nicio cerere pentru filtrele curente"
                    mesaj="Nu există solicitări active care să corespundă criteriilor selectate."
                  />
                </td>
              </tr>
            ) : (
              randuri.map((c, idx) => {
                const esteSelectat = idx === Math.min(indexSelectat, randuri.length - 1);
                const arataExplicatie = explicatieDeschisaId === c.id;
                return (
                <tr
                  key={c.id}
                  onClick={() => setIndexSelectat(idx)}
                  className={`${c.nivelUrgenta === 'CRITIC' ? 'bg-red-50/60' : 'hover:bg-slate-50'} ${
                    esteSelectat ? 'ring-2 ring-inset ring-orange-400' : ''
                  }`}
                >
                  <td className="px-4 py-3.5 align-top">
                    <div className="text-lg font-extrabold text-slate-900">{c.scor.toFixed(1)}</div>
                    <div className="text-xs font-semibold text-slate-500">{c.judetCod}</div>
                    {c.descompunereScor && (
                      <button
                        type="button"
                        onClick={(e) => {
                          e.stopPropagation();
                          setExplicatieDeschisaId(arataExplicatie ? null : c.id);
                        }}
                        className="mt-1 text-[11px] font-semibold text-orange-700 underline hover:text-orange-900"
                      >
                        {arataExplicatie ? 'Ascunde' : idx === 0 && paginaCurenta === 0 ? 'De ce pe locul 1?' : 'De ce acest scor?'}
                      </button>
                    )}
                  </td>
                  <td className="max-w-md px-4 py-3.5 align-top">
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="font-mono text-xs font-bold text-slate-900">{c.codUrmarire}</span>
                      <BadgeStatusCerere status={c.status} />
                      {c.stareVerificare && (
                        <span
                          className={`rounded-full border px-2 py-0.5 text-[11px] font-semibold ${
                            CLASE_VERIFICARE[c.stareVerificare]
                          }`}
                        >
                          {ETICHETE_VERIFICARE[c.stareVerificare]}
                        </span>
                      )}
                      {c.incidentNume && (
                        <Link
                          to="/coordonator/harta"
                          className="rounded-full bg-orange-100 px-2 py-0.5 text-[11px] font-semibold text-orange-900 hover:underline"
                        >
                          Incident: {c.incidentNume}
                        </Link>
                      )}
                      {c.grupDuplicatId && (
                        <Link
                          to="/coordonator/duplicate"
                          className="rounded-full bg-amber-100 px-2 py-0.5 text-[11px] font-semibold text-amber-800 hover:underline"
                        >
                          Posibil duplicat
                        </Link>
                      )}
                    </div>
                    <p className="mt-1 text-sm text-slate-800">{c.descriere}</p>
                    {c.traducereRo && (
                      <div className="mt-1.5 rounded-lg border border-sky-200 bg-sky-50 px-2.5 py-1.5 text-xs text-sky-950">
                        <span className="mr-1.5 rounded bg-sky-200 px-1.5 py-0.5 font-mono text-[10px] font-bold text-sky-900">
                          Traducere {c.limbaDetectata ?? 'AUTO'} → RO
                        </span>
                        {c.traducereRo}
                      </div>
                    )}
                    <p className="mt-1 text-xs text-slate-500">{c.adresa}</p>
                    {c.raportatPentruAltcineva && (
                      <p className="mt-1 rounded-lg bg-orange-50 px-2 py-1 text-[11px] text-orange-950">
                        <strong>Raportor:</strong> {c.raportorNume} ({c.raportorContact})
                        {c.beneficiarNume ? ` • Beneficiar: ${c.beneficiarNume}` : ''}
                      </p>
                    )}
                    {c.resurse && c.resurse.length > 0 && (
                      <div className="mt-1.5 flex flex-wrap gap-1">
                        {c.resurse.map((r) => (
                          <span
                            key={r.resursaId}
                            className="rounded-md bg-slate-100 px-2 py-0.5 text-[11px] text-slate-700"
                          >
                            {r.nume}: {r.cantitate} {r.unitateMasura}
                          </span>
                        ))}
                      </div>
                    )}
                    {arataExplicatie && c.descompunereScor && (
                      <div className="mt-2 rounded-xl border border-orange-200 bg-orange-50/80 p-2.5 text-xs">
                        <Grivei
                          ipostaza="atent"
                          ton="calm"
                          compact
                          dimensiune="mic"
                          titlu={`Descompunere scor (${c.descompunereScor.strategie})`}
                          mesaj={c.descompunereScor.explicatieGrivei}
                        />
                        <div className="mt-2 flex flex-wrap gap-1.5 text-[11px] font-semibold text-slate-800">
                          <span className="rounded bg-white px-2 py-0.5">
                            Urgență: +{c.descompunereScor.puncteUrgenta}
                          </span>
                          <span className="rounded bg-white px-2 py-0.5">
                            Persoane: +{c.descompunereScor.punctePersoane}
                          </span>
                          <span className="rounded bg-white px-2 py-0.5">
                            Vulnerabili/răniți: +{c.descompunereScor.puncteVulnerabili}
                          </span>
                          <span className="rounded bg-white px-2 py-0.5">
                            Așteptare: +{c.descompunereScor.puncteAsteptare}
                          </span>
                          {c.descompunereScor.ajustareStrategie > 0 && (
                            <span className="rounded bg-orange-200 px-2 py-0.5 text-orange-950">
                              Strategie: +{c.descompunereScor.ajustareStrategie}
                            </span>
                          )}
                        </div>
                      </div>
                    )}
                  </td>
                  <td className="px-4 py-3.5 align-top">
                    <div className="flex flex-col items-start gap-1.5">
                      <BadgeUrgenta nivel={c.nivelUrgenta} />
                      <select
                        aria-label={`Schimbă nivelul cererii ${c.codUrmarire}`}
                        value={c.nivelUrgenta}
                        onChange={(e) => void handleSchimbaNivel(c.id, e.target.value as NivelUrgenta)}
                        className="rounded-lg border border-slate-300 bg-white px-2 py-1 text-xs"
                      >
                        <option value="CRITIC">Critic</option>
                        <option value="RIDICAT">Ridicat</option>
                        <option value="MEDIU">Mediu</option>
                        <option value="SCAZUT">Scăzut</option>
                      </select>
                      {c.nivelSugeratMl && (
                        <>
                          <BadgeSugestieAi nivel={c.nivelSugeratMl} incredere={c.increderePrognozaMl} />
                          {c.cuvinteCheieMl && (
                            <div className="flex max-w-[200px] flex-wrap gap-1">
                              {c.cuvinteCheieMl.split(',').map((cuv) => (
                                <span
                                  key={cuv}
                                  className="rounded bg-purple-50 px-1.5 py-0.5 text-[10px] text-purple-700"
                                >
                                  {cuv.trim()}
                                </span>
                              ))}
                            </div>
                          )}
                          <ButonFeedbackAi tipSugestie="URGENTA" entitateId={c.id} />
                        </>
                      )}
                    </div>
                  </td>
                  <td className="px-4 py-3.5 align-top text-xs">
                    <div className="font-semibold text-slate-900">{c.nrPersoane} pers.</div>
                    {c.areVulnerabili && <div className="text-amber-700">• Vulnerabili</div>}
                    {c.areRaniti && <div className="font-semibold text-red-700">• Răniți (PRIM AJUTOR)</div>}
                  </td>
                  <td className="px-4 py-3.5 align-top text-xs text-slate-700">
                    <div>{formateazaMinute(c.minuteAsteptare)}</div>
                    {c.timpEstimatMinute !== null && (
                      <div className="mt-1 text-[11px] text-purple-700">
                        Sugestie AI · timp estimat: {formateazaMinute(c.timpEstimatMinute)}
                      </div>
                    )}
                  </td>
                  <td className="px-4 py-3.5 text-right align-top">
                    <div className="flex flex-col items-end gap-1.5">
                      {c.status === 'NOUA' ? (
                        <Link
                          to={`/coordonator/alocare/${c.id}`}
                          className="inline-block rounded-xl bg-orange-700 px-3.5 py-2 text-xs font-semibold text-white hover:bg-orange-800"
                        >
                          Alocă
                        </Link>
                      ) : (
                        <span className="text-xs text-slate-400">În curs</span>
                      )}
                      {c.stareVerificare !== 'CONFIRMATA_OFICIAL' && (
                        <button
                          type="button"
                          onClick={() => void handleConfirmaOficial(c.id)}
                          className="rounded-lg border border-emerald-300 bg-emerald-50 px-2.5 py-1 text-[11px] font-semibold text-emerald-900 hover:bg-emerald-100"
                        >
                          Confirmă oficial
                        </button>
                      )}
                    </div>
                  </td>
                </tr>
                );
              })
            )}
          </tbody>
        </table>
      </div>

      <Paginare
        pagina={paginaCurenta}
        totalPagini={totalPagini}
        totalElemente={filtrateSiOrdonate.length}
        onSchimba={setPagina}
      />
    </div>
  );
}
