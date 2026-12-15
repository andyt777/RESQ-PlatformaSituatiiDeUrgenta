import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { Grivei } from '../components/Grivei';

interface SectiuneLegala {
  titlu: string;
  text: string;
}

export function ConfidentialitatePage() {
  const { t } = useTranslation();
  const sectiuni = t('legal.confidentialitateSectiuni', { returnObjects: true }) as SectiuneLegala[];

  return (
    <div className="mx-auto max-w-3xl space-y-5">
      <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm sm:p-8">
        <h1 className="text-2xl font-bold text-slate-900">{t('legal.confidentialitateTitlu')}</h1>
        <p className="mt-2 text-sm text-slate-700">{t('legal.confidentialitateIntro')}</p>

        <div className="mt-5 space-y-4">
          {sectiuni.map((s) => (
            <section key={s.titlu} className="rounded-xl border border-slate-200 bg-slate-50 p-4">
              <h2 className="text-sm font-bold text-slate-900">{s.titlu}</h2>
              <p className="mt-1 text-sm text-slate-700">{s.text}</p>
            </section>
          ))}
        </div>

        <div className="mt-6">
          <Link
            to="/cerere"
            className="inline-flex rounded-xl bg-slate-900 px-4 py-2.5 text-sm font-semibold text-white hover:bg-slate-800"
          >
            ← {t('legal.inapoi')}
          </Link>
        </div>
      </div>
    </div>
  );
}

export function TermeniPage() {
  const { t } = useTranslation();
  const sectiuni = t('legal.termeniSectiuni', { returnObjects: true }) as SectiuneLegala[];

  return (
    <div className="mx-auto max-w-3xl space-y-5">
      <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm sm:p-8">
        <h1 className="text-2xl font-bold text-slate-900">{t('legal.termeniTitlu')}</h1>
        <p className="mt-2 text-sm text-slate-700">{t('legal.termeniIntro')}</p>

        <div className="mt-4">
          <Grivei
            ipostaza="calm"
            ton="calm"
            compact
            dimensiune="mic"
            mesaj={t('banner112.titlu')}
          />
        </div>

        <div className="mt-5 space-y-4">
          {sectiuni.map((s) => (
            <section key={s.titlu} className="rounded-xl border border-slate-200 bg-slate-50 p-4">
              <h2 className="text-sm font-bold text-slate-900">{s.titlu}</h2>
              <p className="mt-1 text-sm text-slate-700">{s.text}</p>
            </section>
          ))}
        </div>

        <div className="mt-6">
          <Link
            to="/cerere"
            className="inline-flex rounded-xl bg-slate-900 px-4 py-2.5 text-sm font-semibold text-white hover:bg-slate-800"
          >
            ← {t('legal.inapoi')}
          </Link>
        </div>
      </div>
    </div>
  );
}
