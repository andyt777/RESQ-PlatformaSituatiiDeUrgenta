import { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { construiesteUrlUrmarire, genereazaQrDataUrl } from '../utils/biletQr';
import { GriveiIlustratie } from './Grivei';

/**
 * Bilet salvabil PNG cu codul de urmărire + QR spre „Pe urme” (IMPLEMENTARE.md — Etapa 1).
 * REGULĂ DE SECURITATE: codul secret de confirmare (6 cifre) NU este niciodată pasat sau tipărit pe bilet.
 */
export function BiletCerere({
  codUrmarire,
  judetCod,
  timpEstimatText,
}: {
  codUrmarire: string;
  judetCod: string;
  timpEstimatText?: string | null;
}) {
  const { t } = useTranslation();
  const [qrUrl, setQrUrl] = useState<string | null>(null);
  const [descarcaInCurs, setDescarcaInCurs] = useState(false);

  const origine = typeof window !== 'undefined' ? window.location.origin : 'https://resq.local';
  const urlUrmarire = construiesteUrlUrmarire(codUrmarire, origine);

  useEffect(() => {
    let activ = true;
    void genereazaQrDataUrl(urlUrmarire)
      .then((dataUrl) => {
        if (activ) setQrUrl(dataUrl);
      })
      .catch(() => {
        if (activ) setQrUrl(null);
      });
    return () => {
      activ = false;
    };
  }, [urlUrmarire]);

  const handleDescarcaPng = async () => {
    if (!qrUrl) return;
    setDescarcaInCurs(true);
    try {
      const canvas = document.createElement('canvas');
      canvas.width = 760;
      canvas.height = 420;
      const ctx = canvas.getContext('2d');
      if (!ctx) return;

      // Fundal alb + bordură bleumarin
      ctx.fillStyle = '#ffffff';
      ctx.fillRect(0, 0, canvas.width, canvas.height);

      // Bandă superioară bleumarin + accent portocaliu reflectorizant
      ctx.fillStyle = '#0f172a';
      ctx.fillRect(0, 0, canvas.width, 86);
      ctx.fillStyle = '#ea580c';
      ctx.fillRect(0, 86, canvas.width, 8);

      // Titlu
      ctx.fillStyle = '#ffffff';
      ctx.font = 'bold 28px system-ui, -apple-system, sans-serif';
      ctx.fillText(t('cerere.confirmare.biletTitlu'), 32, 52);

      // Cod de urmărire mare
      ctx.fillStyle = '#475569';
      ctx.font = 'bold 15px system-ui, -apple-system, sans-serif';
      ctx.fillText(t('cerere.confirmare.codUrmarire').toUpperCase(), 32, 138);

      ctx.fillStyle = '#0f172a';
      ctx.font = 'bold 52px monospace';
      ctx.fillText(codUrmarire, 32, 198);

      // Detalii neconfidențiale (județ, timp estimat)
      ctx.fillStyle = '#334155';
      ctx.font = '18px system-ui, -apple-system, sans-serif';
      const detalii = `${t('cerere.campuri.judet')}: ${judetCod}${timpEstimatText ? ` • ${timpEstimatText}` : ''}`;
      ctx.fillText(detalii, 32, 240);

      // Notă clară că nu conține codul secret
      ctx.fillStyle = '#9a3412';
      ctx.font = 'bold 14px system-ui, -apple-system, sans-serif';
      const nota = t('cerere.confirmare.biletSubtitlu');
      ctx.fillText(nota.slice(0, 58), 32, 300);
      if (nota.length > 58) {
        ctx.fillText(nota.slice(58, 120), 32, 322);
      }

      // URL text la bază
      ctx.fillStyle = '#64748b';
      ctx.font = '13px monospace';
      ctx.fillText(urlUrmarire.slice(0, 56), 32, 376);

      // Imaginea QR în dreapta
      const img = new Image();
      await new Promise<void>((resolve, reject) => {
        img.onload = () => resolve();
        img.onerror = () => reject(new Error('QR load error'));
        img.src = qrUrl;
      });
      ctx.strokeStyle = '#cbd5e1';
      ctx.lineWidth = 2;
      ctx.strokeRect(500, 124, 224, 224);
      ctx.drawImage(img, 502, 126, 220, 220);

      // Descărcare PNG
      const link = document.createElement('a');
      link.download = `bilet-resq-${codUrmarire}.png`;
      link.href = canvas.toDataURL('image/png');
      document.body.appendChild(link);
      link.click();
      link.remove();
    } finally {
      setDescarcaInCurs(false);
    }
  };

  return (
    <div className="mt-5 rounded-2xl border border-slate-200 bg-slate-50 p-4 sm:p-5">
      <div className="flex flex-col items-center gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div className="flex items-start gap-3">
          <GriveiIlustratie ipostaza="calm" className="h-14 w-14 shrink-0" />
          <div>
            <h2 className="text-sm font-bold text-slate-900">{t('cerere.confirmare.biletTitlu')}</h2>
            <p className="mt-0.5 text-xs text-slate-600">{t('cerere.confirmare.biletSubtitlu')}</p>
            <button
              type="button"
              disabled={!qrUrl || descarcaInCurs}
              onClick={() => void handleDescarcaPng()}
              className="mt-3 rounded-xl bg-slate-900 px-4 py-2 text-xs font-semibold text-white hover:bg-slate-800 disabled:opacity-50"
            >
              {t('cerere.butoane.descarcaBilet')}
            </button>
          </div>
        </div>

        {qrUrl && (
          <div className="shrink-0 rounded-xl border border-slate-300 bg-white p-2 shadow-xs">
            <img
              src={qrUrl}
              alt={`QR ${codUrmarire}`}
              className="h-28 w-28"
            />
          </div>
        )}
      </div>
    </div>
  );
}
