import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { Grivei } from '../components/Grivei';

interface PozitieGps {
  lat: number;
  lon: number;
  acuratete: number;
  altitudine: number | null;
}

/**
 * Ecranul „Ești pe munte / nu știi unde ești?” (IMPLEMENTARE.md — Etapa 1):
 * trimite direct la 112 / Salvamont și afișează coordonatele GPS în format mare, ușor de citit operatorului.
 */
export function UrgentaMuntePage() {
  const { t } = useTranslation();
  const [pozitie, setPozitie] = useState<PozitieGps | null>(null);
  const [seObtine, setSeObtine] = useState(true);
  const [eroare, setEroare] = useState<string | null>(null);
  const [copiat, setCopiat] = useState(false);

  const obtineGps = useCallback(() => {
    if (!navigator.geolocation) {
      setEroare(t('cerere.campuri.gpsNesuportat'));
      setSeObtine(false);
      return;
    }
    setSeObtine(true);
    setEroare(null);
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        setPozitie({
          lat: pos.coords.latitude,
          lon: pos.coords.longitude,
          acuratete: Math.round(pos.coords.accuracy),
          altitudine: pos.coords.altitude !== null ? Math.round(pos.coords.altitude) : null,
        });
        setSeObtine(false);
      },
      () => {
        setEroare(t('munte.eroareGps'));
        setSeObtine(false);
      },
      { enableHighAccuracy: true, timeout: 10_000, maximumAge: 0 },
    );
  }, [t]);

  useEffect(() => {
    obtineGps();
  }, [obtineGps]);

  const copiazaCoordonate = async () => {
    if (!pozitie) return;
    const text = `GPS: ${pozitie.lat.toFixed(6)}, ${pozitie.lon.toFixed(6)} (±${pozitie.acuratete}m)`;
    try {
      await navigator.clipboard.writeText(text);
      setCopiat(true);
      window.setTimeout(() => setCopiat(false), 2500);
    } catch {
      // Clipboard indisponibil
    }
  };

  return (
    <div className="mx-auto max-w-2xl space-y-5">
      <div className="rounded-2xl border-2 border-red-600 bg-red-50 p-5 sm:p-6">
        <h1 className="text-2xl font-extrabold text-red-950">{t('munte.titlu')}</h1>
        <p className="mt-2 text-sm text-red-900">{t('munte.subtitlu')}</p>

        <div className="mt-5 grid gap-3 sm:grid-cols-2">
          <a
            href="tel:112"
            className="flex min-h-14 items-center justify-center rounded-2xl bg-red-700 px-5 py-3.5 text-center text-base font-extrabold text-white shadow-sm hover:bg-red-800"
          >
            {t('munte.buton112')}
          </a>
          <a
            href="tel:0725826668"
            className="flex min-h-14 items-center justify-center rounded-2xl bg-orange-700 px-5 py-3.5 text-center text-base font-extrabold text-white shadow-sm hover:bg-orange-800"
          >
            {t('munte.butonSalvamont')}
          </a>
        </div>
      </div>

      {/* Coordonate GPS mari pentru citire directă la telefon */}
      <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm sm:p-6">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h2 className="text-base font-bold text-slate-900">{t('munte.coordonateTitlu')}</h2>
          <button
            type="button"
            onClick={obtineGps}
            className="rounded-xl border border-slate-300 bg-slate-50 px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-100"
          >
            {t('munte.actualizeazaGps')}
          </button>
        </div>

        {seObtine ? (
          <div className="mt-4">
            <Grivei ipostaza="adulmeca" ton="calm" compact mesaj={t('munte.seObtine')} />
          </div>
        ) : eroare ? (
          <div className="mt-4" role="alert">
            <Grivei ipostaza="calm" ton="calm" compact mesaj={eroare} />
          </div>
        ) : pozitie ? (
          <div className="mt-4 space-y-4">
            <div className="grid gap-3 sm:grid-cols-2">
              <div className="rounded-2xl border border-slate-200 bg-slate-900 p-4 text-white">
                <div className="text-xs font-semibold uppercase tracking-wide text-orange-300">
                  {t('munte.latitudine')}
                </div>
                <div className="mt-1 font-mono text-3xl font-extrabold tracking-wide">
                  {pozitie.lat.toFixed(6)}
                </div>
              </div>
              <div className="rounded-2xl border border-slate-200 bg-slate-900 p-4 text-white">
                <div className="text-xs font-semibold uppercase tracking-wide text-orange-300">
                  {t('munte.longitudine')}
                </div>
                <div className="mt-1 font-mono text-3xl font-extrabold tracking-wide">
                  {pozitie.lon.toFixed(6)}
                </div>
              </div>
            </div>

            <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl bg-slate-50 px-4 py-3 text-xs text-slate-700">
              <div className="flex flex-wrap gap-4">
                <span>
                  {t('munte.acuratete')}: <strong>±{pozitie.acuratete} m</strong>
                </span>
                {pozitie.altitudine !== null && (
                  <span>
                    {t('munte.altitudine')}: <strong>{pozitie.altitudine} m</strong>
                  </span>
                )}
              </div>
              <button
                type="button"
                onClick={() => void copiazaCoordonate()}
                className="rounded-lg bg-orange-700 px-3.5 py-2 text-xs font-semibold text-white hover:bg-orange-800"
              >
                {copiat ? t('munte.copiatCoordonate') : t('munte.copiazaCoordonate')}
              </button>
            </div>
          </div>
        ) : null}
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
        <h2 className="text-base font-bold text-slate-900">{t('munte.sfatTitlu')}</h2>
        <ul className="mt-3 list-disc space-y-2 pl-5 text-sm text-slate-700">
          <li>{t('munte.sfat1')}</li>
          <li>{t('munte.sfat2')}</li>
          <li>{t('munte.sfat3')}</li>
        </ul>
        <div className="mt-5">
          <Link
            to="/cerere"
            className="inline-flex rounded-xl border border-slate-300 bg-white px-4 py-2.5 text-sm font-semibold text-slate-700 hover:bg-slate-50"
          >
            ← {t('munte.inapoiLaCerere')}
          </Link>
        </div>
      </div>
    </div>
  );
}
