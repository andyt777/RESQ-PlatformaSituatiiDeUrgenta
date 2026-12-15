import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react';
import { useSearchParams } from 'react-router-dom';
import { urmaresteCerere } from '../api/endpoints';
import { extrageMesajEroare } from '../api/client';
import { BadgeStatusCerere, BadgeUrgenta } from '../components/Badge';
import { Grivei } from '../components/Grivei';
import type { StatusCerere, StatusCerereDto } from '../types/api';
import { formateazaData, formateazaMinute } from '../utils/format';

const ETAPE_FLUX: { status: StatusCerere; titlu: string }[] = [
  { status: 'NOUA', titlu: 'Înregistrată în coadă' },
  { status: 'ALOCATA', titlu: 'Alocată unui voluntar' },
  { status: 'IN_LIVRARE', titlu: 'Ajutorul este pe drum' },
  { status: 'REZOLVATA', titlu: 'Livrată și confirmată' },
];

export function UrmarireCererePage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const [cod, setCod] = useState(searchParams.get('cod') ?? '');
  const [status, setStatus] = useState<StatusCerereDto | null>(null);
  const [incarca, setIncarca] = useState(false);
  const [eroare, setEroare] = useState<string | null>(null);

  const secventaRef = useRef(0);

  const cauta = useCallback(async (codCautat: string) => {
    const secventa = ++secventaRef.current;
    const curatat = codCautat.trim().toUpperCase();
    if (!/^RQ-[2-9A-HJ-NP-Z]{5}$/.test(curatat)) {
      setEroare('Codul de urmărire trebuie să aibă forma RQ-XXXXX (ex. RQ-7K3P9).');
      setStatus(null);
      setIncarca(false);
      return;
    }
    setEroare(null);
    setIncarca(true);
    try {
      const date = await urmaresteCerere(curatat);
      if (secventa !== secventaRef.current) return;
      setStatus(date);
    } catch (err) {
      if (secventa !== secventaRef.current) return;
      setStatus(null);
      setEroare(extrageMesajEroare(err, 'Cererea nu a fost găsită.'));
    } finally {
      if (secventa === secventaRef.current) setIncarca(false);
    }
  }, []);

  // URL-ul (?cod=...) este singura sursă care declanșează căutarea, deci un submit face o singură cerere.
  const codDinUrl = searchParams.get('cod');
  useEffect(() => {
    if (codDinUrl) {
      setCod(codDinUrl);
      void cauta(codDinUrl);
    }
  }, [codDinUrl, cauta]);

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    const codNou = cod.trim().toUpperCase();
    if (!codNou || codNou === codDinUrl) {
      // Același cod (reîmprospătare manuală) sau cod gol: URL-ul nu se schimbă, deci căutăm direct.
      void cauta(codNou);
      return;
    }
    setSearchParams({ cod: codNou });
  };

  const indexCurent = status ? ETAPE_FLUX.findIndex((x) => x.status === status.status) : -1;

  return (
    <div className="mx-auto max-w-2xl">
      <h1 className="text-2xl font-bold text-slate-900">Urmărește cererea de ajutor</h1>
      <p className="mt-1 text-sm text-slate-600">
        Introdu codul de urmărire primit la înregistrarea cererii (de forma <code className="font-mono">RQ-XXXXX</code>).
      </p>

      <form onSubmit={handleSubmit} className="mt-5 flex flex-col gap-3 sm:flex-row">
        <input
          type="text"
          value={cod}
          onChange={(e) => setCod(e.target.value.toUpperCase())}
          placeholder="Ex.: RQ-7K3P9"
          className="flex-1 rounded-xl border border-slate-300 bg-white px-4 py-3 font-mono text-base uppercase tracking-wider focus:border-orange-600 focus:outline-none"
        />
        <button
          type="submit"
          disabled={incarca}
          className="rounded-xl bg-orange-700 px-6 py-3 text-sm font-semibold text-white hover:bg-orange-800 disabled:opacity-50"
        >
          {incarca ? 'Se caută...' : 'Verifică status'}
        </button>
      </form>

      {incarca && (
        <div className="mt-5">
          <Grivei
            ipostaza="adulmeca"
            ton="calm"
            titlu="Grivei caută cererea ta"
            mesaj="Verificăm stadiul solicitării și eventualele actualizări din teren..."
          />
        </div>
      )}

      {eroare && (
        <div role="alert" className="mt-5">
          <Grivei ipostaza="calm" ton="calm" titlu="Nu am putut găsi cererea" mesaj={eroare} />
        </div>
      )}

      {!incarca && !eroare && !status && (
        <div className="mt-5">
          <Grivei
            ipostaza="adulmeca"
            ton="calm"
            titlu="Urmărire în timp real fără cont"
            mesaj="Introdu codul RQ-XXXXX primit la înregistrare pentru a vedea dacă cererea a fost alocată unui voluntar sau este deja pe drum."
          />
        </div>
      )}

      {status && (
        <div className="mt-6 rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <div className="text-xs text-slate-500">Cod urmărire</div>
              <div className="font-mono text-xl font-bold text-slate-900">{status.codUrmarire}</div>
            </div>
            <div className="flex items-center gap-2">
              <BadgeUrgenta nivel={status.nivelUrgenta} />
              <BadgeStatusCerere status={status.status} />
            </div>
          </div>

          {status.status === 'DUPLICAT' ? (
            <div className="mt-5 rounded-xl border border-slate-200 bg-slate-50 p-4 text-sm text-slate-700">
              Această cerere a fost unită cu o cerere similară din aceeași zonă, astfel încât echipa să intervină coordonat.
            </div>
          ) : (
            <ol className="mt-6 grid gap-3 sm:grid-cols-4">
              {ETAPE_FLUX.map((etapa, idx) => {
                const atins = idx <= indexCurent;
                return (
                  <li
                    key={etapa.status}
                    className={`rounded-xl border p-3 text-xs ${
                      atins
                        ? 'border-emerald-300 bg-emerald-50 font-semibold text-emerald-900'
                        : 'border-slate-200 bg-slate-50 text-slate-400'
                    }`}
                  >
                    <div className="text-[11px] uppercase">Pasul {idx + 1}</div>
                    <div className="mt-1">{etapa.titlu}</div>
                  </li>
                );
              })}
            </ol>
          )}

          <dl className="mt-6 grid gap-4 border-t border-slate-100 pt-4 text-sm sm:grid-cols-3">
            <div>
              <dt className="text-xs text-slate-500">Înregistrată la</dt>
              <dd className="mt-0.5 font-medium text-slate-900">{formateazaData(status.dataCreare)}</dd>
            </div>
            <div>
              <dt className="text-xs text-slate-500">Rezolvată la</dt>
              <dd className="mt-0.5 font-medium text-slate-900">{formateazaData(status.dataRezolvare)}</dd>
            </div>
            <div>
              <dt className="text-xs text-slate-500">Timp estimat (sugestie AI)</dt>
              <dd className="mt-0.5 font-medium text-slate-900">
                {status.timpEstimatMinute !== null ? formateazaMinute(status.timpEstimatMinute) : 'Indisponibil'}
              </dd>
            </div>
          </dl>
        </div>
      )}
    </div>
  );
}
