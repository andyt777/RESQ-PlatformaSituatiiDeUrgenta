import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { getMlHealth } from '../api/endpoints';
import { useAuth } from '../auth/AuthContext';
import { usePolling } from '../hooks/usePolling';
import { numaraActiuniInCoada } from '../offline/db';
import { useTema } from '../tema/TemaContext';
import { GriveiIlustratie } from './Grivei';

/**
 * Bara de stare a sistemului din header (IMPLEMENTARE.md §5):
 * - starea serviciului ML (Grivei atent = AI activ / Grivei doarme = mod determinist fără ML)
 * - starea rețelei și numărul de acțiuni offline în așteptare pe dispozitiv
 * - ora ultimei verificări / actualizări
 * - comutatorul pentru modul întunecat „Dispecerat” (pentru coordonatori și administratori)
 */
export function BaraStareSistem() {
  const { utilizator, sesiuneExpirata } = useAuth();
  const { modDispecerat, comutaModDispecerat } = useTema();

  const [online, setOnline] = useState<boolean>(() => (typeof navigator !== 'undefined' ? navigator.onLine : true));
  const [actiuniOffline, setActiuniOffline] = useState<number>(0);
  const [oraVerificareLocala, setOraVerificareLocala] = useState<Date>(() => new Date());

  const poateVedeaMl = Boolean(
    utilizator && (utilizator.rol === 'COORDONATOR' || utilizator.rol === 'ADMIN') && !sesiuneExpirata && online,
  );
  const esteDispecerat = utilizator?.rol === 'COORDONATOR' || utilizator?.rol === 'ADMIN';

  const incarcaMl = useCallback(() => getMlHealth(), []);
  const { date: mlHealth, ultimaActualizare: ultimaActualizareMl } = usePolling(incarcaMl, 30_000, {
    activ: poateVedeaMl,
  });

  useEffect(() => {
    const laOnline = () => {
      setOnline(true);
      setOraVerificareLocala(new Date());
    };
    const laOffline = () => {
      setOnline(false);
      setOraVerificareLocala(new Date());
    };
    window.addEventListener('online', laOnline);
    window.addEventListener('offline', laOffline);
    return () => {
      window.removeEventListener('online', laOnline);
      window.removeEventListener('offline', laOffline);
    };
  }, []);

  useEffect(() => {
    if (!utilizator) {
      setActiuniOffline(0);
      return;
    }
    let activ = true;
    const verificaCoada = async () => {
      try {
        const numar = await numaraActiuniInCoada(utilizator.id);
        if (activ) {
          setActiuniOffline(numar);
          setOraVerificareLocala(new Date());
        }
      } catch {
        if (activ) setActiuniOffline(0);
      }
    };
    void verificaCoada();
    const timer = window.setInterval(() => void verificaCoada(), 5_000);
    return () => {
      activ = false;
      window.clearInterval(timer);
    };
  }, [utilizator]);

  const momentAfisat = ultimaActualizareMl ?? oraVerificareLocala;
  const mlActiv = Boolean(mlHealth?.disponibil);

  return (
    <div
      role="region"
      aria-label="Starea sistemului ResQ"
      className="border-t border-slate-200 bg-slate-100/80 text-xs text-slate-600"
    >
      <div className="mx-auto flex max-w-7xl flex-wrap items-center justify-between gap-2 px-4 py-1.5 sm:px-6">
        <div className="flex flex-wrap items-center gap-3">
          {/* Starea conexiunii */}
          <span className="inline-flex items-center gap-1.5 font-medium">
            <span
              className={`h-2 w-2 rounded-full ${online ? 'bg-emerald-600' : 'bg-amber-600'}`}
              aria-hidden="true"
            />
            {online ? 'Online' : 'Mod offline'}
          </span>

          {/* Starea ML cu Grivei treaz / adormit (pentru rolurile operaționale) */}
          {esteDispecerat && (
            <Link
              to="/ml"
              className="inline-flex items-center gap-1.5 rounded-full border border-slate-300 bg-white px-2.5 py-0.5 font-medium text-slate-700 hover:bg-slate-50"
              title={
                mlActiv
                  ? 'Serviciul ML este activ și oferă sugestii AI.'
                  : 'Grivei doarme — serviciul ML este oprit, platforma rulează pe reguli deterministe.'
              }
            >
              <GriveiIlustratie ipostaza={mlActiv ? 'atent' : 'doarme'} className="h-4 w-4" />
              <span>
                {mlActiv
                  ? `Grivei AI activ (v${mlHealth?.versiuneUrgenta})`
                  : 'Grivei doarme · reguli deterministe'}
              </span>
            </Link>
          )}

          {/* Acțiuni offline în așteptare */}
          {utilizator && (
            <span
              className={`inline-flex items-center gap-1 rounded-full px-2 py-0.5 font-medium ${
                actiuniOffline > 0
                  ? 'bg-amber-100 text-amber-900'
                  : 'text-slate-600'
              }`}
            >
              Coadă offline: <strong>{actiuniOffline}</strong>{' '}
              {actiuniOffline === 1 ? 'acțiune' : 'acțiuni'}
            </span>
          )}
        </div>

        <div className="flex items-center gap-3">
          <span className="text-[11px] text-slate-500">
            Actualizat: {momentAfisat.toLocaleTimeString('ro-RO')}
          </span>

          {esteDispecerat && (
            <button
              type="button"
              onClick={comutaModDispecerat}
              aria-pressed={modDispecerat}
              className={`inline-flex items-center gap-1.5 rounded-full border px-2.5 py-0.5 text-[11px] font-semibold transition ${
                modDispecerat
                  ? 'border-orange-500 bg-slate-900 text-orange-300'
                  : 'border-slate-300 bg-white text-slate-700 hover:bg-slate-50'
              }`}
              title="Comută modul întunecat „Dispecerat” pentru ture de noapte"
            >
              <span aria-hidden="true">{modDispecerat ? '☾' : '☀'}</span>
              <span>{modDispecerat ? 'Dispecerat: Pornit' : 'Mod Dispecerat'}</span>
            </button>
          )}
        </div>
      </div>
    </div>
  );
}
