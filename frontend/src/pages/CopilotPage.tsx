import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import {
  cautaProceduriRag,
  dezactiveazaDocumentRag,
  evalueazaRag,
  getDocumenteRag,
  getIncidente,
  getRapoartePostIncident,
  getStatusAi,
  incarcaDocumentRag,
  intreabaCopilot,
  salveazaRaportPostIncident,
} from '../api/endpoints';
import { extrageMesajEroare } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { ButonFeedbackAi } from '../components/ButonFeedbackAi';
import { Grivei } from '../components/Grivei';
import type {
  CategorieDocument,
  CopilotRaspunsDto,
  DocumentOficialDto,
  FragmentProceduraDto,
  IncidentDto,
  RaportPostIncidentDto,
  RezultatEvaluareRagDto,
  StatusAiDto,
} from '../types/api';
import { formateazaData } from '../utils/format';

const INTREBARI_EXEMPLU = [
  'Care e procedura de evacuare a unui cămin de bătrâni?',
  'Avem destulă apă la adăpost conform normelor?',
  'Care sunt cererile critice din coadă și câți voluntari sunt disponibili?',
  'Ce echipament trebuie pentru evacuare din zonă inundată?',
];

export function CopilotPage() {
  const { utilizator } = useAuth();
  const esteAdmin = utilizator?.rol === 'ADMIN';

  const [statusAi, setStatusAi] = useState<StatusAiDto | null>(null);
  const [intrebare, setIntrebare] = useState('');
  const [raspuns, setRaspuns] = useState<CopilotRaspunsDto | null>(null);
  const [seGandește, setSeGandeste] = useState(false);

  // Proceduri RAG
  const [documente, setDocumente] = useState<DocumentOficialDto[]>([]);
  const [cautareRag, setCautareRag] = useState('');
  const [fragmenteRag, setFragmenteRag] = useState<FragmentProceduraDto[]>([]);
  const [evaluare, setEvaluare] = useState<RezultatEvaluareRagDto | null>(null);

  // Formular ADMIN încărcare document oficial
  const [docCod, setDocCod] = useState('');
  const [docTitlu, setDocTitlu] = useState('');
  const [docSursa, setDocSursa] = useState('');
  const [docCat, setDocCat] = useState<CategorieDocument>('PROCEDURA_ISU');
  const [docContinut, setDocContinut] = useState('');
  const [salveazaDoc, setSalveazaDoc] = useState(false);

  // Rapoarte post-incident
  const [incidente, setIncidente] = useState<IncidentDto[]>([]);
  const [rapoarte, setRapoarte] = useState<RaportPostIncidentDto[]>([]);
  const [incId, setIncId] = useState<number | ''>('');
  const [ceAMers, setCeAMers] = useState('');
  const [ceNuAMers, setCeNuAMers] = useState('');
  const [ceSchimbam, setCeSchimbam] = useState('');
  const [salveazaRaport, setSalveazaRaport] = useState(false);

  const [eroare, setEroare] = useState<string | null>(null);
  const [mesaj, setMesaj] = useState<string | null>(null);

  const incarcaDate = useCallback(async () => {
    try {
      const [st, docs, raps, incs] = await Promise.all([
        getStatusAi(),
        getDocumenteRag(),
        getRapoartePostIncident(),
        getIncidente(),
      ]);
      setStatusAi(st);
      setDocumente(docs);
      setRapoarte(raps);
      setIncidente(incs);
      if (incs.length > 0 && incId === '') {
        setIncId(incs[0].id);
      }
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    }
  }, [incId]);

  useEffect(() => {
    void incarcaDate();
  }, [incarcaDate]);

  const trimiteIntrebare = async (text: string) => {
    const q = text.trim();
    if (!q) return;
    setIntrebare(q);
    setSeGandeste(true);
    setEroare(null);
    try {
      const rez = await intreabaCopilot(q);
      setRaspuns(rez);
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    } finally {
      setSeGandeste(false);
    }
  };

  const handleSubmitCopilot = (e: FormEvent) => {
    e.preventDefault();
    void trimiteIntrebare(intrebare);
  };

  const handleCautaProceduri = async (e: FormEvent) => {
    e.preventDefault();
    if (!cautareRag.trim()) return;
    setEroare(null);
    try {
      const rez = await cautaProceduriRag(cautareRag.trim());
      setFragmenteRag(rez);
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    }
  };

  const handleRuleazaEvaluare = async () => {
    setEroare(null);
    try {
      setEvaluare(await evalueazaRag());
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    }
  };

  const handleIncarcaDoc = async (e: FormEvent) => {
    e.preventDefault();
    setSalveazaDoc(true);
    setEroare(null);
    setMesaj(null);
    try {
      const creat = await incarcaDocumentRag({
        codDocument: docCod,
        titlu: docTitlu,
        sursa: docSursa,
        categorie: docCat,
        continut: docContinut,
      });
      setMesaj(`Documentul oficial ${creat.codDocument} a fost indexat (${creat.numarFragmente} fragmente).`);
      setDocCod('');
      setDocTitlu('');
      setDocSursa('');
      setDocContinut('');
      await incarcaDate();
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    } finally {
      setSalveazaDoc(false);
    }
  };

  const handleSalveazaRaport = async (e: FormEvent) => {
    e.preventDefault();
    if (incId === '') return;
    setSalveazaRaport(true);
    setEroare(null);
    setMesaj(null);
    try {
      const r = await salveazaRaportPostIncident(incId, { ceAMers, ceNuAMers, ceSchimbam });
      setMesaj(`Raportul post-incident pentru „${r.incidentNume}” a fost anonimizat și indexat (retenție 90 zile).`);
      setCeAMers('');
      setCeNuAMers('');
      setCeSchimbam('');
      await incarcaDate();
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    } finally {
      setSalveazaRaport(false);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Grivei vorbește — Copilot &amp; Proceduri RAG</h1>
          <p className="text-xs text-slate-500">
            Asistent strict doar-citire: combină datele reale (coadă, stocuri, voluntari) cu procedurile oficiale ISU/DSU
            și lecțiile post-incident, întotdeauna cu citare. Nu modifică și nu alocă nimic automat.
          </p>
        </div>
        {statusAi && (
          <div className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-xs text-slate-700 shadow-xs">
            <span className="font-bold text-slate-900">Furnizor AI:</span>{' '}
            <span
              className={`rounded-full px-2 py-0.5 font-semibold ${
                statusAi.llmExternActiv ? 'bg-purple-100 text-purple-800' : 'bg-slate-100 text-slate-700'
              }`}
            >
              {statusAi.furnizor} ({statusAi.model})
            </span>{' '}
            · Apeluri azi: {statusAi.apeluriAzi}/{statusAi.bugetZilnic}
          </div>
        )}
      </div>

      {mesaj && (
        <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-800">
          {mesaj}
        </div>
      )}
      {eroare && (
        <Grivei ipostaza="calm" ton="calm" compact dimensiune="mic" titlu="Atenție Copilot / RAG" mesaj={eroare} />
      )}

      {/* Copilot de dispecerat */}
      <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
        <h2 className="text-base font-bold text-slate-900">Copilot de dispecerat (doar citire)</h2>
        <div className="mt-2 flex flex-wrap gap-1.5">
          {INTREBARI_EXEMPLU.map((ex) => (
            <button
              key={ex}
              type="button"
              onClick={() => void trimiteIntrebare(ex)}
              className="rounded-full border border-slate-200 bg-slate-50 px-3 py-1 text-[11px] font-medium text-slate-700 hover:border-orange-300 hover:bg-orange-50 hover:text-orange-900"
            >
              {ex}
            </button>
          ))}
        </div>

        <form onSubmit={handleSubmitCopilot} className="mt-3 flex gap-2">
          <input
            type="text"
            value={intrebare}
            onChange={(e) => setIntrebare(e.target.value)}
            placeholder="Întreabă despre proceduri ISU/DSU, stocuri conform normelor, coadă sau incidente trecute..."
            className="flex-1 rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm"
          />
          <button
            type="submit"
            disabled={seGandește || !intrebare.trim()}
            className="rounded-xl bg-orange-700 px-5 py-2.5 text-sm font-semibold text-white hover:bg-orange-800 disabled:opacity-50"
          >
            {seGandește ? 'Caut surse...' : 'Întreabă'}
          </button>
        </form>

        {raspuns && (
          <div className="mt-4 space-y-3 rounded-2xl border border-slate-200 bg-slate-50/70 p-4">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="flex flex-wrap items-center gap-1.5 text-[11px]">
                <span className="rounded-full bg-slate-900 px-2.5 py-0.5 font-semibold text-white">
                  {raspuns.furnizor}
                </span>
                {raspuns.instrumenteFolosite.map((inst) => (
                  <span
                    key={inst}
                    className="rounded-full bg-indigo-100 px-2 py-0.5 font-semibold text-indigo-800"
                  >
                    tool: {inst}
                  </span>
                ))}
                {raspuns.promptInjectionDetectat && (
                  <span className="rounded-full bg-red-100 px-2 py-0.5 font-bold text-red-800">
                    Tentativă prompt injection blocată
                  </span>
                )}
              </div>
              <ButonFeedbackAi tipSugestie="COPILOT" eticheta="Răspuns util?" />
            </div>

            <div className="whitespace-pre-line text-sm leading-relaxed text-slate-800">{raspuns.raspuns}</div>

            {raspuns.citari.length > 0 && (
              <div className="border-t border-slate-200 pt-2.5">
                <div className="text-[11px] font-bold uppercase tracking-wide text-slate-500">
                  Surse și citări verificate ({raspuns.citari.length})
                </div>
                <ul className="mt-1.5 space-y-1 text-xs">
                  {raspuns.citari.map((c, idx) => (
                    <li
                      key={`${c.cod}-${idx}`}
                      className="rounded-lg border border-slate-200 bg-white px-2.5 py-1.5 text-slate-700"
                    >
                      <span className="font-mono font-bold text-orange-800">[{c.cod}]</span>{' '}
                      <span className="font-semibold">{c.titlu}</span> — {c.sectiune}{' '}
                      <span className="text-slate-400">({c.sursa})</span>
                    </li>
                  ))}
                </ul>
              </div>
            )}

            {raspuns.linkuri.length > 0 && (
              <div className="flex flex-wrap gap-2 pt-1">
                {raspuns.linkuri.map((l) => (
                  <Link
                    key={l.ruta}
                    to={l.ruta}
                    className="rounded-lg border border-orange-300 bg-white px-3 py-1 text-xs font-semibold text-orange-800 hover:bg-orange-50"
                  >
                    {l.eticheta} →
                  </Link>
                ))}
              </div>
            )}
          </div>
        )}
      </section>

      {/* Bază de proceduri oficiale RAG + Evaluare calitate */}
      <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
        <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-100 pb-3">
          <div>
            <h2 className="text-base font-bold text-slate-900">
              Documente oficiale RAG ({documente.filter((d) => d.activ).length} active)
            </h2>
            <p className="text-xs text-slate-500">
              Căutarea clasică / hibridă funcționează și fără cheie API. Încărcarea de proceduri noi este permisă doar
              administratorilor.
            </p>
          </div>
          <button
            type="button"
            onClick={() => void handleRuleazaEvaluare()}
            className="rounded-xl border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
          >
            Rulează test de calitate RAG
          </button>
        </div>

        {evaluare && (
          <div className="mt-3 rounded-xl border border-emerald-200 bg-emerald-50/70 p-3 text-xs">
            <div className="font-bold text-emerald-900">
              Evaluare RAG: {evaluare.corecte}/{evaluare.totalIntrebari} corecte ({evaluare.acurateteProcent}%)
            </div>
            <ul className="mt-1.5 space-y-1 text-emerald-950">
              {evaluare.detalii.map((d, i) => (
                <li key={i}>
                  {d.corect ? '✓' : '✕'} „{d.intrebare}” → așteptat:{' '}
                  <span className="font-mono">{d.codAsteptat ?? 'NU_STIU'}</span>, găsit:{' '}
                  <span className="font-mono">{d.codGasit ?? 'NU_STIU'}</span>
                </li>
              ))}
            </ul>
          </div>
        )}

        <form onSubmit={handleCautaProceduri} className="mt-3 flex gap-2">
          <input
            type="search"
            value={cautareRag}
            onChange={(e) => setCautareRag(e.target.value)}
            placeholder="Caută direct în proceduri (ex. normativ apă potabilă, evacuare cămin bătrâni)..."
            className="flex-1 rounded-xl border border-slate-300 px-3 py-2 text-xs"
          />
          <button
            type="submit"
            className="rounded-xl bg-slate-900 px-4 py-2 text-xs font-semibold text-white hover:bg-slate-800"
          >
            Caută proceduri
          </button>
        </form>

        {fragmenteRag.length > 0 && (
          <div className="mt-3 space-y-2">
            {fragmenteRag.map((f, i) => (
              <div key={i} className="rounded-xl border border-slate-200 bg-slate-50 p-3 text-xs">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <span className="font-bold text-slate-900">
                    [{f.codDocument}] {f.titluDocument} — {f.sectiune}
                  </span>
                  <span className="rounded bg-white px-2 py-0.5 font-mono text-[10px] text-slate-600">
                    scor {f.scor.toFixed(2)}
                  </span>
                </div>
                <p className="mt-1 text-slate-700">{f.continut}</p>
              </div>
            ))}
          </div>
        )}

        <div className="mt-4 grid gap-2 sm:grid-cols-2">
          {documente.map((d) => (
            <div
              key={d.id}
              className={`rounded-xl border p-3 text-xs ${
                d.activ ? 'border-slate-200 bg-white' : 'border-slate-200 bg-slate-100 opacity-60'
              }`}
            >
              <div className="flex items-start justify-between gap-2">
                <div>
                  <span className="font-mono font-bold text-orange-800">{d.codDocument}</span>{' '}
                  <span className="font-semibold text-slate-900">{d.titlu}</span>
                </div>
                {esteAdmin && d.activ && (
                  <button
                    type="button"
                    onClick={() => void dezactiveazaDocumentRag(d.id).then(() => incarcaDate())}
                    className="text-[11px] font-semibold text-red-700 hover:underline"
                  >
                    Dezactivează
                  </button>
                )}
              </div>
              <div className="mt-1 text-[11px] text-slate-500">
                {d.sursa} · {d.categorie} · {d.numarFragmente} fragmente · {d.versiune}
              </div>
            </div>
          ))}
        </div>

        {esteAdmin && (
          <form onSubmit={handleIncarcaDoc} className="mt-5 space-y-3 border-t border-slate-100 pt-4">
            <h3 className="text-sm font-bold text-slate-900">Încarcă document oficial nou (doar ADMIN)</h3>
            <div className="grid gap-3 sm:grid-cols-4">
              <input
                required
                value={docCod}
                onChange={(e) => setDocCod(e.target.value)}
                placeholder="Cod (ex. ISU-GL-05)"
                className="rounded-xl border border-slate-300 px-3 py-2 text-xs"
              />
              <input
                required
                value={docTitlu}
                onChange={(e) => setDocTitlu(e.target.value)}
                placeholder="Titlu procedură"
                className="rounded-xl border border-slate-300 px-3 py-2 text-xs sm:col-span-2"
              />
              <select
                value={docCat}
                onChange={(e) => setDocCat(e.target.value as CategorieDocument)}
                className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs"
              >
                <option value="PROCEDURA_ISU">PROCEDURA_ISU</option>
                <option value="PLAN_LOCAL">PLAN_LOCAL</option>
                <option value="PROCEDURA_ONG">PROCEDURA_ONG</option>
                <option value="NORMATIV">NORMATIV</option>
              </select>
            </div>
            <input
              required
              value={docSursa}
              onChange={(e) => setDocSursa(e.target.value)}
              placeholder="Sursa oficială (ex. ISU Galați — Plan județean 2026)"
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-xs"
            />
            <textarea
              required
              rows={4}
              value={docContinut}
              onChange={(e) => setDocContinut(e.target.value)}
              placeholder="Textul procedurii (folosește # Titlu secțiune pentru împărțire în fragmente indexate)..."
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-xs"
            />
            <button
              type="submit"
              disabled={salveazaDoc}
              className="rounded-xl bg-orange-700 px-4 py-2 text-xs font-semibold text-white hover:bg-orange-800 disabled:opacity-50"
            >
              {salveazaDoc ? 'Se indexează...' : 'Indexează documentul în RAG'}
            </button>
          </form>
        )}
      </section>

      {/* Rapoarte post-incident (Lecții învățate) */}
      <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
        <h2 className="text-base font-bold text-slate-900">Rapoarte post-incident — Lecții învățate</h2>
        <p className="text-xs text-slate-500">
          Textele sunt anonimizate automat înainte de indexare, izolate pe județ și păstrate 90 de zile.
        </p>

        <form onSubmit={handleSalveazaRaport} className="mt-3 grid gap-3 sm:grid-cols-2">
          <div className="sm:col-span-2">
            <label htmlFor="raport-inc" className="block text-xs font-semibold text-slate-600">
              Incident
            </label>
            <select
              id="raport-inc"
              value={incId}
              onChange={(e) => setIncId(e.target.value ? Number(e.target.value) : '')}
              className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs"
            >
              {incidente.map((i) => (
                <option key={i.id} value={i.id}>
                  [{i.stare}] {i.nume} ({i.judetCod} · {i.tip})
                </option>
              ))}
            </select>
          </div>
          <textarea
            required
            rows={2}
            value={ceAMers}
            onChange={(e) => setCeAMers(e.target.value)}
            placeholder="Ce a mers bine?"
            className="rounded-xl border border-slate-300 px-3 py-2 text-xs"
          />
          <textarea
            required
            rows={2}
            value={ceNuAMers}
            onChange={(e) => setCeNuAMers(e.target.value)}
            placeholder="Ce nu a mers / blocaje întâlnite?"
            className="rounded-xl border border-slate-300 px-3 py-2 text-xs"
          />
          <textarea
            required
            rows={2}
            value={ceSchimbam}
            onChange={(e) => setCeSchimbam(e.target.value)}
            placeholder="Ce schimbăm la următorul incident similar?"
            className="rounded-xl border border-slate-300 px-3 py-2 text-xs sm:col-span-2"
          />
          <div className="sm:col-span-2">
            <button
              type="submit"
              disabled={salveazaRaport || incId === ''}
              className="rounded-xl bg-slate-900 px-4 py-2 text-xs font-semibold text-white hover:bg-slate-800 disabled:opacity-50"
            >
              {salveazaRaport ? 'Se salvează...' : 'Salvează și indexează lecția'}
            </button>
          </div>
        </form>

        {rapoarte.length > 0 && (
          <div className="mt-4 space-y-2">
            {rapoarte.map((r) => (
              <div key={r.id} className="rounded-xl border border-slate-200 bg-slate-50 p-3 text-xs">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <span className="font-bold text-slate-900">
                    {r.incidentNume} ({r.judetCod} · {r.tipIncident})
                  </span>
                  <span className="text-[11px] text-slate-500">
                    {r.autorNume} · {formateazaData(r.creatLa)}
                  </span>
                </div>
                <p className="mt-1 text-slate-700">
                  <strong>Ce a mers:</strong> {r.ceAMers}
                </p>
                <p className="mt-0.5 text-slate-700">
                  <strong>Ce nu a mers:</strong> {r.ceNuAMers}
                </p>
                <p className="mt-0.5 text-emerald-900">
                  <strong>Ce schimbăm:</strong> {r.ceSchimbam}
                </p>
              </div>
            ))}
          </div>
        )}
      </section>
    </div>
  );
}
