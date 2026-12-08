import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  finalizeazaMisiune,
  getMisiunileMele,
  getProfilVoluntar,
  pornesteMisiune,
  schimbaDisponibilitate,
  sincronizeazaOffline,
} from '../api/endpoints';
import { esteEroareDeRetea, extrageMesajEroare } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { BadgeStatusMisiune, BadgeUrgenta } from '../components/Badge';
import {
  adaugaActiuneOffline,
  citesteCoadaOffline,
  citesteMisiuniCache,
  citesteProfilCache,
  salveazaMisiuniCache,
  salveazaProfilCache,
  stergeActiuniOffline,
  type ActiuneInCoada,
} from '../offline/db';
import type { MisiuneDto, RezultatActiuneOfflineDto, UtilizatorDto } from '../types/api';
import { formateazaData } from '../utils/format';

export function VoluntarPage() {
  const { utilizator } = useAuth();
  const utilizatorId = utilizator?.id ?? 0;

  const [online, setOnline] = useState<boolean>(navigator.onLine);
  const [misiuni, setMisiuni] = useState<MisiuneDto[]>([]);
  const [profil, setProfil] = useState<UtilizatorDto | null>(null);
  const [coadaOffline, setCoadaOffline] = useState<ActiuneInCoada[]>([]);
  const [ultimaActualizareCache, setUltimaActualizareCache] = useState<string | null>(null);

  const [coduri, setCoduri] = useState<Record<number, string>>({});
  const [incarca, setIncarca] = useState(true);
  const [sincronizeazaInCurs, setSincronizeazaInCurs] = useState(false);
  const [actiuneInCurs, setActiuneInCurs] = useState<number | null>(null);
  const [schimbaDispInCurs, setSchimbaDispInCurs] = useState(false);
  const [eroare, setEroare] = useState<string | null>(null);
  const [mesaj, setMesaj] = useState<string | null>(null);
  const [rezultateSync, setRezultateSync] = useState<RezultatActiuneOfflineDto[]>([]);
  const syncInCursRef = useRef(false);

  const reincarcaCoadaLocala = useCallback(async () => {
    if (!utilizatorId) return [];
    const lista = await citesteCoadaOffline(utilizatorId);
    setCoadaOffline(lista);
    return lista;
  }, [utilizatorId]);

  const incarcaDate = useCallback(async () => {
    if (!utilizatorId) return;
    await reincarcaCoadaLocala();

    if (!navigator.onLine) {
      const [cacheMisiuni, cacheProfil] = await Promise.all([
        citesteMisiuniCache(utilizatorId),
        citesteProfilCache(utilizatorId),
      ]);
      if (cacheMisiuni) {
        setMisiuni(cacheMisiuni.misiuni);
        setUltimaActualizareCache(cacheMisiuni.actualizatLa);
      }
      if (cacheProfil) setProfil(cacheProfil);
      setIncarca(false);
      return;
    }

    try {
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
        setOnline(false);
        const [cacheMisiuni, cacheProfil] = await Promise.all([
          citesteMisiuniCache(utilizatorId),
          citesteProfilCache(utilizatorId),
        ]);
        if (cacheMisiuni) {
          setMisiuni(cacheMisiuni.misiuni);
          setUltimaActualizareCache(cacheMisiuni.actualizatLa);
        }
        if (cacheProfil) setProfil(cacheProfil);
      } else {
        setEroare(extrageMesajEroare(err));
      }
    } finally {
      setIncarca(false);
    }
  }, [utilizatorId, reincarcaCoadaLocala]);

  const ruleazaSincronizare = useCallback(async () => {
    if (!utilizatorId || !navigator.onLine || syncInCursRef.current) return;
    const inAsteptare = await citesteCoadaOffline(utilizatorId);
    if (inAsteptare.length === 0) return;

    syncInCursRef.current = true;
    setSincronizeazaInCurs(true);
    setEroare(null);
    try {
      const rezultate = await sincronizeazaOffline(
        inAsteptare.map((a) => ({
          id: a.id,
          tip: a.tip,
          misiuneId: a.misiuneId,
          codConfirmare: a.codConfirmare,
          moment: a.moment,
        })),
      );
      await stergeActiuniOffline(inAsteptare.map((a) => a.id));
      setRezultateSync(rezultate);
      await incarcaDate();
    } catch (err) {
      if (esteEroareDeRetea(err)) {
        setOnline(false);
      } else {
        setEroare(extrageMesajEroare(err, 'Eroare la sincronizarea acțiunilor offline.'));
      }
    } finally {
      syncInCursRef.current = false;
      setSincronizeazaInCurs(false);
      await reincarcaCoadaLocala();
    }
  }, [utilizatorId, incarcaDate, reincarcaCoadaLocala]);

  useEffect(() => {
    const laOnline = () => {
      setOnline(true);
      void ruleazaSincronizare();
    };
    const laOffline = () => setOnline(false);

    window.addEventListener('online', laOnline);
    window.addEventListener('offline', laOffline);
    return () => {
      window.removeEventListener('online', laOnline);
      window.removeEventListener('offline', laOffline);
    };
  }, [ruleazaSincronizare]);

  useEffect(() => {
    void (async () => {
      await incarcaDate();
      if (navigator.onLine) {
        await ruleazaSincronizare();
      }
    })();
  }, [incarcaDate, ruleazaSincronizare]);

  // Aplicăm vizual acțiunile offline din coadă peste misiunile din cache
  const misiuniAfisate = useMemo(() => {
    const copie = misiuni.map((m) => ({ ...m }));
    for (const act of coadaOffline) {
      const m = copie.find((x) => x.id === act.misiuneId);
      if (!m) continue;
      if (act.tip === 'PORNIRE' && m.status === 'ACTIVA') {
        m.status = 'IN_LIVRARE';
      } else if (act.tip === 'FINALIZARE' && m.status === 'IN_LIVRARE') {
        m.status = 'FINALIZATA';
      }
    }
    return copie;
  }, [misiuni, coadaOffline]);

  const actiuniPeMisiune = useMemo(() => {
    const map: Record<number, number> = {};
    for (const a of coadaOffline) {
      map[a.misiuneId] = (map[a.misiuneId] ?? 0) + 1;
    }
    return map;
  }, [coadaOffline]);

  const handleDisponibilitate = async () => {
    if (!profil) return;
    if (!online) {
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

  const handlePorneste = async (misiuneId: number) => {
    setActiuneInCurs(misiuneId);
    setEroare(null);
    setMesaj(null);

    if (!navigator.onLine) {
      await adaugaActiuneOffline(utilizatorId, { tip: 'PORNIRE', misiuneId });
      await reincarcaCoadaLocala();
      setMesaj(`Pornirea misiunii #${misiuneId} a fost salvată offline și se va sincroniza la reconectare.`);
      setActiuneInCurs(null);
      return;
    }

    try {
      const actualizata = await pornesteMisiune(misiuneId);
      const listaNoua = misiuni.map((m) => (m.id === misiuneId ? actualizata : m));
      setMisiuni(listaNoua);
      await salveazaMisiuniCache(utilizatorId, listaNoua);
      setMesaj(`Misiunea #${misiuneId} este acum ÎN LIVRARE.`);
    } catch (err) {
      if (esteEroareDeRetea(err)) {
        setOnline(false);
        await adaugaActiuneOffline(utilizatorId, { tip: 'PORNIRE', misiuneId });
        await reincarcaCoadaLocala();
        setMesaj(`Fără semnal: pornirea misiunii #${misiuneId} a intrat în coada offline.`);
      } else {
        setEroare(extrageMesajEroare(err));
      }
    } finally {
      setActiuneInCurs(null);
    }
  };

  const handleFinalizeaza = async (misiuneId: number) => {
    const cod = (coduri[misiuneId] ?? '').trim();
    if (!/^\d{6}$/.test(cod)) {
      setEroare('Codul de confirmare trebuie să conțină exact 6 cifre.');
      return;
    }

    setActiuneInCurs(misiuneId);
    setEroare(null);
    setMesaj(null);

    if (!navigator.onLine) {
      await adaugaActiuneOffline(utilizatorId, {
        tip: 'FINALIZARE',
        misiuneId,
        codConfirmare: cod,
      });
      await reincarcaCoadaLocala();
      setCoduri((prev) => ({ ...prev, [misiuneId]: '' }));
      setMesaj(`Finalizarea misiunii #${misiuneId} a fost salvată offline și va fi verificată la reconectare.`);
      setActiuneInCurs(null);
      return;
    }

    try {
      const actualizata = await finalizeazaMisiune(misiuneId, cod);
      const listaNoua = misiuni.map((m) => (m.id === misiuneId ? actualizata : m));
      setMisiuni(listaNoua);
      await salveazaMisiuniCache(utilizatorId, listaNoua);
      setCoduri((prev) => ({ ...prev, [misiuneId]: '' }));
      setMesaj(`Misiunea #${misiuneId} a fost finalizată și confirmată!`);
      void incarcaDate();
    } catch (err) {
      if (esteEroareDeRetea(err)) {
        setOnline(false);
        await adaugaActiuneOffline(utilizatorId, {
          tip: 'FINALIZARE',
          misiuneId,
          codConfirmare: cod,
        });
        await reincarcaCoadaLocala();
        setCoduri((prev) => ({ ...prev, [misiuneId]: '' }));
        setMesaj(`Fără semnal: finalizarea misiunii #${misiuneId} a intrat în coada offline.`);
      } else {
        setEroare(extrageMesajEroare(err));
        // Reîncărcăm misiunile ca să reflectăm numărul real de încercări rămase / blocarea
        void incarcaDate();
      }
    } finally {
      setActiuneInCurs(null);
    }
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
                  online ? 'bg-emerald-100 text-emerald-800' : 'bg-amber-100 text-amber-900'
                }`}
              >
                <span className={`h-2 w-2 rounded-full ${online ? 'bg-emerald-600' : 'bg-amber-600'}`} />
                {online ? 'Online' : 'Mod offline'}
              </span>

              <span className="rounded-full bg-slate-100 px-2.5 py-0.5 font-medium text-slate-700">
                Acțiuni în așteptare: <strong>{coadaOffline.length}</strong>
              </span>

              {ultimaActualizareCache && (
                <span className="text-slate-400">Cache: {formateazaData(ultimaActualizareCache)}</span>
              )}
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            {coadaOffline.length > 0 && online && (
              <button
                type="button"
                disabled={sincronizeazaInCurs}
                onClick={() => void ruleazaSincronizare()}
                className="rounded-xl bg-indigo-600 px-3.5 py-2 text-xs font-semibold text-white hover:bg-indigo-700 disabled:opacity-50"
              >
                {sincronizeazaInCurs ? 'Se sincronizează...' : `Sincronizează (${coadaOffline.length})`}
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

      {!online && (
        <div className="rounded-xl border border-amber-300 bg-amber-50 px-4 py-3 text-xs text-amber-900">
          Lucrezi <strong>offline</strong>. Lista misiunilor este afișată din cache-ul local (IndexedDB). Poți porni sau
          finaliza misiuni, iar acțiunile se vor trimite automat în ordine când revine conexiunea.
        </div>
      )}

      {mesaj && (
        <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-800">
          {mesaj}
        </div>
      )}
      {eroare && (
        <div className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">{eroare}</div>
      )}

      {rezultateSync.length > 0 && (
        <div className="rounded-2xl border border-indigo-200 bg-indigo-50/70 p-4">
          <div className="flex items-center justify-between">
            <h2 className="text-sm font-bold text-indigo-950">Rezultate sincronizare offline</h2>
            <button
              type="button"
              onClick={() => setRezultateSync([])}
              className="text-xs text-indigo-700 hover:underline"
            >
              Închide
            </button>
          </div>
          <ul className="mt-2 space-y-1.5 text-xs">
            {rezultateSync.map((r) => (
              <li
                key={r.id}
                className={`rounded-lg px-3 py-2 ${
                  r.succes ? 'bg-emerald-100 text-emerald-900' : 'bg-red-100 text-red-900'
                }`}
              >
                <strong>
                  {r.tip} misiune #{r.misiuneId}:
                </strong>{' '}
                {r.mesaj}
              </li>
            ))}
          </ul>
        </div>
      )}

      {incarca ? (
        <div className="rounded-2xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
          Se încarcă misiunile...
        </div>
      ) : misiuniAfisate.length === 0 ? (
        <div className="rounded-2xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
          Nu ai nicio misiune alocată în acest moment.
        </div>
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
                    <BadgeStatusMisiune status={m.status} blocata={m.blocata} />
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
                    <div className="font-semibold text-slate-500">Ridicare resurse (adăpost)</div>
                    <div className="mt-0.5 font-bold text-slate-900">{m.adapostNume}</div>
                    <div className="text-slate-600">{m.adapostAdresa}</div>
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
                ) : m.status === 'ACTIVA' ? (
                  <div className="mt-4">
                    <button
                      type="button"
                      disabled={actiuneInCurs === m.id}
                      onClick={() => void handlePorneste(m.id)}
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
                      <span className="text-slate-500">Încercări rămase: {m.incercariRamase}</span>
                    </div>
                    <div className="mt-2.5 flex flex-col gap-2 sm:flex-row">
                      <input
                        type="text"
                        inputMode="numeric"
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
                        onClick={() => void handleFinalizeaza(m.id)}
                        className="rounded-xl bg-emerald-700 px-5 py-2 text-sm font-semibold text-white hover:bg-emerald-800 disabled:opacity-50"
                      >
                        {actiuneInCurs === m.id ? 'Se verifică...' : 'Finalizează misiunea'}
                      </button>
                    </div>
                  </div>
                ) : (
                  <div className="mt-3 text-xs text-emerald-700">
                    Finalizată la {formateazaData(m.dataFinalizare)}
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
