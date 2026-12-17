import { useEffect, useState, type FormEvent } from 'react';
import {
  adaugaMarcajSiguranta,
  creeazaOfertaDonatie,
  getAnunturiOficiale,
  getAvertizariMeteo,
  getFacilitati,
  getJudete,
  getMarcajeSiguranta,
  getNevoiPublice,
  getResurse,
  inscrieVulnerabil,
} from '../api/endpoints';
import { extrageMesajEroare } from '../api/client';
import type {
  AnuntOficialDto,
  AvertizareMeteoDto,
  FacilitateDto,
  JudetDto,
  MarcajSigurantaDto,
  NevoieVerificataDto,
  ResursaDto,
} from '../types/api';
import {
  COORDONATE_JUDETE,
  ETICHETE_CATEGORIE_ANUNT,
  ETICHETE_STARE_FACILITATE,
  ETICHETE_TIP_FACILITATE,
  formateazaData,
  urlNavigareHarti,
} from '../utils/format';

type TabPublic = 'anunturi' | 'nevoi' | 'siguranta' | 'facilitati';

export function PortalPublicEtapa6Page() {
  const [tab, setTab] = useState<TabPublic>('anunturi');
  const [judete, setJudete] = useState<JudetDto[]>([]);
  const [resurse, setResurse] = useState<ResursaDto[]>([]);
  const [filtruJudet, setFiltruJudet] = useState('');

  const [anunturi, setAnunturi] = useState<AnuntOficialDto[]>([]);
  const [meteo, setMeteo] = useState<AvertizareMeteoDto[]>([]);
  const [nevoi, setNevoi] = useState<NevoieVerificataDto[]>([]);
  const [facilitati, setFacilitati] = useState<FacilitateDto[]>([]);
  const [marcaje, setMarcaje] = useState<MarcajSigurantaDto[]>([]);
  const [cautareMarcaj, setCautareMarcaj] = useState('');

  const [mesaj, setMesaj] = useState<string | null>(null);
  const [eroare, setEroare] = useState<string | null>(null);

  // Formular marcaj „Sunt în siguranță”
  const [sigNume, setSigNume] = useState('');
  const [sigLoc, setSigLoc] = useState('');
  const [sigJudet, setSigJudet] = useState('GL');
  const [sigMesaj, setSigMesaj] = useState('Sunt în siguranță.');

  // Formular înscriere registru vulnerabili
  const [vulnNume, setVulnNume] = useState('');
  const [vulnAdresa, setVulnAdresa] = useState('');
  const [vulnTel, setVulnTel] = useState('');
  const [vulnNevoi, setVulnNevoi] = useState('');
  const [vulnJudet, setVulnJudet] = useState('GL');
  const [vulnGdpr, setVulnGdpr] = useState(false);

  // Formular ofertă donație (separată de nevoile verificate)
  const [ofNume, setOfNume] = useState('');
  const [ofContact, setOfContact] = useState('');
  const [ofResursa, setOfResursa] = useState<number | ''>('');
  const [ofCantitate, setOfCantitate] = useState(20);
  const [ofJudet, setOfJudet] = useState('GL');
  const [ofObs, setOfObs] = useState('');

  useEffect(() => {
    void Promise.all([getJudete(), getResurse()]).then(([j, r]) => {
      setJudete(j);
      setResurse(r);
      if (r.length > 0) setOfResursa(r[0].id);
    });
  }, []);

  useEffect(() => {
    const j = filtruJudet || undefined;
    void Promise.all([
      getAnunturiOficiale({ judet: j }).then(setAnunturi),
      getAvertizariMeteo(j).then(setMeteo),
      getNevoiPublice(j).then(setNevoi),
      getFacilitati({ judet: j }).then(setFacilitati),
      getMarcajeSiguranta(cautareMarcaj || undefined).then(setMarcaje),
    ]).catch((err) => setEroare(extrageMesajEroare(err)));
  }, [filtruJudet, cautareMarcaj]);

  const trimiteMarcaj = async (e: FormEvent) => {
    e.preventDefault();
    setEroare(null);
    setMesaj(null);
    try {
      const creat = await adaugaMarcajSiguranta({
        nume: sigNume,
        localitate: sigLoc,
        judetCod: sigJudet,
        mesaj: sigMesaj,
      });
      setMarcaje((prev) => [creat, ...prev]);
      setSigNume('');
      setSigLoc('');
      setMesaj('Marcajul „Sunt în siguranță” a fost publicat.');
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    }
  };

  const trimiteVulnerabil = async (e: FormEvent) => {
    e.preventDefault();
    setEroare(null);
    setMesaj(null);
    try {
      const coord = COORDONATE_JUDETE[vulnJudet] ?? [45.43, 28.0];
      await inscrieVulnerabil({
        nume: vulnNume,
        adresa: vulnAdresa,
        telefon: vulnTel,
        nevoiSpeciale: vulnNevoi,
        latitudine: coord[0],
        longitudine: coord[1],
        judetCod: vulnJudet,
        consimtamantGdpr: vulnGdpr,
      });
      setVulnNume('');
      setVulnAdresa('');
      setVulnTel('');
      setVulnNevoi('');
      setVulnGdpr(false);
      setMesaj('Înscrierea în registrul persoanelor vulnerabile a fost salvată. Coordonatorii vă vor contacta cu prioritate la incidente.');
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    }
  };

  const trimiteOferta = async (e: FormEvent) => {
    e.preventDefault();
    if (!ofResursa) return;
    setEroare(null);
    setMesaj(null);
    try {
      await creeazaOfertaDonatie({
        donatorNume: ofNume,
        donatorContact: ofContact,
        resursaId: Number(ofResursa),
        cantitate: ofCantitate,
        judetCod: ofJudet,
        observatii: ofObs || undefined,
      });
      setOfNume('');
      setOfContact('');
      setOfObs('');
      setMesaj('Oferta de donație a fost înregistrată separat de lista nevoilor verificate. Coordonatorii vă vor contacta pentru programarea intervalului orar.');
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    }
  };

  return (
    <div className="mx-auto max-w-5xl space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Informații oficiale, Nevoi publice &amp; Siguranță</h1>
          <p className="text-sm text-slate-600">
            Anunțuri oficiale, avertizări meteo, ce resurse lipsesc real, marcaje „Sunt în siguranță” și facilități critice.
          </p>
        </div>
        <select
          aria-label="Filtrează după județ"
          value={filtruJudet}
          onChange={(e) => setFiltruJudet(e.target.value)}
          className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs font-semibold"
        >
          <option value="">Toate județele</option>
          {judete.map((j) => (
            <option key={j.cod} value={j.cod}>
              {j.cod} — {j.nume}
            </option>
          ))}
        </select>
      </div>

      <div className="flex flex-wrap gap-2">
        {(
          [
            ['anunturi', 'Anunțuri & Meteo'],
            ['nevoi', 'De ce avem nevoie & Donații'],
            ['siguranta', 'Sunt în siguranță & Vulnerabili'],
            ['facilitati', 'Facilități critice'],
          ] as [TabPublic, string][]
        ).map(([k, label]) => (
          <button
            key={k}
            type="button"
            onClick={() => setTab(k)}
            className={`rounded-xl px-4 py-2 text-xs font-semibold transition ${
              tab === k ? 'bg-slate-900 text-white' : 'border border-slate-300 bg-white text-slate-700 hover:bg-slate-50'
            }`}
          >
            {label}
          </button>
        ))}
      </div>

      {mesaj && <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-900">{mesaj}</div>}
      {eroare && <div className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">{eroare}</div>}

      {tab === 'anunturi' && (
        <div className="grid gap-5 lg:grid-cols-2">
          <section className="space-y-3 rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
            <h2 className="text-base font-bold text-slate-900">Anunțuri oficiale publice</h2>
            {anunturi.length === 0 ? (
              <p className="text-sm text-slate-500">Nu există anunțuri active pentru filtrul ales.</p>
            ) : (
              anunturi.map((a) => (
                <article key={a.id} className="rounded-xl border border-slate-200 bg-slate-50 p-3.5 text-sm">
                  <div className="flex flex-wrap items-center gap-2 text-xs">
                    <span className="rounded-full bg-slate-900 px-2 py-0.5 font-semibold text-white">
                      {ETICHETE_CATEGORIE_ANUNT[a.categorie] ?? a.categorie}
                    </span>
                    <span className="rounded-full bg-white px-2 py-0.5 font-semibold text-slate-700 ring-1 ring-slate-200">
                      {a.limba}
                    </span>
                    {a.judetCod && <span className="font-semibold text-slate-600">Jud. {a.judetCod}</span>}
                    <span className="ml-auto text-slate-400">{formateazaData(a.publicatLa)}</span>
                  </div>
                  <h3 className="mt-2 font-bold text-slate-900">{a.titlu}</h3>
                  <p className="mt-1 text-slate-700">{a.continut}</p>
                </article>
              ))
            )}
          </section>

          <section className="space-y-3 rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
            <h2 className="text-base font-bold text-slate-900">Avertizări meteo publice</h2>
            {meteo.length === 0 ? (
              <p className="text-sm text-slate-500">Nicio avertizare meteo activă momentan.</p>
            ) : (
              meteo.map((m) => (
                <div
                  key={m.id}
                  className={`rounded-xl border p-3.5 text-sm ${
                    m.codCuloare === 'ROSU'
                      ? 'border-red-300 bg-red-50'
                      : m.codCuloare === 'PORTOCALIU'
                        ? 'border-orange-300 bg-orange-50'
                        : 'border-amber-300 bg-amber-50'
                  }`}
                >
                  <div className="flex items-center justify-between text-xs font-bold">
                    <span>
                      Cod {m.codCuloare} — {m.judetNume} ({m.judetCod})
                    </span>
                    <span className="font-normal text-slate-600">{m.sursa}</span>
                  </div>
                  <div className="mt-1 font-semibold text-slate-900">{m.fenomen}</div>
                  <p className="mt-1 text-xs text-slate-700">{m.mesaj}</p>
                  <p className="mt-1.5 text-xs font-semibold text-slate-800">Pregătire stocuri: {m.recomandareStoc}</p>
                </div>
              ))
            )}
          </section>
        </div>
      )}

      {tab === 'nevoi' && (
        <div className="grid gap-5 lg:grid-cols-2">
          <section className="space-y-3 rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
            <h2 className="text-base font-bold text-slate-900">Nevoi verificate („De ce avem nevoie”)</h2>
            <p className="text-xs text-slate-500">
              Calculat automat din stocurile reale și cererile active. Eticheta <strong>STOP donații</strong> previne
              blocarea depozitelor cu produse aflate deja în exces.
            </p>
            <div className="space-y-2">
              {nevoi.map((n) => (
                <div
                  key={n.resursaId}
                  className={`rounded-xl border p-3 text-xs ${
                    n.statusDonatie === 'STOP_DONATII'
                      ? 'border-red-300 bg-red-50'
                      : n.statusDonatie === 'URGENT'
                        ? 'border-orange-300 bg-orange-50'
                        : 'border-slate-200 bg-slate-50'
                  }`}
                >
                  <div className="flex items-center justify-between gap-2">
                    <strong className="text-sm text-slate-900">{n.resursaNume}</strong>
                    <span
                      className={`rounded-full px-2.5 py-0.5 font-bold ${
                        n.statusDonatie === 'STOP_DONATII'
                          ? 'bg-red-700 text-white'
                          : n.statusDonatie === 'URGENT'
                            ? 'bg-orange-700 text-white'
                            : 'bg-slate-200 text-slate-800'
                      }`}
                    >
                      {n.statusDonatie === 'STOP_DONATII'
                        ? 'STOP DONAȚII'
                        : n.statusDonatie === 'URGENT'
                          ? 'NEVOIE URGENTĂ'
                          : `${n.procentAcoperire}% stoc`}
                    </span>
                  </div>
                  <p className="mt-1 text-slate-700">{n.mesajPublic}</p>
                  <div className="mt-1 text-[11px] text-slate-500">
                    Stoc actual: {n.stocActual} {n.unitateMasura} · Cerut activ: {n.cerutActiv} {n.unitateMasura}
                  </div>
                </div>
              ))}
            </div>
          </section>

          <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
            <h2 className="text-base font-bold text-slate-900">Trimite o ofertă de donație (separată de nevoi)</h2>
            <p className="mt-1 text-xs text-slate-500">
              Ofertele nu modifică stocurile automat; coordonatorii le corelează cu nevoile reale și stabilesc intervalul
              orar de livrare.
            </p>
            <form onSubmit={trimiteOferta} className="mt-3 space-y-3 text-sm">
              <input
                required
                placeholder="Numele tău / organizației"
                value={ofNume}
                onChange={(e) => setOfNume(e.target.value)}
                className="w-full rounded-xl border border-slate-300 px-3 py-2"
              />
              <input
                required
                placeholder="Telefon sau email contact"
                value={ofContact}
                onChange={(e) => setOfContact(e.target.value)}
                className="w-full rounded-xl border border-slate-300 px-3 py-2"
              />
              <div className="grid grid-cols-2 gap-2">
                <select
                  value={ofResursa}
                  onChange={(e) => setOfResursa(Number(e.target.value))}
                  className="rounded-xl border border-slate-300 bg-white px-3 py-2"
                >
                  {resurse.map((r) => (
                    <option key={r.id} value={r.id}>
                      {r.nume} ({r.unitateMasura})
                    </option>
                  ))}
                </select>
                <input
                  type="number"
                  min={1}
                  value={ofCantitate}
                  onChange={(e) => setOfCantitate(Number(e.target.value))}
                  className="rounded-xl border border-slate-300 px-3 py-2"
                />
              </div>
              <select
                value={ofJudet}
                onChange={(e) => setOfJudet(e.target.value)}
                className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2"
              >
                {judete.map((j) => (
                  <option key={j.cod} value={j.cod}>
                    {j.cod} — {j.nume}
                  </option>
                ))}
              </select>
              <textarea
                rows={2}
                placeholder="Observații (disponibilitate transport, ambalare...)"
                value={ofObs}
                onChange={(e) => setOfObs(e.target.value)}
                className="w-full rounded-xl border border-slate-300 px-3 py-2"
              />
              <button
                type="submit"
                className="w-full rounded-xl bg-orange-700 py-2.5 text-sm font-semibold text-white hover:bg-orange-800"
              >
                Înregistrează oferta de donație
              </button>
            </form>
          </section>
        </div>
      )}

      {tab === 'siguranta' && (
        <div className="grid gap-5 lg:grid-cols-2">
          <section className="space-y-3 rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
            <h2 className="text-base font-bold text-slate-900">„Sunt în siguranță” (marcaj public minimal)</h2>
            <form onSubmit={trimiteMarcaj} className="space-y-2.5 text-sm">
              <input
                required
                placeholder="Numele tău"
                value={sigNume}
                onChange={(e) => setSigNume(e.target.value)}
                className="w-full rounded-xl border border-slate-300 px-3 py-2"
              />
              <div className="grid grid-cols-2 gap-2">
                <input
                  required
                  placeholder="Localitate"
                  value={sigLoc}
                  onChange={(e) => setSigLoc(e.target.value)}
                  className="rounded-xl border border-slate-300 px-3 py-2"
                />
                <select
                  value={sigJudet}
                  onChange={(e) => setSigJudet(e.target.value)}
                  className="rounded-xl border border-slate-300 bg-white px-3 py-2"
                >
                  {judete.map((j) => (
                    <option key={j.cod} value={j.cod}>
                      {j.cod} — {j.nume}
                    </option>
                  ))}
                </select>
              </div>
              <input
                required
                placeholder="Mesaj scurt (ex. Suntem bine la Școala 28)"
                value={sigMesaj}
                onChange={(e) => setSigMesaj(e.target.value)}
                className="w-full rounded-xl border border-slate-300 px-3 py-2"
              />
              <button
                type="submit"
                className="w-full rounded-xl bg-emerald-700 py-2 text-sm font-semibold text-white hover:bg-emerald-800"
              >
                Confirmă „Sunt în siguranță”
              </button>
            </form>

            <div className="pt-2">
              <input
                type="search"
                placeholder="Caută o persoană după nume sau localitate..."
                value={cautareMarcaj}
                onChange={(e) => setCautareMarcaj(e.target.value)}
                className="w-full rounded-xl border border-slate-300 px-3 py-2 text-xs"
              />
              <ul className="mt-2 max-h-60 space-y-1.5 overflow-y-auto text-xs">
                {marcaje.map((m) => (
                  <li key={m.id} className="rounded-lg bg-emerald-50/70 px-3 py-2">
                    <div className="flex justify-between font-bold text-emerald-950">
                      <span>
                        {m.nume} ({m.localitate}, {m.judetCod})
                      </span>
                      <span className="font-normal text-slate-500">{formateazaData(m.creatLa)}</span>
                    </div>
                    <div className="text-slate-700">{m.mesaj}</div>
                  </li>
                ))}
              </ul>
            </div>
          </section>

          <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
            <h2 className="text-base font-bold text-slate-900">Registrul persoanelor vulnerabile (GDPR)</h2>
            <p className="mt-1 text-xs text-slate-500">
              Persoanele înscrise cu consimțământ explicit (vârstnici singuri, dependenți de oxigen/dializă, mobilitate
              redusă) sunt contactate primele la declararea unui incident în zona lor.
            </p>
            <form onSubmit={trimiteVulnerabil} className="mt-3 space-y-2.5 text-sm">
              <input
                required
                placeholder="Nume complet"
                value={vulnNume}
                onChange={(e) => setVulnNume(e.target.value)}
                className="w-full rounded-xl border border-slate-300 px-3 py-2"
              />
              <input
                required
                placeholder="Adresă completă"
                value={vulnAdresa}
                onChange={(e) => setVulnAdresa(e.target.value)}
                className="w-full rounded-xl border border-slate-300 px-3 py-2"
              />
              <div className="grid grid-cols-2 gap-2">
                <input
                  required
                  placeholder="Telefon (07...)"
                  value={vulnTel}
                  onChange={(e) => setVulnTel(e.target.value)}
                  className="rounded-xl border border-slate-300 px-3 py-2"
                />
                <select
                  value={vulnJudet}
                  onChange={(e) => setVulnJudet(e.target.value)}
                  className="rounded-xl border border-slate-300 bg-white px-3 py-2"
                >
                  {judete.map((j) => (
                    <option key={j.cod} value={j.cod}>
                      {j.cod} — {j.nume}
                    </option>
                  ))}
                </select>
              </div>
              <input
                required
                placeholder="Nevoi speciale (ex. aparat oxigen, scaun rulant, insulină)"
                value={vulnNevoi}
                onChange={(e) => setVulnNevoi(e.target.value)}
                className="w-full rounded-xl border border-slate-300 px-3 py-2"
              />
              <label className="flex items-start gap-2 text-xs text-slate-700 cursor-pointer">
                <input
                  type="checkbox"
                  checked={vulnGdpr}
                  onChange={(e) => setVulnGdpr(e.target.checked)}
                  className="mt-0.5 h-4 w-4 rounded"
                />
                <span>
                  Îmi dau consimțământul explicit pentru stocarea acestor date în scopul contactării prioritare în
                  situații de urgență.
                </span>
              </label>
              <button
                type="submit"
                disabled={!vulnGdpr}
                className="w-full rounded-xl bg-slate-900 py-2.5 text-sm font-semibold text-white hover:bg-slate-800 disabled:opacity-50"
              >
                Înscrie în registrul prioritar
              </button>
            </form>
          </section>
        </div>
      )}

      {tab === 'facilitati' && (
        <section className="grid gap-3 sm:grid-cols-2">
          {facilitati.map((f) => (
            <div key={f.id} className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm text-xs space-y-1.5">
              <div className="flex items-center justify-between gap-2">
                <span className="rounded-full bg-indigo-100 px-2.5 py-0.5 font-bold text-indigo-900">
                  {ETICHETE_TIP_FACILITATE[f.tip] ?? f.tip}
                </span>
                <span
                  className={`rounded-full px-2.5 py-0.5 font-bold ${
                    f.stare === 'NORMAL'
                      ? 'bg-emerald-100 text-emerald-800'
                      : f.stare === 'AGLOMERAT'
                        ? 'bg-amber-100 text-amber-900'
                        : 'bg-red-100 text-red-800'
                  }`}
                >
                  {ETICHETE_STARE_FACILITATE[f.stare] ?? f.stare}
                </span>
              </div>
              <div className="text-sm font-bold text-slate-900">{f.nume}</div>
              <div className="text-slate-600">
                {f.adresa} ({f.judetCod}) · Program: {f.program}
              </div>
              <div className="font-semibold text-slate-800">{f.descriereHarta}</div>
              <div className="flex items-center justify-between pt-1">
                <span className="text-slate-500">{f.contact ? `Tel: ${f.contact}` : ''}</span>
                <a
                  href={urlNavigareHarti(f.latitudine, f.longitudine)}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="font-semibold text-orange-700 hover:underline"
                >
                  Navighează →
                </a>
              </div>
            </div>
          ))}
        </section>
      )}
    </div>
  );
}
