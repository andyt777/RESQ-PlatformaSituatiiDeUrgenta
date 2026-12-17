import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { urmaresteCerere } from '../api/endpoints';
import { extrageMesajEroare } from '../api/client';
import { BadgeStatusCerere, BadgeUrgenta } from '../components/Badge';
import { Grivei, GriveiIlustratie, type IpostazaGrivei } from '../components/Grivei';
import { GriveiSfaturiPanel } from '../components/GriveiSfaturiPanel';
import type { StatusCerereDto } from '../types/api';
import { formateazaData, formateazaMinute } from '../utils/format';

/** Calculează indicele (0..4) pe traseul „Pe urme”: primită → evaluată → voluntar găsit → în drum → livrat. */
function etapaPeUrme(status: StatusCerereDto): number {
  if (status.status === 'REZOLVATA') return 4;
  if (status.status === 'IN_LIVRARE') return 3;
  if (status.status === 'ALOCATA') return 2;
  if (status.evaluata) return 1;
  return 0;
}

function ipostazaPentruEtapa(idx: number): IpostazaGrivei {
  if (idx >= 4) return 'multumit';
  if (idx === 3) return 'alearga';
  if (idx >= 1) return 'atent';
  return 'adulmeca';
}

function UrmaLabutaMare({ atinsa, curenta }: { atinsa: boolean; curenta: boolean }) {
  return (
    <span
      className={`inline-flex h-9 w-9 items-center justify-center rounded-full border-2 transition ${
        curenta
          ? 'border-orange-600 bg-orange-600 text-white shadow-sm'
          : atinsa
            ? 'border-emerald-600 bg-emerald-50 text-emerald-700'
            : 'border-slate-300 bg-white text-slate-300'
      }`}
      aria-hidden="true"
    >
      <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" className="h-5 w-5" fill="currentColor">
        <circle cx="7.5" cy="8.5" r="2.1" />
        <circle cx="12" cy="6.5" r="2.2" />
        <circle cx="16.5" cy="8.5" r="2.1" />
        <path d="M12 11.2c-3.1 0-5.4 2.2-5.4 4.6 0 1.6 1.2 2.7 2.8 2.7 1 0 1.8-.4 2.6-.4s1.6.4 2.6.4c1.6 0 2.8-1.1 2.8-2.7 0-2.4-2.3-4.6-5.4-4.6Z" />
      </svg>
    </span>
  );
}

export function UrmarireCererePage() {
  const { t } = useTranslation();
  const [searchParams, setSearchParams] = useSearchParams();
  const [cod, setCod] = useState(searchParams.get('cod') ?? '');
  const [status, setStatus] = useState<StatusCerereDto | null>(null);
  const [incarca, setIncarca] = useState(false);
  const [eroare, setEroare] = useState<string | null>(null);

  const secventaRef = useRef(0);

  const cauta = useCallback(
    async (codCautat: string) => {
      const secventa = ++secventaRef.current;
      const curatat = codCautat.trim().toUpperCase();
      if (!/^RQ-[2-9A-HJ-NP-Z]{5}$/.test(curatat)) {
        setEroare(t('urmarire.codInvalid'));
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
        setEroare(extrageMesajEroare(err, t('urmarire.griveiEroareTitlu')));
      } finally {
        if (secventa === secventaRef.current) setIncarca(false);
      }
    },
    [t],
  );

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
      void cauta(codNou);
      return;
    }
    setSearchParams({ cod: codNou });
  };

  const etape = [
    t('urmarire.etape.primita'),
    t('urmarire.etape.evaluata'),
    t('urmarire.etape.voluntar'),
    t('urmarire.etape.inDrum'),
    t('urmarire.etape.livrat'),
  ];
  const indexCurent = status ? etapaPeUrme(status) : -1;

  return (
    <div className="mx-auto max-w-2xl">
      <h1 className="text-2xl font-bold text-slate-900">{t('urmarire.titlu')}</h1>
      <p className="mt-1 text-sm text-slate-600">{t('urmarire.subtitlu')}</p>

      <form onSubmit={handleSubmit} className="mt-5 flex flex-col gap-3 sm:flex-row">
        <label htmlFor="cod-urmarire-input" className="sr-only">
          {t('urmarire.codEticheta')}
        </label>
        <input
          id="cod-urmarire-input"
          type="text"
          value={cod}
          onChange={(e) => setCod(e.target.value.toUpperCase())}
          placeholder={t('urmarire.placeholder')}
          className="min-h-12 flex-1 rounded-xl border border-slate-300 bg-white px-4 py-3 font-mono text-base uppercase tracking-wider focus:border-orange-600 focus:outline-none"
        />
        <button
          type="submit"
          disabled={incarca}
          className="min-h-12 rounded-xl bg-orange-700 px-6 py-3 text-sm font-semibold text-white hover:bg-orange-800 disabled:opacity-50"
        >
          {incarca ? t('urmarire.seCauta') : t('urmarire.buton')}
        </button>
      </form>

      {incarca && (
        <div className="mt-5" role="status">
          <Grivei
            ipostaza="adulmeca"
            ton="calm"
            titlu={t('urmarire.griveiCautaTitlu')}
            mesaj={t('urmarire.griveiCautaMesaj')}
          />
        </div>
      )}

      {eroare && (
        <div role="alert" className="mt-5">
          <Grivei ipostaza="calm" ton="calm" titlu={t('urmarire.griveiEroareTitlu')} mesaj={eroare} />
        </div>
      )}

      {!incarca && !eroare && !status && (
        <div className="mt-5">
          <Grivei
            ipostaza="adulmeca"
            ton="calm"
            titlu={t('urmarire.griveiGolTitlu')}
            mesaj={t('urmarire.griveiGolMesaj')}
          />
        </div>
      )}

      {status && (
        <div className="mt-6 rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="flex items-center gap-3">
              <GriveiIlustratie
                ipostaza={status.status === 'DUPLICAT' ? 'calm' : ipostazaPentruEtapa(indexCurent)}
                className="h-14 w-14 shrink-0"
              />
              <div>
                <div className="text-xs text-slate-500">{t('urmarire.codEticheta')}</div>
                <div className="font-mono text-xl font-extrabold text-slate-900">{status.codUrmarire}</div>
              </div>
            </div>
            <div className="flex items-center gap-2">
              <BadgeUrgenta nivel={status.nivelUrgenta} />
              <BadgeStatusCerere status={status.status} />
            </div>
          </div>

          {status.status === 'DUPLICAT' ? (
            <div className="mt-5 rounded-xl border border-slate-200 bg-slate-50 p-4 text-sm text-slate-700">
              {t('urmarire.duplicatNota')}
            </div>
          ) : (
            <div className="mt-6">
              <ol className="grid gap-3 sm:grid-cols-5" aria-label="Traseu Pe urme">
                {etape.map((eticheta, idx) => {
                  const atinsa = idx <= indexCurent;
                  const curenta = idx === indexCurent;
                  return (
                    <li
                      key={eticheta}
                      aria-current={curenta ? 'step' : undefined}
                      className={`flex flex-row items-center gap-3 rounded-xl border p-3 sm:flex-col sm:text-center ${
                        curenta
                          ? 'border-orange-500 bg-orange-50 font-bold text-orange-950 ring-1 ring-orange-500'
                          : atinsa
                            ? 'border-emerald-300 bg-emerald-50 font-semibold text-emerald-900'
                            : 'border-slate-200 bg-slate-50 text-slate-400'
                      }`}
                    >
                      <UrmaLabutaMare atinsa={atinsa} curenta={curenta} />
                      <div className="text-xs">{eticheta}</div>
                    </li>
                  );
                })}
              </ol>
            </div>
          )}

          <dl className="mt-6 grid gap-4 border-t border-slate-100 pt-4 text-sm sm:grid-cols-3">
            <div>
              <dt className="text-xs text-slate-500">{t('urmarire.inregistrataLa')}</dt>
              <dd className="mt-0.5 font-medium text-slate-900">{formateazaData(status.dataCreare)}</dd>
            </div>
            <div>
              <dt className="text-xs text-slate-500">{t('urmarire.rezolvataLa')}</dt>
              <dd className="mt-0.5 font-medium text-slate-900">{formateazaData(status.dataRezolvare)}</dd>
            </div>
            <div>
              <dt className="text-xs text-slate-500">{t('urmarire.timpEstimat')}</dt>
              <dd className="mt-0.5 font-medium text-slate-900">
                {status.timpEstimatMinute !== null
                  ? formateazaMinute(status.timpEstimatMinute)
                  : t('urmarire.indisponibil')}
              </dd>
            </div>
          </dl>
        </div>
      )}

      {/* Cartonașe calme ale lui Grivei cât așteaptă cetățeanul (disponibile și offline) */}
      <div className="mt-6">
        <GriveiSfaturiPanel
          tipIncident="CUTREMUR"
          titlu="Cât aștepți: sfaturi scurte și calme de la Grivei"
          arataIntrebare
        />
      </div>
    </div>
  );
}
