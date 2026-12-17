import { useCallback, useEffect, useState, type FormEvent } from 'react';
import {
  actualizeazaCapacitateSpital,
  adaugaAcoperire3W,
  adaugaPagubaRefacere,
  adaugaVehiculEvacuare,
  anuleazaRevendicarePartener,
  creeazaEvaluareCladire,
  getAcoperiri3W,
  getAdaposturi,
  getAvertizari3W,
  getCereriPartener,
  getDisparuti,
  getEvaluariCladiri,
  getIncidente,
  getJudete,
  getLocalitati,
  getPagubeRefacere,
  getPotriviriEvacuare,
  getResurse,
  getRevendicariPartener,
  getSpitaleleMele,
  getVehiculeEvacuare,
  getVulnerabili,
  marcheazaDisparutGasit,
  marcheazaVulnerabilContactat,
  publicaAnuntOficial,
  raporteazaDisparut,
  revendicaCererePartener,
  sincronizeazaAvertizariMeteo,
  trimiteCerereInstitutionala,
} from '../api/endpoints';
import { extrageMesajEroare } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import type {
  Acoperire3WDto,
  AdapostDto,
  Avertizare3WDto,
  CategorieAnunt,
  CererePartenerDto,
  DisparutDto,
  EvaluareCladireDto,
  FacilitateDto,
  IncidentDto,
  JudetDto,
  LocalitateScurtDto,
  PagubaRefacereDto,
  PotrivireEvacuareDto,
  ResursaDto,
  RevendicareDto,
  StareCladire,
  StareFacilitate,
  VehiculDto,
  VulnerabilDto,
} from '../types/api';
import { COORDONATE_JUDETE, ETICHETE_STARE_CLADIRE, ETICHETE_STARE_FACILITATE, formateazaData } from '../utils/format';

type Sectiune = 'spital' | 'inginer' | 'partener' | 'protectie';

export function RoluriSpecialePage({ sectiuneInitiala }: { sectiuneInitiala?: Sectiune }) {
  const { utilizator } = useAuth();
  const rol = utilizator?.rol;

  const defaultTab: Sectiune =
    sectiuneInitiala ??
    (rol === 'SPITAL'
      ? 'spital'
      : rol === 'INGINER'
        ? 'inginer'
        : rol === 'PARTENER'
          ? 'partener'
          : 'partener');

  const [tab, setTab] = useState<Sectiune>(defaultTab);
  const [judete, setJudete] = useState<JudetDto[]>([]);
  const [resurse, setResurse] = useState<ResursaDto[]>([]);
  const [adaposturi, setAdaposturi] = useState<AdapostDto[]>([]);
  const [incidente, setIncidente] = useState<IncidentDto[]>([]);
  const [localitati, setLocalitati] = useState<LocalitateScurtDto[]>([]);

  const [spitale, setSpitale] = useState<FacilitateDto[]>([]);
  const [evaluari, setEvaluari] = useState<EvaluareCladireDto[]>([]);
  const [pagube, setPagube] = useState<PagubaRefacereDto[]>([]);
  const [acoperiri, setAcoperiri] = useState<Acoperire3WDto[]>([]);
  const [avertizari3W, setAvertizari3W] = useState<Avertizare3WDto[]>([]);
  const [cereriPartener, setCereriPartener] = useState<CererePartenerDto[]>([]);
  const [revendicari, setRevendicari] = useState<RevendicareDto[]>([]);
  const [disparuti, setDisparuti] = useState<DisparutDto[]>([]);
  const [vulnerabili, setVulnerabili] = useState<VulnerabilDto[]>([]);
  const [vehicule, setVehicule] = useState<VehiculDto[]>([]);
  const [potriviri, setPotriviri] = useState<PotrivireEvacuareDto[]>([]);

  const [mesaj, setMesaj] = useState<string | null>(null);
  const [eroare, setEroare] = useState<string | null>(null);

  // Spital: cerere instituțională
  const [spitalSelId, setSpitalSelId] = useState<number | ''>('');
  const [spitalDesc, setSpitalDesc] = useState('');
  const [spitalResId, setSpitalResId] = useState<number | ''>('');
  const [spitalCant, setSpitalCant] = useState(30);

  // Inginer: evaluare clădire
  const [evAdresa, setEvAdresa] = useState('');
  const [evJudet, setEvJudet] = useState('GL');
  const [evAdapostId, setEvAdapostId] = useState<number | ''>('');
  const [evStare, setEvStare] = useState<StareCladire>('SIGURA');
  const [evObs, setEvObs] = useState('');

  // Refacere: pagubă
  const [pgIncidentId, setPgIncidentId] = useState<number | ''>('');
  const [pgLocatie, setPgLocatie] = useState('');
  const [pgDesc, setPgDesc] = useState('');
  const [pgNevoie, setPgNevoie] = useState('');

  // Partener: 3W
  const [wLocId, setWLocId] = useState<number | ''>('');
  const [wResId, setWResId] = useState<number | ''>('');
  const [wStart, setWStart] = useState(() => new Date().toISOString().slice(0, 10));
  const [wSfarsit, setWSfarsit] = useState(() => new Date(Date.now() + 3 * 86400_000).toISOString().slice(0, 10));
  const [wDetalii, setWDetalii] = useState('');

  // Protecție: dispărut + vehicul + anunț oficial
  const [dispNume, setDispNume] = useState('');
  const [dispLoc, setDispLoc] = useState('');
  const [dispContact, setDispContact] = useState('');
  const [dispJudet, setDispJudet] = useState('GL');

  const [vehInd, setVehInd] = useState('');
  const [vehSofer, setVehSofer] = useState('');
  const [vehTel, setVehTel] = useState('');
  const [vehLocuri, setVehLocuri] = useState(12);
  const [vehJudet, setVehJudet] = useState('GL');

  const [anTitlu, setAnTitlu] = useState('');
  const [anContinut, setAnContinut] = useState('');
  const [anCat, setAnCat] = useState<CategorieAnunt>('ADAPOSTIRE_PE_LOC');
  const [anLimba, setAnLimba] = useState('RO');

  const poateSpital = rol === 'SPITAL' || rol === 'COORDONATOR' || rol === 'ADMIN';
  const poateInginer = rol === 'INGINER' || rol === 'COORDONATOR' || rol === 'ADMIN';
  const poatePartener = rol === 'PARTENER' || rol === 'COORDONATOR' || rol === 'ADMIN';
  const poateProtectie = rol === 'COORDONATOR' || rol === 'ADMIN' || rol === 'PARTENER';

  const incarca = useCallback(async () => {
    try {
      const [j, r] = await Promise.all([getJudete(), getResurse()]);
      setJudete(j);
      setResurse(r);
      if (r.length > 0) {
        setSpitalResId((prev) => prev || r[0].id);
        setWResId((prev) => prev || r[0].id);
      }
      if (poateSpital) {
        const sp = await getSpitaleleMele();
        setSpitale(sp);
        if (sp.length > 0) setSpitalSelId((prev) => prev || sp[0].id);
      }
      if (poateInginer) {
        const [ev, pg] = await Promise.all([getEvaluariCladiri(), getPagubeRefacere().catch(() => [])]);
        setEvaluari(ev);
        setPagube(pg);
        if (rol === 'COORDONATOR' || rol === 'ADMIN') {
          const [ad, inc] = await Promise.all([getAdaposturi(), getIncidente()]);
          setAdaposturi(ad);
          setIncidente(inc);
          if (inc.length > 0) setPgIncidentId((prev) => prev || inc[0].id);
        }
      }
      if (poatePartener) {
        const [ac, av, cp, rev, locs] = await Promise.all([
          getAcoperiri3W(),
          getAvertizari3W(),
          getCereriPartener(),
          getRevendicariPartener(),
          getLocalitati(),
        ]);
        setAcoperiri(ac);
        setAvertizari3W(av);
        setCereriPartener(cp);
        setRevendicari(rev);
        setLocalitati(locs);
        if (locs.length > 0) setWLocId((prev) => prev || locs[0].id);
      }
      if (poateProtectie) {
        const [ds, vh, pt] = await Promise.all([
          getDisparuti().catch(() => []),
          getVehiculeEvacuare().catch(() => []),
          getPotriviriEvacuare().catch(() => []),
        ]);
        setDisparuti(ds);
        setVehicule(vh);
        setPotriviri(pt);
        if (rol === 'COORDONATOR' || rol === 'ADMIN') {
          const vl = await getVulnerabili().catch(() => []);
          setVulnerabili(vl);
        }
      }
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    }
  }, [poateInginer, poatePartener, poateProtectie, poateSpital, rol]);

  useEffect(() => {
    void incarca();
  }, [incarca]);

  const handleActualizeazaSpital = async (s: FacilitateDto, stare: StareFacilitate, deltaPaturi: number) => {
    setEroare(null);
    setMesaj(null);
    try {
      const actualizat = await actualizeazaCapacitateSpital(s.id, {
        stare,
        paturiLibere: Math.max(0, (s.paturiLibere ?? 0) + deltaPaturi),
      });
      setSpitale((prev) => prev.map((x) => (x.id === s.id ? actualizat : x)));
      setMesaj(`Capacitatea spitalului ${s.nume} a fost actualizată.`);
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    }
  };

  const handleCerereInstitutionala = async (e: FormEvent) => {
    e.preventDefault();
    if (!spitalSelId || !spitalResId) return;
    setEroare(null);
    setMesaj(null);
    try {
      const rez = await trimiteCerereInstitutionala({
        spitalId: Number(spitalSelId),
        descriere: spitalDesc,
        nivelUrgenta: 'CRITIC',
        resurse: [{ resursaId: Number(spitalResId), cantitate: spitalCant }],
      });
      setSpitalDesc('');
      setMesaj(`Cererea instituțională a fost înregistrată cu prioritate separată! Cod: ${rez.codUrmarire} (confirmare: ${rez.codConfirmare}).`);
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    }
  };

  const handleEvaluareCladire = async (e: FormEvent) => {
    e.preventDefault();
    setEroare(null);
    setMesaj(null);
    try {
      const coord = COORDONATE_JUDETE[evJudet] ?? [45.43, 28.0];
      await creeazaEvaluareCladire({
        adresa: evAdresa,
        latitudine: coord[0],
        longitudine: coord[1],
        judetCod: evJudet,
        adapostId: evAdapostId ? Number(evAdapostId) : null,
        stare: evStare,
        observatii: evObs,
      });
      setEvAdresa('');
      setEvObs('');
      setMesaj('Evaluarea structurală a fost înregistrată (și auditată).');
      await incarca();
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    }
  };

  const handleAdaugaPaguba = async (e: FormEvent) => {
    e.preventDefault();
    if (!pgIncidentId) return;
    setEroare(null);
    setMesaj(null);
    try {
      await adaugaPagubaRefacere({
        incidentId: Number(pgIncidentId),
        locatie: pgLocatie,
        categorie: 'LOCUINTA',
        severitate: 'MODERATA',
        descriere: pgDesc,
        nevoieTermenLung: pgNevoie,
      });
      setPgLocatie('');
      setPgDesc('');
      setPgNevoie('');
      setMesaj('Evaluarea de refacere post-incident a fost salvată.');
      await incarca();
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    }
  };

  const handleAdauga3W = async (e: FormEvent) => {
    e.preventDefault();
    if (!wLocId || !wResId) return;
    setEroare(null);
    setMesaj(null);
    try {
      await adaugaAcoperire3W({
        localitateId: Number(wLocId),
        resursaId: Number(wResId),
        dataStart: wStart,
        dataSfarsit: wSfarsit,
        detalii: wDetalii || undefined,
      });
      setWDetalii('');
      setMesaj('Acoperirea 3W a fost salvată; avertizările de suprapunere/lacune au fost recalculate.');
      await incarca();
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    }
  };

  const handleRevendica = async (cerereId: number) => {
    setEroare(null);
    setMesaj(null);
    try {
      await revendicaCererePartener(cerereId);
      setMesaj('Cerere revendicată! Adresa exactă și contactul s-au deblocat (acțiune auditată, expiră în 2h).');
      await incarca();
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    }
  };

  const handleAnuleazaRev = async (revId: number) => {
    setEroare(null);
    setMesaj(null);
    try {
      await anuleazaRevendicarePartener(revId, 'Anulată din interfața operațională');
      setMesaj('Revendicarea a fost anulată.');
      await incarca();
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    }
  };

  const handleRaporteazaDisparut = async (e: FormEvent) => {
    e.preventDefault();
    setEroare(null);
    try {
      await raporteazaDisparut({
        numeComplet: dispNume,
        ultimaLocatie: dispLoc,
        contactApartinator: dispContact,
        judetCod: dispJudet,
      });
      setDispNume('');
      setDispLoc('');
      setDispContact('');
      setMesaj('Persoana dispărută a fost înregistrată în evidența cu acces controlat.');
      await incarca();
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    }
  };

  const handleAdaugaVehicul = async (e: FormEvent) => {
    e.preventDefault();
    setEroare(null);
    try {
      await adaugaVehiculEvacuare({
        indicativ: vehInd,
        tipVehicul: 'Microbuz',
        soferNume: vehSofer,
        soferTelefon: vehTel,
        locuriTotale: vehLocuri,
        accesibilDizabilitati: true,
        acceptaAnimale: true,
        judetCod: vehJudet,
      });
      setVehInd('');
      setVehSofer('');
      setVehTel('');
      setMesaj('Vehiculul de evacuare a fost adăugat.');
      await incarca();
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    }
  };

  const handlePublicaAnunt = async (e: FormEvent) => {
    e.preventDefault();
    setEroare(null);
    try {
      await publicaAnuntOficial({
        titlu: anTitlu,
        continut: anContinut,
        categorie: anCat,
        limba: anLimba,
      });
      setAnTitlu('');
      setAnContinut('');
      setMesaj('Anunțul oficial a fost publicat și auditat.');
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    }
  };

  return (
    <div className="mx-auto max-w-6xl space-y-5">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Operațiuni speciale &amp; Parteneri (Etapa 6)</h1>
        <p className="text-sm text-slate-600">
          Spitale, evaluări structurale, coordonare 3W cu ONG-uri, persoane dispărute, vulnerabili, evacuare și refacere.
        </p>
      </div>

      <div className="flex flex-wrap gap-2">
        {poateSpital && (
          <button
            type="button"
            onClick={() => setTab('spital')}
            className={`rounded-xl px-4 py-2 text-xs font-semibold ${
              tab === 'spital' ? 'bg-slate-900 text-white' : 'border border-slate-300 bg-white text-slate-700'
            }`}
          >
            Spitale &amp; Cereri instituționale
          </button>
        )}
        {poateInginer && (
          <button
            type="button"
            onClick={() => setTab('inginer')}
            className={`rounded-xl px-4 py-2 text-xs font-semibold ${
              tab === 'inginer' ? 'bg-slate-900 text-white' : 'border border-slate-300 bg-white text-slate-700'
            }`}
          >
            Inginer structurist &amp; Refacere
          </button>
        )}
        {poatePartener && (
          <button
            type="button"
            onClick={() => setTab('partener')}
            className={`rounded-xl px-4 py-2 text-xs font-semibold ${
              tab === 'partener' ? 'bg-slate-900 text-white' : 'border border-slate-300 bg-white text-slate-700'
            }`}
          >
            3W Parteneri &amp; Revendicări ONG
          </button>
        )}
        {poateProtectie && (
          <button
            type="button"
            onClick={() => setTab('protectie')}
            className={`rounded-xl px-4 py-2 text-xs font-semibold ${
              tab === 'protectie' ? 'bg-slate-900 text-white' : 'border border-slate-300 bg-white text-slate-700'
            }`}
          >
            Dispăruti, Vulnerabili, Evacuare &amp; Anunțuri
          </button>
        )}
      </div>

      {mesaj && <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-900">{mesaj}</div>}
      {eroare && <div className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">{eroare}</div>}

      {tab === 'spital' && poateSpital && (
        <div className="grid gap-5 lg:grid-cols-2">
          <section className="space-y-3 rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
            <h2 className="text-base font-bold text-slate-900">Capacitate declarată spitale (fără date despre pacienți)</h2>
            {spitale.map((s) => (
              <div key={s.id} className="rounded-xl border border-slate-200 bg-slate-50 p-3.5 text-xs space-y-2">
                <div className="flex items-center justify-between">
                  <strong className="text-sm text-slate-900">{s.nume}</strong>
                  <span className="rounded-full bg-slate-900 px-2.5 py-0.5 font-bold text-white">
                    {ETICHETE_STARE_FACILITATE[s.stare] ?? s.stare}
                  </span>
                </div>
                <div>{s.descriereHarta}</div>
                <div className="flex flex-wrap gap-1.5">
                  {(['NORMAL', 'AGLOMERAT', 'PLIN'] as StareFacilitate[]).map((st) => (
                    <button
                      key={st}
                      type="button"
                      onClick={() => void handleActualizeazaSpital(s, st, 0)}
                      className="rounded-lg border border-slate-300 bg-white px-2.5 py-1 font-semibold hover:bg-slate-100"
                    >
                      Setează {ETICHETE_STARE_FACILITATE[st]}
                    </button>
                  ))}
                  <button
                    type="button"
                    onClick={() => void handleActualizeazaSpital(s, s.stare, -5)}
                    className="rounded-lg bg-amber-100 px-2.5 py-1 font-semibold text-amber-900"
                  >
                    -5 paturi libere
                  </button>
                  <button
                    type="button"
                    onClick={() => void handleActualizeazaSpital(s, s.stare, +5)}
                    className="rounded-lg bg-emerald-100 px-2.5 py-1 font-semibold text-emerald-900"
                  >
                    +5 paturi libere
                  </button>
                </div>
              </div>
            ))}
          </section>

          <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
            <h2 className="text-base font-bold text-slate-900">Cerere instituțională de resurse (prioritate separată)</h2>
            <form onSubmit={handleCerereInstitutionala} className="mt-3 space-y-3 text-sm">
              <select
                value={spitalSelId}
                onChange={(e) => setSpitalSelId(Number(e.target.value))}
                className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2"
              >
                {spitale.map((s) => (
                  <option key={s.id} value={s.id}>
                    {s.nume} ({s.judetCod})
                  </option>
                ))}
              </select>
              <textarea
                required
                rows={3}
                minLength={10}
                placeholder="Necesar resurse spital (fără date personale ale pacienților)"
                value={spitalDesc}
                onChange={(e) => setSpitalDesc(e.target.value)}
                className="w-full rounded-xl border border-slate-300 px-3 py-2"
              />
              <div className="grid grid-cols-2 gap-2">
                <select
                  value={spitalResId}
                  onChange={(e) => setSpitalResId(Number(e.target.value))}
                  className="rounded-xl border border-slate-300 bg-white px-3 py-2"
                >
                  {resurse.map((r) => (
                    <option key={r.id} value={r.id}>
                      {r.nume}
                    </option>
                  ))}
                </select>
                <input
                  type="number"
                  min={1}
                  value={spitalCant}
                  onChange={(e) => setSpitalCant(Number(e.target.value))}
                  className="rounded-xl border border-slate-300 px-3 py-2"
                />
              </div>
              <button type="submit" className="w-full rounded-xl bg-orange-700 py-2.5 text-sm font-semibold text-white">
                Trimite cerere instituțională
              </button>
            </form>
          </section>
        </div>
      )}

      {tab === 'inginer' && poateInginer && (
        <div className="grid gap-5 lg:grid-cols-2">
          <section className="space-y-3 rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
            <h2 className="text-base font-bold text-slate-900">Evaluare structurală clădiri &amp; adăposturi</h2>
            <form onSubmit={handleEvaluareCladire} className="space-y-2.5 text-sm">
              <input
                required
                placeholder="Adresa clădirii / adăpostului"
                value={evAdresa}
                onChange={(e) => setEvAdresa(e.target.value)}
                className="w-full rounded-xl border border-slate-300 px-3 py-2"
              />
              <div className="grid grid-cols-2 gap-2">
                <select
                  value={evJudet}
                  onChange={(e) => setEvJudet(e.target.value)}
                  className="rounded-xl border border-slate-300 bg-white px-3 py-2"
                >
                  {judete.map((j) => (
                    <option key={j.cod} value={j.cod}>
                      {j.cod} — {j.nume}
                    </option>
                  ))}
                </select>
                <select
                  value={evStare}
                  onChange={(e) => setEvStare(e.target.value as StareCladire)}
                  className="rounded-xl border border-slate-300 bg-white px-3 py-2"
                >
                  <option value="SIGURA">Sigură (verde)</option>
                  <option value="VERIFICARE">Verificare (galben)</option>
                  <option value="PERICULOASA">Periculoasă (roșu)</option>
                </select>
              </div>
              {adaposturi.length > 0 && (
                <select
                  value={evAdapostId}
                  onChange={(e) => setEvAdapostId(e.target.value ? Number(e.target.value) : '')}
                  className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs"
                >
                  <option value="">— Clădire generală (opțional leagă de un adăpost) —</option>
                  {adaposturi.map((a) => (
                    <option key={a.id} value={a.id}>
                      {a.nume} ({a.judetCod}) — stare curentă: {a.stareCladire ?? 'SIGURA'}
                    </option>
                  ))}
                </select>
              )}
              <textarea
                required
                rows={2}
                placeholder="Observații structurale (fisuri, stâlpi, recomandări)"
                value={evObs}
                onChange={(e) => setEvObs(e.target.value)}
                className="w-full rounded-xl border border-slate-300 px-3 py-2"
              />
              <button type="submit" className="w-full rounded-xl bg-slate-900 py-2 text-sm font-semibold text-white">
                Salvează evaluarea structurală
              </button>
            </form>
            <ul className="space-y-1.5 text-xs">
              {evaluari.map((e) => (
                <li key={e.id} className="rounded-xl border border-slate-200 bg-slate-50 p-2.5">
                  <div className="flex items-center justify-between font-bold">
                    <span>
                      {e.adresa} ({e.judetCod})
                    </span>
                    <span>{ETICHETE_STARE_CLADIRE[e.stare] ?? e.stare}</span>
                  </div>
                  <div className="text-slate-600">{e.observatii}</div>
                  <div className="text-[10px] text-slate-400">
                    Ing. {e.inginerNume} · {formateazaData(e.evaluataLa)}
                  </div>
                </li>
              ))}
            </ul>
          </section>

          <section className="space-y-3 rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
            <h2 className="text-base font-bold text-slate-900">Faza de refacere post-incident (pagube &amp; nevoi lungi)</h2>
            {incidente.length > 0 && (
              <form onSubmit={handleAdaugaPaguba} className="space-y-2.5 text-sm">
                <select
                  value={pgIncidentId}
                  onChange={(e) => setPgIncidentId(Number(e.target.value))}
                  className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2"
                >
                  {incidente.map((i) => (
                    <option key={i.id} value={i.id}>
                      #{i.id} {i.nume} ({i.stare})
                    </option>
                  ))}
                </select>
                <input
                  required
                  placeholder="Locație pagubă"
                  value={pgLocatie}
                  onChange={(e) => setPgLocatie(e.target.value)}
                  className="w-full rounded-xl border border-slate-300 px-3 py-2"
                />
                <input
                  required
                  placeholder="Descriere pagubă"
                  value={pgDesc}
                  onChange={(e) => setPgDesc(e.target.value)}
                  className="w-full rounded-xl border border-slate-300 px-3 py-2"
                />
                <input
                  required
                  placeholder="Nevoie pe termen lung (reconstrucție, utilități...)"
                  value={pgNevoie}
                  onChange={(e) => setPgNevoie(e.target.value)}
                  className="w-full rounded-xl border border-slate-300 px-3 py-2"
                />
                <button type="submit" className="w-full rounded-xl bg-emerald-700 py-2 text-sm font-semibold text-white">
                  Înregistrează evaluare refacere
                </button>
              </form>
            )}
            <ul className="space-y-1.5 text-xs">
              {pagube.map((p) => (
                <li key={p.id} className="rounded-xl border border-slate-200 bg-slate-50 p-2.5">
                  <div className="font-bold text-slate-900">
                    {p.locatie} ({p.judetCod}) — {p.incidentNume}
                  </div>
                  <div className="text-slate-700">{p.descriere}</div>
                  <div className="mt-0.5 font-semibold text-emerald-800">Nevoie termen lung: {p.nevoieTermenLung}</div>
                </li>
              ))}
            </ul>
          </section>
        </div>
      )}

      {tab === 'partener' && poatePartener && (
        <div className="space-y-5">
          {avertizari3W.length > 0 && (
            <div className="rounded-2xl border border-amber-300 bg-amber-50 p-4 text-xs space-y-1">
              <div className="font-bold text-amber-950">Avertizări 3W (suprapuneri &amp; zone neacoperite)</div>
              {avertizari3W.slice(0, 6).map((a, idx) => (
                <div key={idx} className={a.tip === 'SUPRAPUNERE' ? 'font-semibold text-red-800' : 'text-amber-900'}>
                  [{a.tip}] {a.mesaj}
                </div>
              ))}
            </div>
          )}

          <div className="grid gap-5 lg:grid-cols-2">
            <section className="space-y-3 rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <h2 className="text-base font-bold text-slate-900">Registru 3W (Cine face Ce și Unde)</h2>
              <form onSubmit={handleAdauga3W} className="space-y-2.5 text-sm">
                <div className="grid grid-cols-2 gap-2">
                  <select
                    value={wLocId}
                    onChange={(e) => setWLocId(Number(e.target.value))}
                    className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs"
                  >
                    {localitati.map((l) => (
                      <option key={l.id} value={l.id}>
                        {l.nume} ({l.judetCod})
                      </option>
                    ))}
                  </select>
                  <select
                    value={wResId}
                    onChange={(e) => setWResId(Number(e.target.value))}
                    className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs"
                  >
                    {resurse.map((r) => (
                      <option key={r.id} value={r.id}>
                        {r.nume}
                      </option>
                    ))}
                  </select>
                </div>
                <div className="grid grid-cols-2 gap-2">
                  <input type="date" value={wStart} onChange={(e) => setWStart(e.target.value)} className="rounded-xl border border-slate-300 px-3 py-1.5 text-xs" />
                  <input type="date" value={wSfarsit} onChange={(e) => setWSfarsit(e.target.value)} className="rounded-xl border border-slate-300 px-3 py-1.5 text-xs" />
                </div>
                <input
                  placeholder="Detalii intervenție (echipaj, program)"
                  value={wDetalii}
                  onChange={(e) => setWDetalii(e.target.value)}
                  className="w-full rounded-xl border border-slate-300 px-3 py-2 text-xs"
                />
                <button type="submit" className="w-full rounded-xl bg-slate-900 py-2 text-xs font-semibold text-white">
                  Înregistrează acoperire 3W
                </button>
              </form>
              <ul className="space-y-1.5 text-xs">
                {acoperiri.map((a) => (
                  <li key={a.id} className="rounded-xl bg-slate-50 px-3 py-2">
                    <strong>{a.organizatieNume}</strong> → {a.localitateNume} ({a.judetCod}) · <strong>{a.resursaNume}</strong>{' '}
                    ({a.dataStart} – {a.dataSfarsit})
                  </li>
                ))}
              </ul>
            </section>

            <section className="space-y-3 rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <h2 className="text-base font-bold text-slate-900">Revendicare cereri ONG (confidențialitate progresivă)</h2>
              <p className="text-xs text-slate-500">
                Cererile nerevendicate afișează doar zona aproximativă; adresa exactă și contactul se deblochează abia
                după revendicare (auditat).
              </p>
              <ul className="max-h-96 space-y-2 overflow-y-auto text-xs">
                {cereriPartener.map((c) => (
                  <li key={c.cerereId} className="rounded-xl border border-slate-200 bg-slate-50 p-3 space-y-1">
                    <div className="flex items-center justify-between gap-2">
                      <strong className="font-mono text-slate-900">
                        {c.codUrmarire} · {c.nivelUrgenta} ({c.nrPersoane} pers.)
                      </strong>
                      {c.revendicata ? (
                        <span className="rounded-full bg-indigo-100 px-2 py-0.5 font-semibold text-indigo-900">
                          Revendicată: {c.revendicataDeOrganizatie}
                        </span>
                      ) : (
                        <button
                          type="button"
                          onClick={() => void handleRevendica(c.cerereId)}
                          className="rounded-lg bg-orange-700 px-2.5 py-1 font-semibold text-white hover:bg-orange-800"
                        >
                          Revendică
                        </button>
                      )}
                    </div>
                    <div className="text-slate-700">{c.descriere}</div>
                    {c.adresaExacta ? (
                      <div className="rounded-lg bg-emerald-50 px-2 py-1 text-emerald-950">
                        <strong>Adresă deblocată:</strong> {c.adresaExacta}
                        {c.contactRaportor ? ` · Contact: ${c.contactRaportor}` : ''}
                      </div>
                    ) : (
                      <div className="text-slate-500">{c.zonaAproximativa} (adresa exactă protejată)</div>
                    )}
                    {c.revendicareId && (rol === 'COORDONATOR' || rol === 'ADMIN' || c.revendicataDeMine) && (
                      <button
                        type="button"
                        onClick={() => void handleAnuleazaRev(c.revendicareId!)}
                        className="text-[11px] font-semibold text-red-700 underline"
                      >
                        Anulează revendicarea
                      </button>
                    )}
                  </li>
                ))}
              </ul>
              {revendicari.length > 0 && (
                <div className="border-t border-slate-100 pt-2 text-[11px] text-slate-500">
                  Total revendicări înregistrate: {revendicari.length}
                </div>
              )}
            </section>
          </div>
        </div>
      )}

      {tab === 'protectie' && poateProtectie && (
        <div className="grid gap-5 lg:grid-cols-2">
          <section className="space-y-3 rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
            <h2 className="text-base font-bold text-slate-900">Persoane dispărute (acces controlat)</h2>
            <form onSubmit={handleRaporteazaDisparut} className="grid grid-cols-2 gap-2 text-xs">
              <input required placeholder="Nume complet" value={dispNume} onChange={(e) => setDispNume(e.target.value)} className="rounded-lg border border-slate-300 px-2.5 py-1.5" />
              <input required placeholder="Ultima locație" value={dispLoc} onChange={(e) => setDispLoc(e.target.value)} className="rounded-lg border border-slate-300 px-2.5 py-1.5" />
              <input required placeholder="Contact aparținător" value={dispContact} onChange={(e) => setDispContact(e.target.value)} className="rounded-lg border border-slate-300 px-2.5 py-1.5" />
              <select value={dispJudet} onChange={(e) => setDispJudet(e.target.value)} className="rounded-lg border border-slate-300 bg-white px-2.5 py-1.5">
                {judete.map((j) => (
                  <option key={j.cod} value={j.cod}>
                    {j.cod}
                  </option>
                ))}
              </select>
              <button type="submit" className="col-span-2 rounded-lg bg-slate-900 py-1.5 font-semibold text-white">
                Înregistrează persoană dispărută
              </button>
            </form>
            <ul className="space-y-1.5 text-xs">
              {disparuti.map((d) => (
                <li key={d.id} className="flex items-center justify-between rounded-lg bg-slate-50 px-3 py-2">
                  <div>
                    <strong>{d.numeComplet}</strong> ({d.judetCod}) — {d.ultimaLocatie} · Tel: {d.contactApartinator}
                  </div>
                  {d.stare === 'CAUTATA' ? (
                    <button
                      type="button"
                      onClick={() => void marcheazaDisparutGasit(d.id).then(() => incarca())}
                      className="rounded bg-emerald-700 px-2 py-1 font-semibold text-white"
                    >
                      Marchează găsit
                    </button>
                  ) : (
                    <span className="font-bold text-emerald-700">GĂSITĂ</span>
                  )}
                </li>
              ))}
            </ul>

            {(rol === 'COORDONATOR' || rol === 'ADMIN') && (
              <div className="border-t border-slate-100 pt-3 space-y-2">
                <h3 className="text-sm font-bold text-slate-900">Registrul persoanelor vulnerabile (contact prioritar)</h3>
                {vulnerabili.length === 0 ? (
                  <p className="text-xs text-slate-500">Nicio persoană înscrisă momentan.</p>
                ) : (
                  vulnerabili.map((v) => (
                    <div key={v.id} className="flex items-center justify-between rounded-lg bg-amber-50/70 px-3 py-2 text-xs">
                      <div>
                        <strong>{v.nume}</strong> ({v.judetCod}) · {v.telefon} — {v.nevoiSpeciale}
                      </div>
                      {v.contactata ? (
                        <span className="font-bold text-emerald-700">Contactată</span>
                      ) : (
                        <button
                          type="button"
                          onClick={() => void marcheazaVulnerabilContactat(v.id).then(() => incarca())}
                          className="rounded bg-orange-700 px-2 py-1 font-semibold text-white"
                        >
                          Contactat ✓
                        </button>
                      )}
                    </div>
                  ))
                )}
              </div>
            )}
          </section>

          <section className="space-y-3 rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
            <h2 className="text-base font-bold text-slate-900">Transport la evacuare &amp; Anunțuri oficiale</h2>
            <form onSubmit={handleAdaugaVehicul} className="grid grid-cols-2 gap-2 text-xs">
              <input required placeholder="Indicativ (ex. GL-EVAC-03)" value={vehInd} onChange={(e) => setVehInd(e.target.value)} className="rounded-lg border border-slate-300 px-2.5 py-1.5" />
              <input required placeholder="Șofer" value={vehSofer} onChange={(e) => setVehSofer(e.target.value)} className="rounded-lg border border-slate-300 px-2.5 py-1.5" />
              <input required placeholder="Telefon șofer" value={vehTel} onChange={(e) => setVehTel(e.target.value)} className="rounded-lg border border-slate-300 px-2.5 py-1.5" />
              <div className="flex gap-1">
                <input type="number" min={1} value={vehLocuri} onChange={(e) => setVehLocuri(Number(e.target.value))} className="w-16 rounded-lg border border-slate-300 px-2 py-1.5" />
                <select value={vehJudet} onChange={(e) => setVehJudet(e.target.value)} className="flex-1 rounded-lg border border-slate-300 bg-white px-2 py-1.5">
                  {judete.map((j) => (
                    <option key={j.cod} value={j.cod}>
                      {j.cod}
                    </option>
                  ))}
                </select>
              </div>
              <button type="submit" className="col-span-2 rounded-lg bg-slate-900 py-1.5 font-semibold text-white">
                Adaugă vehicul evacuare
              </button>
            </form>
            <ul className="space-y-1 text-xs">
              {vehicule.map((v) => (
                <li key={v.id} className="rounded-lg bg-slate-50 px-3 py-1.5">
                  <strong>{v.indicativ}</strong> ({v.judetCod}) — {v.locuriLibere}/{v.locuriTotale} locuri libere ·{' '}
                  {v.soferNume} ({v.soferTelefon})
                  {v.acceptaAnimale ? ' · Animale ✓' : ''}
                </li>
              ))}
            </ul>
            {potriviri.length > 0 && (
              <div className="rounded-lg bg-indigo-50 p-2.5 text-xs">
                <strong>Potriviri cereri EVACUARE:</strong>
                {potriviri.map((p) => (
                  <div key={p.cerereId}>
                    {p.codUrmarire} ({p.nrPersoane} pers.) → <strong>{p.vehiculIndicativ}</strong> ({p.locuriLibere} locuri)
                  </div>
                ))}
              </div>
            )}

            {(rol === 'COORDONATOR' || rol === 'ADMIN') && (
              <div className="border-t border-slate-100 pt-3 space-y-2">
                <div className="flex items-center justify-between">
                  <h3 className="text-sm font-bold text-slate-900">Publică anunț oficial / Sync Meteo</h3>
                  <button
                    type="button"
                    onClick={() =>
                      void sincronizeazaAvertizariMeteo()
                        .then((m) => setMesaj(`Avertizări meteo actualizate (${m.length} active).`))
                        .catch((err) => setEroare(extrageMesajEroare(err)))
                    }
                    className="rounded-lg border border-sky-300 bg-sky-50 px-2.5 py-1 text-xs font-semibold text-sky-900"
                  >
                    Sync Meteo
                  </button>
                </div>
                <form onSubmit={handlePublicaAnunt} className="space-y-2 text-xs">
                  <input required placeholder="Titlu anunț oficial" value={anTitlu} onChange={(e) => setAnTitlu(e.target.value)} className="w-full rounded-lg border border-slate-300 px-2.5 py-1.5" />
                  <div className="grid grid-cols-2 gap-2">
                    <select value={anCat} onChange={(e) => setAnCat(e.target.value as CategorieAnunt)} className="rounded-lg border border-slate-300 bg-white px-2 py-1.5">
                      <option value="ADAPOSTIRE_PE_LOC">Adăpostire pe loc (chimic)</option>
                      <option value="REFUGIATI">Refugiați</option>
                      <option value="METEO">Avertizare meteo</option>
                      <option value="EVACUARE">Evacuare</option>
                      <option value="GENERAL">General</option>
                    </select>
                    <select value={anLimba} onChange={(e) => setAnLimba(e.target.value)} className="rounded-lg border border-slate-300 bg-white px-2 py-1.5">
                      <option value="RO">Română (RO)</option>
                      <option value="EN">English (EN)</option>
                      <option value="UA">Українська (UA)</option>
                      <option value="HU">Magyar (HU)</option>
                    </select>
                  </div>
                  <textarea required rows={2} placeholder="Conținut oficial..." value={anContinut} onChange={(e) => setAnContinut(e.target.value)} className="w-full rounded-lg border border-slate-300 px-2.5 py-1.5" />
                  <button type="submit" className="w-full rounded-lg bg-orange-700 py-1.5 font-semibold text-white">
                    Publică anunț oficial
                  </button>
                </form>
              </div>
            )}
          </section>
        </div>
      )}
    </div>
  );
}
