import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  getMisiunileMele,
  getProfilVoluntar,
  getSfaturiVoluntarMisiune,
  schimbaDisponibilitate,
} from '../api/endpoints';
import { esteEroareDeRetea, extrageMesajEroare } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { BadgeStatusMisiune, BadgeUrgenta } from '../components/Badge';
import { Grivei } from '../components/Grivei';
import { NotitePanel } from '../components/NotitePanel';
import {
  citesteMisiuniCache,
  citesteProfilCache,
  salveazaMisiuniCache,
  salveazaProfilCache,
} from '../offline/db';
import type { RaportSincronizare } from '../offline/sincronizare';
import { useOfflineSync } from '../offline/useOfflineSync';
import type { CartonasSfatDto, MisiuneDto, TipActiuneOffline, UtilizatorDto } from '../types/api';
import { formateazaData } from '../utils/format';

interface MisiuneAfisata extends MisiuneDto {
  /** Pornire pusă în coadă, încă nesincronizată. */
  pornirePendinta: boolean;
  /** Finalizare pusă în coadă: codul nu a fost încă verificat de server. */
  finalizarePendinta: boolean;
}

export function VoluntarPage() {
  const { utilizator, sesiuneExpirata } = useAuth();
  const utilizatorId = utilizator?.id ?? 0;

  const [misiuni, setMisiuni] = useState<MisiuneDto[]>([]);
  const [profil, setProfil] = useState<UtilizatorDto | null>(null);
  const [ultimaActualizareCache, setUltimaActualizareCache] = useState<string | null>(null);

  const [coduri, setCoduri] = useState<Record<number, string>>({});
  const [sfaturiMisiune, setSfaturiMisiune] = useState<Record<number, CartonasSfatDto[]>>({});
  const [incarca, setIncarca] = useState(true);
  const [actiuneInCurs, setActiuneInCurs] = useState<number | null>(null);
  const [schimbaDispInCurs, setSchimbaDispInCurs] = useState(false);
  const [eroare, setEroare] = useState<string | null>(null);
  const [mesaj, setMesaj] = useState<string | null>(null);

  const incarcaDinCache = useCallback(async () => {
    const [cacheMisiuni, cacheProfil] = await Promise.all([
      citesteMisiuniCache(utilizatorId),
      citesteProfilCache(utilizatorId),
    ]);
    if (cacheMisiuni) {
      setMisiuni(cacheMisiuni.misiuni);
      setUltimaActualizareCache(cacheMisiuni.actualizatLa);
    }
    if (cacheProfil) setProfil(cacheProfil);
  }, [utilizatorId]);

  // Referința stabilă către „marchează offline” vine din hook; o folosim prin parametru
  // ca incarcaDate să nu depindă de obiectul întreg returnat de useOfflineSync.
  const incarcaDate = useCallback(
    async (laEroareRetea?: () => void) => {
      if (!utilizatorId) return;
      try {
        if (!navigator.onLine || sesiuneExpirata) {
          await incarcaDinCache();
          return;
        }
        const [listaMisiuni, profilNou] = await Promise.all([getMisiunileMele(), getProfilVoluntar()]);
        setMisiuni(listaMisiuni);
        setProfil(profilNou);
        setUltimaActualizareCache(new Date().toISOString());
        await Promise.all([
          salveazaMisiuniCache(utilizatorId, listaMisiuni),
          salveazaProfilCache(utilizatorId, profilNou),
        ]);
        setEroare(null);
      } catch (err) {
        if (esteEroareDeRetea(err)) {
          laEroareRetea?.();
          await incarcaDinCache().catch(() => undefined);
        } else {
          setEroare(extrageMesajEroare(err));
        }
      } finally {
        setIncarca(false);
      }
    },
    [utilizatorId, sesiuneExpirata, incarcaDinCache],
  );

  // După o sincronizare: aplicăm imediat misiunile întoarse de server, apoi reîncărcăm lista.
  const laSincronizare = useCallback(
    async (raport: RaportSincronizare) => {
      const actualizate = new Map<number, MisiuneDto>();
      for (const r of raport.rezultate) {
        if (r.misiune) actualizate.set(r.misiune.id, r.misiune);
      }
      if (actualizate.size > 0) {
        setMisiuni((prev) => prev.map((m) => actualizate.get(m.id) ?? m));
      }
      await incarcaDate();
    },
    [incarcaDate],
  );

  const sync = useOfflineSync(utilizatorId, laSincronizare);
  const { marcheazaOffline } = sync;

  useEffect(() => {
    void incarcaDate(marcheazaOffline);
  }, [incarcaDate, marcheazaOffline]);

  // Aplicăm vizual acțiunile din coadă peste misiunile din cache
  const misiuniAfisate = useMemo<MisiuneAfisata[]>(() => {
    return misiuni.map((m) => {
      const actiuni = sync.coada.filter((a) => a.misiuneId === m.id);
      const pornirePendinta = m.status === 'ACTIVA' && actiuni.some((a) => a.tip === 'PORNIRE');
      const finalizarePendinta =
        (m.status === 'IN_LIVRARE' || pornirePendinta) && actiuni.some((a) => a.tip === 'FINALIZARE');
      return {
        ...m,
        status: pornirePendinta ? 'IN_LIVRARE' : m.status,
        pornirePendinta,
        finalizarePendinta,
      };
    });
  }, [misiuni, sync.coada]);

  const actiuniPeMisiune = useMemo(() => {
    const map: Record<number, number> = {};
    for (const a of sync.coada) {
      map[a.misiuneId] = (map[a.misiuneId] ?? 0) + 1;
    }
    return map;
  }, [sync.coada]);

  const handleDisponibilitate = async () => {
    if (!profil) return;
    if (!sync.online || sesiuneExpirata) {
      setEroare('Schimbarea disponibilității necesită conexiune la internet.');
      return;
    }
    setSchimbaDispInCurs(true);
    setEroare(null);
    setMesaj(null);
    try {
      const actualizat = await schimbaDisponibilitate(!profil.disponibil);
      setProfil(actualizat);
      await salveazaProfilCache(utilizatorId, actualizat);
      setMesaj(actualizat.disponibil ? 'Ești acum disponibil pentru misiuni noi.' : 'Te-ai marcat indisponibil.');
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    } finally {
      setSchimbaDispInCurs(false);
    }
  };

  /**
   * Orice pornire/finalizare (online sau offline) intră întâi în coada locală cu un UUID și
   * se trimite prin endpointul idempotent de sincronizare. Acțiunea iese din coadă doar după
   * ce serverul a răspuns pentru ea, deci o pierdere de semnal la mijloc nu o pierde.
   */
  const executaActiune = async (tip: TipActiuneOffline, misiuneId: number, cod?: string) => {
    setActiuneInCurs(misiuneId);
    setEroare(null);
    setMesaj(null);
    const eticheta = tip === 'PORNIRE' ? 'Pornirea' : 'Finalizarea';
    try {
      const { rezultat } = await sync.inregistreazaActiune(tip, misiuneId, cod);
      if (tip === 'FINALIZARE') {
        setCoduri((prev) => ({ ...prev, [misiuneId]: '' }));
      }
      if (!rezultat && navigator.onLine) {
        setMesaj(
          `${eticheta} misiunii #${misiuneId} a rămas în coada locală (serverul nu a confirmat-o încă) și se retrimite automat.`,
        );
      } else if (!rezultat) {
        setMesaj(
          tip === 'PORNIRE'
            ? `Pornirea misiunii #${misiuneId} a fost salvată pe dispozitiv și se va sincroniza la reconectare.`
            : `Finalizarea misiunii #${misiuneId} a fost salvată pe dispozitiv; codul va fi verificat la reconectare.`,
        );
      } else if (rezultat.succes) {
        setMesaj(
          tip === 'PORNIRE'
            ? `Misiunea #${misiuneId} este acum ÎN LIVRARE.`
            : `Misiunea #${misiuneId} a fost finalizată și confirmată!`,
        );
      } else {
        setEroare(`${eticheta} misiunii #${misiuneId} a fost respinsă: ${rezultat.mesaj}`);
      }
    } catch (err) {
      setEroare(extrageMesajEroare(err, 'Acțiunea nu a putut fi salvată pe dispozitiv.'));
    } finally {
      setActiuneInCurs(null);
    }
  };

  const handleFinalizeaza = (misiuneId: number) => {
    const cod = (coduri[misiuneId] ?? '').trim();
    if (!/^\d{6}$/.test(cod)) {
      setEroare('Codul de confirmare trebuie să conțină exact 6 cifre.');
      return;
    }
    void executaActiune('FINALIZARE', misiuneId, cod);
  };

  return (
    <div className="mx-auto max-w-3xl space-y-5">
      {/* Bară de stare Online / Offline & Disponibilitate */}
      <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm sm:p-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h1 className="text-xl font-bold text-slate-900 sm:text-2xl">Misiunile mele</h1>
            <div className="mt-1 flex flex-wrap items-center gap-2 text-xs">
              <span
                className={`inline-flex items-center gap-1.5 rounded-full px-2.5 py-0.5 font-semibold ${
                  sync.online ? 'bg-emerald-100 text-emerald-800' : 'bg-amber-100 text-amber-900'
                }`}
              >
                <span className={`h-2 w-2 rounded-full ${sync.online ? 'bg-emerald-600' : 'bg-amber-600'}`} aria-hidden="true" />
                {sync.online ? 'Online' : 'Mod offline'}
              </span>

              <span className="rounded-full bg-slate-100 px-2.5 py-0.5 font-medium text-slate-700">
                Acțiuni în așteptare: <strong>{sync.coada.length}</strong>
              </span>

              {ultimaActualizareCache && (
                <span className="text-slate-400">Cache: {formateazaData(ultimaActualizareCache)}</span>
              )}
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            {sync.coada.length > 0 && sync.online && !sesiuneExpirata && (
              <button
                type="button"
                disabled={sync.sincronizeazaInCurs}
                onClick={() => void sync.sincronizeaza()}
                className="rounded-xl bg-indigo-600 px-3.5 py-2 text-xs font-semibold text-white hover:bg-indigo-700 disabled:opacity-50"
              >
                {sync.sincronizeazaInCurs ? 'Se sincronizează...' : `Sincronizează (${sync.coada.length})`}
              </button>
            )}

            {profil && (
              <button
                type="button"
                disabled={schimbaDispInCurs}
                onClick={() => void handleDisponibilitate()}
                className={`rounded-xl border px-3.5 py-2 text-xs font-semibold transition ${
                  profil.disponibil
                    ? 'border-emerald-300 bg-emerald-50 text-emerald-800 hover:bg-emerald-100'
                    : 'border-slate-300 bg-slate-100 text-slate-700 hover:bg-slate-200'
                }`}
              >
                {profil.disponibil ? 'Disponibil: DA' : 'Disponibil: NU'}
              </button>
            )}
          </div>
        </div>
      </div>

      {sesiuneExpirata && (
        <div role="status" className="rounded-xl border border-amber-300 bg-amber-50 px-4 py-3 text-xs text-amber-900">
          Sesiunea ta a expirat. Poți continua să lucrezi offline: acțiunile rămân pe dispozitiv. Când revine conexiunea
          vei fi rugat să te autentifici din nou, apoi acțiunile se trimit automat.
        </div>
      )}

      {!sync.online && (
        <div className="rounded-xl border border-amber-300 bg-amber-50 px-4 py-3 text-xs text-amber-900">
          Lucrezi <strong>offline</strong>. Lista misiunilor este afișată din cache-ul local (IndexedDB). Poți porni sau
          finaliza misiuni, iar acțiunile se vor trimite automat în ordine când revine conexiunea.
        </div>
      )}

      {mesaj && (
        <div role="status" className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-800">
          {mesaj}
        </div>
      )}
      {eroare && (
        <div role="alert">
          <Grivei ipostaza="calm" ton="calm" compact dimensiune="mic" titlu="Atenție" mesaj={eroare} />
        </div>
      )}
      {sync.eroareSync && (
        <div role="alert" className="rounded-xl border border-amber-300 bg-amber-50 px-4 py-3 text-sm text-amber-900">
          {sync.eroareSync}
        </div>
      )}

      {sync.rezultate.length > 0 && (
        <section
          aria-labelledby="titlu-rezultate-sync"
          className="rounded-2xl border border-indigo-200 bg-indigo-50/70 p-4"
        >
          <div className="flex items-center justify-between">
            <h2 id="titlu-rezultate-sync" className="text-sm font-bold text-indigo-950">
              Rezultatele ultimelor sincronizări
            </h2>
            <button
              type="button"
              onClick={() => void sync.inchideRezultate()}
              className="text-xs text-indigo-700 hover:underline"
            >
              Șterge lista
            </button>
          </div>
          <ul className="mt-2 max-h-64 space-y-1.5 overflow-y-auto text-xs">
            {sync.rezultate.map((r) => (
              <li
                key={r.id}
                className={`rounded-lg px-3 py-2 ${
                  r.succes ? 'bg-emerald-100 text-emerald-900' : 'bg-red-100 text-red-900'
                }`}
              >
                <div className="flex flex-wrap items-center gap-1.5">
                  <strong>
                    {r.tip === 'PORNIRE' ? 'Pornire' : 'Finalizare'} misiune #{r.misiuneId}:
                  </strong>
                  <span>{r.succes ? 'reușită' : 'eșuată'}</span>
                  {r.duplicat && (
                    <span
                      title="Serverul primise deja această acțiune; nu a fost aplicată a doua oară."
                      className="rounded-full bg-white/70 px-2 py-0.5 text-[10px] font-semibold text-slate-700"
                    >
                      duplicat — deja procesată
                    </span>
                  )}
                  <span className="ml-auto text-[10px] opacity-70">{formateazaData(r.primitLa)}</span>
                </div>
                {r.mesaj && <div className="mt-0.5">{r.mesaj}</div>}
              </li>
            ))}
          </ul>
        </section>
      )}

      {incarca ? (
        <Grivei
          ipostaza="alearga"
          ton="calm"
          titlu="Se încarcă misiunile tale"
          mesaj="Verificăm misiunile alocate de coordonator și starea cozii locale..."
        />
      ) : misiuniAfisate.length === 0 ? (
        <Grivei
          ipostaza="multumit"
          ton="calm"
          titlu="Nu ai nicio misiune alocată în acest moment"
          mesaj="Grivei e atent la dispecerat. Rămâi marcat disponibil pentru a primi următoarea intervenție din județ."
        />
      ) : (
        <div className="space-y-4">
          {misiuniAfisate.map((m) => {
            const inAsteptare = actiuniPeMisiune[m.id] ?? 0;
            return (
              <div
                key={m.id}
                className={`rounded-2xl border bg-white p-5 shadow-sm ${
                  m.blocata
                    ? 'border-red-300 bg-red-50/30'
                    : m.status === 'FINALIZATA'
                      ? 'border-slate-200 opacity-80'
                      : 'border-slate-200'
                }`}
              >
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="font-mono text-sm font-bold text-slate-900">
                      Misiune #{m.id} • {m.codUrmarire}
                    </span>
                    <BadgeUrgenta nivel={m.nivelUrgenta} />
                    {m.finalizarePendinta ? (
                      <span className="inline-flex items-center rounded-full border border-amber-300 bg-amber-50 px-2.5 py-0.5 text-xs font-semibold text-amber-900">
                        Finalizare în așteptarea verificării
                      </span>
                    ) : (
                      <BadgeStatusMisiune status={m.status} blocata={m.blocata} />
                    )}
                    {inAsteptare > 0 && (
                      <span className="rounded-full bg-amber-100 px-2 py-0.5 text-[11px] font-semibold text-amber-800">
                        În așteptare sincronizare ({inAsteptare})
                      </span>
                    )}
                  </div>
                  <span className="text-xs text-slate-400">{formateazaData(m.dataStart)}</span>
                </div>

                <p className="mt-2 text-sm text-slate-800">{m.descriere}</p>

                <div className="mt-3 grid gap-2 rounded-xl bg-slate-50 p-3 text-xs sm:grid-cols-2">
                  <div>
                    <div className="font-semibold text-slate-500">
                      {m.ridicari && m.ridicari.length > 1
                        ? `Ridicări în ordine (${m.ridicari.length} adăposturi — Plan B)`
                        : 'Ridicare resurse (adăpost)'}
                    </div>
                    {m.ridicari && m.ridicari.length > 1 ? (
                      <ol className="mt-1 space-y-1.5">
                        {m.ridicari.map((r) => (
                          <li key={r.ordine} className="rounded-lg bg-white p-2 ring-1 ring-slate-200">
                            <div className="font-bold text-slate-900">
                              {r.ordine}. {r.adapostNume} {r.judetCod ? `(${r.judetCod})` : ''}
                            </div>
                            <div className="text-slate-600">{r.adapostAdresa}</div>
                            <div className="mt-1 flex flex-wrap gap-1">
                              {r.resurse.map((res) => (
                                <span
                                  key={res.resursaId}
                                  className="rounded bg-slate-100 px-1.5 py-0.5 text-[11px] font-semibold text-slate-800"
                                >
                                  {res.nume}: {res.cantitate} {res.unitateMasura}
                                </span>
                              ))}
                            </div>
                          </li>
                        ))}
                      </ol>
                    ) : (
                      <>
                        <div className="mt-0.5 font-bold text-slate-900">{m.adapostNume}</div>
                        <div className="text-slate-600">{m.adapostAdresa}</div>
                      </>
                    )}
                  </div>
                  <div>
                    <div className="font-semibold text-slate-500">Destinație livrare</div>
                    <div className="mt-0.5 font-bold text-slate-900">{m.adresa}</div>
                    <div className="text-slate-600">
                      {m.nrPersoane} pers.
                      {m.areVulnerabili ? ' • vulnerabili' : ''}
                      {m.areRaniti ? ' • RĂNIȚI' : ''}
                    </div>
                  </div>
                </div>

                {m.raportatPentruAltcineva && (
                  <div className="mt-2.5 rounded-xl border border-orange-200 bg-orange-50/70 px-3 py-2 text-xs text-slate-800">
                    <span className="font-bold text-orange-900">Raportată pentru altcineva:</span>{' '}
                    <span>
                      Raportor: <strong>{m.raportorNume}</strong> ({m.raportorContact})
                    </span>
                    {m.beneficiarNume && (
                      <span>
                        {' '}
                        • Beneficiar: <strong>{m.beneficiarNume}</strong>
                      </span>
                    )}
                  </div>
                )}

                {m.resurse && m.resurse.length > 0 && (
                  <div className="mt-3 flex flex-wrap gap-1.5">
                    {m.resurse.map((r) => (
                      <span
                        key={r.resursaId}
                        className="rounded-lg bg-slate-100 px-2.5 py-1 text-xs font-medium text-slate-800"
                      >
                        {r.nume}: <strong>{r.cantitate}</strong> {r.unitateMasura}
                      </span>
                    ))}
                  </div>
                )}

                {m.blocata ? (
                  <div className="mt-4 rounded-xl border border-red-200 bg-red-50 p-3 text-xs font-medium text-red-800">
                    Misiunea a fost blocată după 5 coduri greșite. Contactează coordonatorul pentru deblocare sau finalizare manuală.
                  </div>
                ) : m.finalizarePendinta ? (
                  <div className="mt-4 rounded-xl border border-amber-300 bg-amber-50 p-3 text-xs font-medium text-amber-900">
                    Finalizare în așteptarea verificării: codul introdus va fi verificat de server la sincronizare.
                    Misiunea apare ca finalizată doar după confirmarea serverului.
                  </div>
                ) : m.status === 'ACTIVA' ? (
                  <div className="mt-4 space-y-3">
                    {sync.online && !sesiuneExpirata && (
                      <div className="rounded-xl border border-amber-200 bg-amber-50/70 p-3 text-xs">
                        <div className="flex items-center justify-between gap-2">
                          <span className="font-bold text-amber-950">Siguranță pe teren (înainte de pornire)</span>
                          {!sfaturiMisiune[m.id] && (
                            <button
                              type="button"
                              onClick={() =>
                                void getSfaturiVoluntarMisiune(m.id)
                                  .then((lista) => setSfaturiMisiune((prev) => ({ ...prev, [m.id]: lista })))
                                  .catch(() => {})
                              }
                              className="font-semibold text-amber-900 underline hover:text-amber-700"
                            >
                              Vezi sfaturile oficiale
                            </button>
                          )}
                        </div>
                        {sfaturiMisiune[m.id] && (
                          <ul className="mt-2 space-y-1.5">
                            {sfaturiMisiune[m.id].map((sf) => (
                              <li key={sf.cod} className="rounded-lg bg-white p-2 text-slate-700 ring-1 ring-amber-200">
                                <div className="font-bold text-slate-900">{sf.titlu}</div>
                                <p className="mt-0.5">{sf.continut}</p>
                                <div className="mt-1 text-[10px] text-slate-400">{sf.sursaOficiala}</div>
                              </li>
                            ))}
                          </ul>
                        )}
                      </div>
                    )}
                    <button
                      type="button"
                      disabled={actiuneInCurs === m.id}
                      onClick={() => void executaActiune('PORNIRE', m.id)}
                      className="w-full rounded-xl bg-indigo-600 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-50 sm:w-auto sm:px-6"
                    >
                      {actiuneInCurs === m.id ? 'Se procesează...' : 'Pornește livrarea'}
                    </button>
                  </div>
                ) : m.status === 'IN_LIVRARE' ? (
                  <div className="mt-4 rounded-xl border border-slate-200 bg-slate-50 p-3.5">
                    <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
                      <span className="font-semibold text-slate-800">
                        Confirmă livrarea cu codul de 6 cifre de la cetățean
                      </span>
                      <span className="text-slate-500">
                        {m.pornirePendinta ? 'Pornire în așteptarea sincronizării • ' : ''}
                        Încercări rămase: {m.incercariRamase}
                      </span>
                    </div>
                    <div className="mt-2.5 flex flex-col gap-2 sm:flex-row">
                      <label htmlFor={`cod-misiune-${m.id}`} className="sr-only">
                        Cod de confirmare pentru misiunea #{m.id}
                      </label>
                      <input
                        id={`cod-misiune-${m.id}`}
                        type="text"
                        inputMode="numeric"
                        autoComplete="off"
                        maxLength={6}
                        value={coduri[m.id] ?? ''}
                        onChange={(e) =>
                          setCoduri((prev) => ({
                            ...prev,
                            [m.id]: e.target.value.replace(/\D/g, '').slice(0, 6),
                          }))
                        }
                        placeholder="Cod 6 cifre (ex. 123456)"
                        className="flex-1 rounded-xl border border-slate-300 bg-white px-3.5 py-2 font-mono text-base tracking-widest"
                      />
                      <button
                        type="button"
                        disabled={actiuneInCurs === m.id}
                        onClick={() => handleFinalizeaza(m.id)}
                        className="rounded-xl bg-emerald-700 px-5 py-2 text-sm font-semibold text-white hover:bg-emerald-800 disabled:opacity-50"
                      >
                        {actiuneInCurs === m.id ? 'Se verifică...' : 'Finalizează misiunea'}
                      </button>
                    </div>
                  </div>
                ) : m.status === 'FINALIZATA' ? (
                  <div className="mt-3 text-xs text-emerald-700">
                    Finalizată la {formateazaData(m.dataFinalizare)}
                  </div>
                ) : (
                  <div className="mt-3 text-xs text-slate-500">Misiune anulată.</div>
                )}
                {m.status !== 'ANULATA' && sync.online && !sesiuneExpirata && (
                  <div className="mt-3">
                    <NotitePanel misiuneId={m.id} titlu="Notițe cu coordonatorul" />
                  </div>
                )}
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}
