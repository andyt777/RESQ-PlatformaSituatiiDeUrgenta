import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import {
  confirmaAlocare,
  getAdaposturi,
  getCoadaCereri,
  getEfortVoluntari,
  getVoluntari,
  propuneAlocare,
} from '../api/endpoints';
import { extrageMesajEroare } from '../api/client';
import { BadgeUrgenta } from '../components/Badge';
import { Grivei } from '../components/Grivei';
import { NotitePanel } from '../components/NotitePanel';
import type {
  AdapostDto,
  CerereCoadaDto,
  MisiuneDto,
  PropunereAlocareDto,
  StareEfortVoluntarDto,
  UtilizatorDto,
} from '../types/api';
import { ETICHETE_ABILITATE, ETICHETE_PLAN_B } from '../utils/format';

export function AlocarePage() {
  const { id } = useParams();
  const cerereId = Number(id);
  const navigate = useNavigate();

  const [cerere, setCerere] = useState<CerereCoadaDto | null>(null);
  const [propunere, setPropunere] = useState<PropunereAlocareDto | null>(null);
  const [motivFaraPropunere, setMotivFaraPropunere] = useState<string | null>(null);

  const [adaposturiJudet, setAdaposturiJudet] = useState<AdapostDto[]>([]);
  const [voluntariJudet, setVoluntariJudet] = useState<UtilizatorDto[]>([]);
  const [efortPeVoluntar, setEfortPeVoluntar] = useState<Record<number, StareEfortVoluntarDto>>({});
  const [adapostId, setAdapostId] = useState<number | ''>('');
  const [adapostSecundarId, setAdapostSecundarId] = useState<number | ''>('');
  const [voluntarId, setVoluntarId] = useState<number | ''>('');
  const [modifica, setModifica] = useState(false);
  const [livrareFaraContact, setLivrareFaraContact] = useState(false);
  const [forteazaPestePrag, setForteazaPestePrag] = useState(false);
  const [motivFortare, setMotivFortare] = useState('');

  const [incarca, setIncarca] = useState(true);
  const [confirmaInCurs, setConfirmaInCurs] = useState(false);
  const [eroare, setEroare] = useState<string | null>(null);
  const [misiuneCreata, setMisiuneCreata] = useState<MisiuneDto | null>(null);

  useEffect(() => {
    if (!cerereId || Number.isNaN(cerereId)) {
      setEroare('Id de cerere invalid.');
      setIncarca(false);
      return;
    }

    let activ = true;
    (async () => {
      try {
        const coada = await getCoadaCereri({ status: 'NOUA' });
        const gasita = coada.find((c) => c.id === cerereId) ?? null;
        if (!activ) return;
        setCerere(gasita);

        if (gasita) {
          const [listaAdap, listaVol, listaEfort] = await Promise.all([
            getAdaposturi(gasita.judetCod),
            getVoluntari({ judet: gasita.judetCod }),
            getEfortVoluntari().catch(() => [] as StareEfortVoluntarDto[]),
          ]);
          if (!activ) return;
          setAdaposturiJudet(listaAdap);
          setVoluntariJudet(listaVol);
          const hartaEfort: Record<number, StareEfortVoluntarDto> = {};
          for (const ef of listaEfort) hartaEfort[ef.voluntarId] = ef;
          setEfortPeVoluntar(hartaEfort);
        }

        try {
          const prop = await propuneAlocare(cerereId);
          if (!activ) return;
          setPropunere(prop);
          setAdapostId(prop.adapostId);
          setAdapostSecundarId(
            prop.ridicari && prop.ridicari.length > 1 ? prop.ridicari[1].adapostId : '',
          );
          setVoluntarId(prop.voluntarId);
          setMotivFaraPropunere(null);
        } catch (errProp) {
          if (!activ) return;
          setMotivFaraPropunere(extrageMesajEroare(errProp));
          setModifica(true);
        }
      } catch (err) {
        if (activ) setEroare(extrageMesajEroare(err));
      } finally {
        if (activ) setIncarca(false);
      }
    })();

    return () => {
      activ = false;
    };
  }, [cerereId]);

  const efortSelectat = voluntarId ? efortPeVoluntar[Number(voluntarId)] : undefined;

  const handleConfirma = async () => {
    if (!adapostId || !voluntarId) {
      setEroare('Selectează atât adăpostul, cât și voluntarul.');
      return;
    }
    if (efortSelectat?.pestePrag && (!forteazaPestePrag || motivFortare.trim().length < 5)) {
      setEroare(
        'Voluntarul selectat a depășit pragul de efort. Bifează forțarea alocării și completează un motiv (minim 5 caractere).',
      );
      return;
    }
    setEroare(null);
    setConfirmaInCurs(true);
    try {
      const misiune = await confirmaAlocare(
        cerereId,
        Number(adapostId),
        Number(voluntarId),
        adapostSecundarId ? Number(adapostSecundarId) : null,
        {
          forteazaPestePrag: efortSelectat?.pestePrag ? forteazaPestePrag : false,
          motivFortare: efortSelectat?.pestePrag ? motivFortare.trim() : undefined,
          livrareFaraContact: livrareFaraContact ? true : undefined,
        },
      );
      setMisiuneCreata(misiune);
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    } finally {
      setConfirmaInCurs(false);
    }
  };

  if (misiuneCreata) {
    return (
      <div className="mx-auto max-w-2xl rounded-2xl border border-emerald-200 bg-white p-6 shadow-sm">
        <span className="inline-flex rounded-full bg-emerald-100 px-3 py-1 text-xs font-bold text-emerald-800">
          Alocare confirmată
        </span>
        <h1 className="mt-3 text-2xl font-bold text-slate-900">Misiunea #{misiuneCreata.id} a fost creată</h1>
        <p className="mt-1 text-sm text-slate-600">
          Stocurile au fost scăzute automat, iar voluntarul <strong>{misiuneCreata.voluntarNume}</strong> a primit
          misiunea pentru cererea <span className="font-mono font-bold">{misiuneCreata.codUrmarire}</span>.
        </p>
        <div className="mt-4">
          <Grivei
            ipostaza="multumit"
            ton="jucaus"
            compact
            dimensiune="mic"
            mesaj="Resursele au fost rezervate atomic din adăpost, iar misiunea este gata de pornire."
          />
        </div>
        <div className="mt-4 rounded-xl bg-slate-50 p-4 text-sm">
          <div>Adăpost: <strong>{misiuneCreata.adapostNume}</strong> ({misiuneCreata.adapostAdresa})</div>
          <div className="mt-1">Destinație: <strong>{misiuneCreata.adresa}</strong></div>
        </div>
        <div className="mt-6 flex gap-3">
          <button
            type="button"
            onClick={() => navigate('/coordonator/coada')}
            className="rounded-xl bg-slate-900 px-4 py-2.5 text-sm font-semibold text-white hover:bg-slate-800"
          >
            Înapoi la coadă
          </button>
          <Link
            to="/coordonator"
            className="rounded-xl border border-slate-300 px-4 py-2.5 text-sm font-medium text-slate-700 hover:bg-slate-50"
          >
            Dashboard
          </Link>
        </div>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-3xl space-y-5">
      <div className="flex items-center justify-between">
        <div>
          <Link to="/coordonator/coada" className="text-xs font-medium text-slate-500 hover:text-slate-800">
            ← Înapoi la coada de cereri
          </Link>
          <h1 className="mt-1 text-2xl font-bold text-slate-900">Alocare cerere #{cerereId}</h1>
        </div>
      </div>

      {incarca ? (
        <Grivei
          ipostaza="alearga"
          ton="jucaus"
          titlu="Grivei calculează propunerea de alocare"
          mesaj="Verificăm cel mai apropiat adăpost cu stoc complet și cel mai puțin încărcat voluntar eligibil din județ..."
        />
      ) : (
        <>
          {cerere && (
            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="flex items-center gap-2">
                  <span className="font-mono text-base font-bold text-slate-900">{cerere.codUrmarire}</span>
                  <BadgeUrgenta nivel={cerere.nivelUrgenta} />
                  <span className="rounded-md bg-slate-100 px-2 py-0.5 text-xs font-semibold text-slate-700">
                    Județ {cerere.judetCod}
                  </span>
                </div>
                <span className="text-sm font-bold text-slate-700">Scor: {cerere.scor.toFixed(1)}</span>
              </div>
              <p className="mt-2 text-sm text-slate-800">{cerere.descriere}</p>
              <div className="mt-2 text-xs text-slate-500">
                Adresă: {cerere.adresa} • {cerere.nrPersoane} persoane
                {cerere.areVulnerabili ? ' • vulnerabili' : ''}
                {cerere.areRaniti ? ' • RĂNIȚI (necesită voluntar cu PRIM AJUTOR)' : ''}
              </div>
              {cerere.raportatPentruAltcineva && (
                <div className="mt-2 rounded-xl border border-orange-200 bg-orange-50 px-3 py-2 text-xs text-orange-950">
                  <strong>Raportată pentru altcineva</strong> — Raportor: <strong>{cerere.raportorNume}</strong> (
                  {cerere.raportorContact})
                  {cerere.beneficiarNume ? ` • Beneficiar: ${cerere.beneficiarNume}` : ''}
                </div>
              )}
              {cerere.resurse && cerere.resurse.length > 0 && (
                <div className="mt-3 flex flex-wrap gap-1.5">
                  {cerere.resurse.map((r) => (
                    <span key={r.resursaId} className="rounded-lg bg-slate-100 px-2.5 py-1 text-xs font-medium text-slate-800">
                      {r.nume}: {r.cantitate} {r.unitateMasura}
                    </span>
                  ))}
                </div>
              )}
            </div>
          )}

          {motivFaraPropunere && (
            <Grivei
              ipostaza="calm"
              ton="calm"
              titlu="Sistemul nu a putut genera o propunere automată"
              mesaj={`${motivFaraPropunere} Cererea rămâne NOUĂ în coadă până când stocul sau un voluntar potrivit devin disponibile.`}
            />
          )}

          {propunere && (
            <div className="rounded-2xl border border-emerald-200 bg-emerald-50/50 p-5 shadow-sm">
              <div className="mb-3">
                <Grivei
                  ipostaza="atent"
                  ton="calm"
                  compact
                  dimensiune="mic"
                  titlu={
                    propunere.planB && propunere.planB !== 'NICIUNUL'
                      ? ETICHETE_PLAN_B[propunere.planB] ?? propunere.planB
                      : `Propunere optimă (${propunere.strategie ?? 'Standard ResQ'})`
                  }
                  mesaj={
                    propunere.motive && propunere.motive.length > 0
                      ? propunere.motive.join(' · ')
                      : `Propunere optimă identificată la ${propunere.distantaKm.toFixed(1)} km.`
                  }
                />
              </div>
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="flex flex-wrap items-center gap-2">
                  <h2 className="text-base font-bold text-emerald-950">De ce această propunere?</h2>
                  {propunere.strategie && (
                    <span className="rounded-full bg-slate-900 px-2.5 py-0.5 text-[11px] font-semibold text-white">
                      Strategie: {propunere.strategie}
                    </span>
                  )}
                  {propunere.planB && propunere.planB !== 'NICIUNUL' && (
                    <span className="rounded-full bg-amber-200 px-2.5 py-0.5 text-[11px] font-bold text-amber-950">
                      {ETICHETE_PLAN_B[propunere.planB] ?? propunere.planB}
                    </span>
                  )}
                  {propunere.ocolireDrumBlocat && (
                    <span className="rounded-full bg-red-100 px-2.5 py-0.5 text-[11px] font-bold text-red-800">
                      Ocolire drum blocat (Dijkstra)
                    </span>
                  )}
                </div>
                <span className="rounded-full bg-emerald-100 px-2.5 py-0.5 text-xs font-semibold text-emerald-800">
                  Distanță: {propunere.distantaKm.toFixed(1)} km
                </span>
              </div>

              {propunere.motive && propunere.motive.length > 0 && (
                <div className="mt-3 flex flex-wrap gap-1.5">
                  {propunere.motive.map((motiv, i) => (
                    <span
                      key={i}
                      className="rounded-lg border border-emerald-200 bg-white px-2.5 py-1 text-xs font-medium text-emerald-950"
                    >
                      ✓ {motiv}
                    </span>
                  ))}
                </div>
              )}

              {propunere.traseuDrum && propunere.traseuDrum.length > 1 && (
                <div className="mt-2.5 rounded-xl border border-slate-200 bg-white px-3 py-2 text-xs text-slate-700">
                  <strong>Traseu rutier (Dijkstra):</strong> {propunere.traseuDrum.join(' → ')}
                </div>
              )}

              <div className="mt-4 grid gap-4 sm:grid-cols-2">
                <div className="rounded-xl border border-emerald-200 bg-white p-4">
                  <div className="text-xs font-semibold uppercase text-slate-500">
                    {propunere.ridicari && propunere.ridicari.length > 1
                      ? `Ridicări propuse (${propunere.ridicari.length} adăposturi)`
                      : 'Adăpost propus'}
                  </div>
                  {propunere.ridicari && propunere.ridicari.length > 1 ? (
                    <ol className="mt-2 space-y-2 text-xs">
                      {propunere.ridicari.map((r) => (
                        <li key={r.ordine} className="rounded-lg bg-slate-50 p-2">
                          <div className="font-bold text-slate-900">
                            {r.ordine}. {r.adapostNume} {r.judetCod ? `(${r.judetCod})` : ''} · {r.distantaKm.toFixed(1)} km
                          </div>
                          <div className="text-slate-600">{r.adapostAdresa}</div>
                          <div className="mt-1 flex flex-wrap gap-1">
                            {r.resurse.map((res) => (
                              <span key={res.resursaId} className="rounded bg-white px-1.5 py-0.5 font-semibold text-slate-800">
                                {res.nume}: {res.cantitate} {res.unitateMasura}
                              </span>
                            ))}
                          </div>
                        </li>
                      ))}
                    </ol>
                  ) : (
                    <>
                      <div className="mt-1 font-bold text-slate-900">{propunere.adapostNume}</div>
                      <div className="text-xs text-slate-600">{propunere.adapostAdresa}</div>
                    </>
                  )}
                </div>
                <div className="rounded-xl border border-emerald-200 bg-white p-4">
                  <div className="text-xs font-semibold uppercase text-slate-500">Voluntar propus</div>
                  <div className="mt-1 font-bold text-slate-900">{propunere.voluntarNume}</div>
                  <div className="text-xs text-slate-600">Tel: {propunere.voluntarTelefon}</div>
                  <div className="mt-1.5 flex flex-wrap gap-1">
                    {propunere.voluntarAbilitati.map((ab) => (
                      <span key={ab} className="rounded bg-slate-100 px-2 py-0.5 text-[11px] font-medium text-slate-700">
                        {ETICHETE_ABILITATE[ab]}
                      </span>
                    ))}
                  </div>
                </div>
              </div>

              <div className="mt-4">
                <button
                  type="button"
                  onClick={() => setModifica((v) => !v)}
                  className="text-xs font-semibold text-slate-700 underline hover:text-slate-900"
                >
                  {modifica ? 'Ascunde opțiunile de modificare' : 'Alege alt adăpost sau alt voluntar'}
                </button>
              </div>
            </div>
          )}

          {modifica && (
            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <h3 className="text-sm font-bold text-slate-900">Selectare manuală (din același județ)</h3>
              <div className="mt-3 grid gap-4 sm:grid-cols-2">
                <div>
                  <label className="block text-xs font-semibold text-slate-600" htmlFor="sel-adapost">
                    Adăpost
                  </label>
                  <select
                    id="sel-adapost"
                    value={adapostId}
                    onChange={(e) => {
                      setAdapostId(e.target.value ? Number(e.target.value) : '');
                      setAdapostSecundarId('');
                    }}
                    className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
                  >
                    <option value="">— Alege adăpost —</option>
                    {adaposturiJudet.map((a) => (
                      <option key={a.id} value={a.id}>
                        {a.nume} ({a.ocupare}/{a.capacitate})
                      </option>
                    ))}
                  </select>
                </div>

                <div>
                  <label className="block text-xs font-semibold text-slate-600" htmlFor="sel-voluntar">
                    Voluntar
                  </label>
                  <select
                    id="sel-voluntar"
                    value={voluntarId}
                    onChange={(e) => setVoluntarId(e.target.value ? Number(e.target.value) : '')}
                    className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
                  >
                    <option value="">— Alege voluntar —</option>
                    {voluntariJudet.map((v) => {
                      const ef = v.voluntarId ? efortPeVoluntar[v.voluntarId] : undefined;
                      const etichetaEfort = ef?.pestePrag
                        ? ` [PESTE PRAG: ${ef.oreLucrate.toFixed(1)}h / ${ef.misiuniFinalizate} mis.]`
                        : ef?.aproapeDePrag
                          ? ` [Aproape de prag: ${ef.oreLucrate.toFixed(1)}h / ${ef.misiuniFinalizate} mis.]`
                          : '';
                      return (
                        <option key={v.voluntarId ?? v.id} value={v.voluntarId ?? ''}>
                          {v.nume} — {v.disponibil ? 'Disponibil' : 'Indisponibil'}
                          {v.abilitati && v.abilitati.length > 0
                            ? ` (${v.abilitati.map((a) => ETICHETE_ABILITATE[a]).join(', ')})`
                            : ''}
                          {etichetaEfort}
                        </option>
                      );
                    })}
                  </select>
                </div>
              </div>
            </div>
          )}

          {/* Opțiuni Etapa 5: livrare fără contact & prag de efort voluntar */}
          <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm space-y-3">
            <label className="flex items-start gap-2.5 text-xs text-slate-700 cursor-pointer">
              <input
                type="checkbox"
                checked={livrareFaraContact}
                onChange={(e) => setLivrareFaraContact(e.target.checked)}
                className="mt-0.5 h-4 w-4 rounded border-slate-300"
              />
              <span>
                <strong className="text-slate-900">Livrare fără contact</strong> (pentru epidemii / izolare): pachetul
                se lasă la ușă, iar codul de 6 cifre se confirmă prin ușă sau telefonic. Pentru incidentele de tip{' '}
                <em>EPIDEMIE</em> se activează automat.
              </span>
            </label>

            {efortSelectat?.pestePrag && (
              <div className="rounded-xl border border-red-300 bg-red-50 p-3.5 text-xs text-red-950 space-y-2">
                <div className="font-bold">
                  Atenție — voluntarul {efortSelectat.voluntarNume} a depășit pragul de efort în tura curentă (
                  {efortSelectat.oreLucrate.toFixed(1)}/{efortSelectat.pragOre}h · {efortSelectat.misiuniFinalizate}/
                  {efortSelectat.pragMisiuni} misiuni)
                </div>
                <p>
                  Alocarea automată îl exclude pentru protecție împotriva epuizării. O poți forța doar cu un motiv
                  explicit (înregistrat în jurnalul de audit).
                </p>
                <label className="flex items-center gap-2 font-semibold cursor-pointer">
                  <input
                    type="checkbox"
                    checked={forteazaPestePrag}
                    onChange={(e) => setForteazaPestePrag(e.target.checked)}
                    className="h-4 w-4 rounded border-red-400"
                  />
                  Forțez alocarea peste pragul de efort
                </label>
                {forteazaPestePrag && (
                  <div>
                    <label htmlFor="motiv-fortare" className="block font-semibold text-red-900">
                      Motivul forțării (obligatoriu, min. 5 caractere)
                    </label>
                    <input
                      id="motiv-fortare"
                      type="text"
                      value={motivFortare}
                      onChange={(e) => setMotivFortare(e.target.value)}
                      placeholder="Ex: Singurul voluntar cu barcă disponibil în sectorul inundat"
                      className="mt-1 w-full rounded-lg border border-red-300 bg-white px-3 py-1.5 text-xs text-slate-900"
                    />
                  </div>
                )}
              </div>
            )}

            {efortSelectat && !efortSelectat.pestePrag && efortSelectat.aproapeDePrag && (
              <div className="rounded-xl border border-amber-200 bg-amber-50 px-3 py-2 text-xs text-amber-950">
                Voluntarul selectat este aproape de pragul turei ({efortSelectat.oreLucrate.toFixed(1)}/
                {efortSelectat.pragOre}h · {efortSelectat.misiuniFinalizate}/{efortSelectat.pragMisiuni} misiuni).
              </div>
            )}
          </div>

          {cerere && <NotitePanel cerereId={cerere.id} />}

          {eroare && (
            <div className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">{eroare}</div>
          )}

          <div className="flex flex-wrap items-center justify-end gap-3">
            <Link
              to="/coordonator/coada"
              className="rounded-xl border border-slate-300 bg-white px-4 py-2.5 text-sm font-medium text-slate-700 hover:bg-slate-50"
            >
              Renunță
            </Link>
            <button
              type="button"
              disabled={confirmaInCurs || !adapostId || !voluntarId}
              onClick={() => void handleConfirma()}
              className="rounded-xl bg-orange-700 px-6 py-2.5 text-sm font-semibold text-white hover:bg-orange-800 disabled:opacity-50"
            >
              {confirmaInCurs ? 'Se confirmă...' : 'Confirmă alocarea'}
            </button>
          </div>
        </>
      )}
    </div>
  );
}
