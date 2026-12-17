import { useEffect, useState, type ReactNode } from 'react';
import { Link, NavLink } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../auth/AuthContext';
import { LIMBI_DISPONIBILE, schimbaLimba, type CodLimba } from '../i18n';
import { citesteCerereActiva, stergeCerereActiva, type CerereActivaLocal } from '../offline/cereriOffline';
import { numaraActiuniInCoada } from '../offline/db';
import { AlertePanel } from './AlertePanel';
import { BaraStareSistem } from './BaraStareSistem';
import { CautareRapidaModal } from './CautareRapidaModal';
import { ConfirmDialog } from './ConfirmDialog';
import { LogoResq } from './Grivei';
import { TurGhidatGrivei } from './TurGhidatGrivei';
import { CHEIE_TUR_GHIDAT } from './turGhidatDate';

export const EVENIMENT_CERERE_ACTIVA = 'resq:cerere-activa';

interface NavItem {
  to: string;
  label: string;
  end?: boolean;
}

export function Layout({ children }: { children: ReactNode }) {
  const { t, i18n } = useTranslation();
  const { utilizator, logout } = useAuth();
  const [meniuDeschis, setMeniuDeschis] = useState(false);
  const [cautareDeschisa, setCautareDeschisa] = useState(false);
  const [turDeschis, setTurDeschis] = useState(() => {
    try {
      return localStorage.getItem(CHEIE_TUR_GHIDAT) !== '1';
    } catch {
      return false;
    }
  });
  const [actiuniNesincronizate, setActiuniNesincronizate] = useState<number | null>(null);
  const [iesireInCurs, setIesireInCurs] = useState(false);
  const [cerereActiva, setCerereActiva] = useState<CerereActivaLocal | null>(() => citesteCerereActiva());

  const poateCautaRapid = utilizator?.rol === 'COORDONATOR' || utilizator?.rol === 'ADMIN';

  useEffect(() => {
    if (!poateCautaRapid) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
        e.preventDefault();
        setCautareDeschisa((v) => !v);
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [poateCautaRapid]);

  useEffect(() => {
    const actualizeaza = () => setCerereActiva(citesteCerereActiva());
    window.addEventListener(EVENIMENT_CERERE_ACTIVA, actualizeaza);
    window.addEventListener('storage', actualizeaza);
    return () => {
      window.removeEventListener(EVENIMENT_CERERE_ACTIVA, actualizeaza);
      window.removeEventListener('storage', actualizeaza);
    };
  }, []);

  const iesi = async (stergeCoada: boolean) => {
    setIesireInCurs(true);
    try {
      await logout({ stergeCoada });
    } finally {
      setIesireInCurs(false);
      setActiuniNesincronizate(null);
    }
  };

  // Înainte de delogare verificăm coada offline: acțiunile nesincronizate s-ar pierde.
  const cereIesire = async () => {
    if (!utilizator || iesireInCurs) return;
    setMeniuDeschis(false);
    let numar = 0;
    if (utilizator.rol === 'VOLUNTAR') {
      try {
        numar = await numaraActiuniInCoada(utilizator.id);
      } catch {
        numar = 0;
      }
    }
    if (numar > 0) {
      setActiuniNesincronizate(numar);
    } else {
      await iesi(false);
    }
  };

  const limbaCurenta = (i18n.language || 'ro') as CodLimba;

  const linkuri: NavItem[] = !utilizator
    ? [
        { to: '/cerere', label: t('nav.cereAjutor') },
        { to: '/urmarire', label: t('nav.peUrme') },
        { to: '/informatii', label: 'Info & Nevoi' },
        { to: '/ghid-grivei', label: 'Ghid Grivei' },
        { to: '/inscriere-voluntar', label: 'Devino voluntar' },
        { to: '/urgenta-munte', label: t('nav.munte112') },
        { to: '/login', label: t('nav.autentificare') },
      ]
    : utilizator.rol === 'COORDONATOR'
      ? [
          { to: '/coordonator', label: 'Dashboard', end: true },
          { to: '/coordonator/harta', label: 'Hartă' },
          { to: '/coordonator/coada', label: 'Coadă' },
          { to: '/coordonator/copilot', label: 'Copilot' },
          { to: '/coordonator/operatiuni', label: 'Operațiuni' },
          { to: '/coordonator/replay', label: 'Replay' },
          { to: '/coordonator/voluntari', label: 'Voluntari' },
          { to: '/coordonator/duplicate', label: 'Duplicate' },
          { to: '/adaposturi', label: 'Adăposturi' },
          { to: '/rapoarte', label: 'Rapoarte' },
        ]
      : utilizator.rol === 'VOLUNTAR'
        ? [{ to: '/voluntar', label: 'Misiunile mele', end: true }]
        : utilizator.rol === 'SPITAL'
          ? [
              { to: '/spital', label: 'Portal Spital', end: true },
              { to: '/informatii', label: 'Info & Nevoi' },
            ]
          : utilizator.rol === 'PARTENER'
            ? [
                { to: '/partener', label: '3W & Revendicări', end: true },
                { to: '/coordonator/replay', label: 'Replay' },
                { to: '/informatii', label: 'Info & Nevoi' },
              ]
            : utilizator.rol === 'INGINER'
              ? [
                  { to: '/inginer', label: 'Evaluări Clădiri', end: true },
                  { to: '/informatii', label: 'Info & Nevoi' },
                ]
              : [
                  { to: '/admin', label: 'Administrare', end: true },
                  { to: '/coordonator/operatiuni', label: 'Operațiuni' },
                  { to: '/coordonator/replay', label: 'Replay' },
                  { to: '/coordonator/voluntari', label: 'Voluntari' },
                  { to: '/coordonator/copilot', label: 'Copilot & RAG' },
                  { to: '/adaposturi', label: 'Adăposturi' },
                  { to: '/admin/audit', label: 'Jurnal audit' },
                  { to: '/ml', label: 'Modele ML' },
                ];

  return (
    <div className="flex min-h-screen flex-col bg-slate-50 text-slate-900">
      <a
        href="#continut-principal"
        className="sr-only focus:not-sr-only focus:fixed focus:left-4 focus:top-4 focus:z-50 focus:rounded-xl focus:bg-slate-900 focus:px-4 focus:py-2 focus:text-sm focus:font-bold focus:text-white"
      >
        {t('nav.sariLaContinut')}
      </a>

      <header className="sticky top-0 z-30 border-b border-slate-200 bg-white/95 backdrop-blur">
        <div className="mx-auto flex max-w-7xl items-center justify-between gap-2 px-4 py-3 sm:px-6">
          <div className="flex items-center gap-5">
            <Link to={utilizator ? linkuri[0].to : '/cerere'} className="flex items-center gap-2.5 font-bold tracking-tight">
              <LogoResq className="h-9 w-9 shrink-0 rounded-lg shadow-xs" />
              <div className="leading-tight">
                <span className="block text-lg font-extrabold text-slate-900">ResQ</span>
                <span className="hidden text-[10px] font-semibold uppercase tracking-wider text-orange-700 sm:block">
                  {t('nav.subtitlu')}
                </span>
              </div>
            </Link>

            <nav className="hidden items-center gap-1 md:flex" aria-label="Navigație principală">
              {linkuri.map((item) => (
                <NavLink
                  key={item.to}
                  to={item.to}
                  end={item.end}
                  className={({ isActive }) =>
                    `rounded-lg px-3 py-1.5 text-sm font-semibold transition ${
                      isActive
                        ? 'bg-orange-50 text-orange-800 ring-1 ring-orange-200'
                        : 'text-slate-600 hover:bg-slate-100 hover:text-slate-900'
                    }`
                  }
                >
                  {item.label}
                </NavLink>
              ))}
            </nav>
          </div>

          <div className="flex items-center gap-2">
            {/* Selector multilingv RO / EN / UA / HU */}
            <div
              role="group"
              aria-label={t('nav.limbaLabel')}
              className="flex items-center rounded-lg border border-slate-200 bg-slate-50 p-0.5"
            >
              {LIMBI_DISPONIBILE.map((limba) => {
                const activa = limbaCurenta === limba.cod;
                return (
                  <button
                    key={limba.cod}
                    type="button"
                    onClick={() => schimbaLimba(limba.cod)}
                    aria-pressed={activa}
                    title={limba.numeNativ}
                    className={`rounded-md px-2 py-1 text-[11px] font-bold transition ${
                      activa
                        ? 'bg-slate-900 text-white'
                        : 'text-slate-600 hover:bg-white hover:text-slate-900'
                    }`}
                  >
                    {limba.eticheta}
                  </button>
                );
              })}
            </div>

            <button
              type="button"
              onClick={() => setTurDeschis(true)}
              title="Pornește turul ghidat de Grivei"
              className="hidden rounded-lg border border-orange-200 bg-orange-50 px-2.5 py-1.5 text-xs font-semibold text-orange-900 hover:bg-orange-100 lg:inline-flex"
            >
              Tur ghidat
            </button>

            {poateCautaRapid && (
              <button
                type="button"
                onClick={() => setCautareDeschisa(true)}
                title="Căutare rapidă (Ctrl+K)"
                className="hidden items-center gap-1.5 rounded-lg border border-slate-200 bg-slate-50 px-2.5 py-1.5 text-xs font-medium text-slate-600 hover:bg-slate-100 hover:text-slate-900 sm:inline-flex"
              >
                <span>Caută</span>
                <kbd className="rounded border border-slate-300 bg-white px-1 font-mono text-[10px]">Ctrl+K</kbd>
              </button>
            )}

            {utilizator?.rol === 'COORDONATOR' && <AlertePanel />}

            {utilizator && (
              <div className="hidden items-center gap-3 sm:flex">
                <div className="text-right">
                  <div className="text-xs font-semibold text-slate-800">{utilizator.nume}</div>
                  <div className="text-[11px] uppercase tracking-wide text-slate-500">{utilizator.rol}</div>
                </div>
                <button
                  type="button"
                  disabled={iesireInCurs}
                  onClick={() => void cereIesire()}
                  className="rounded-lg border border-slate-200 px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-100"
                >
                  Ieșire
                </button>
              </div>
            )}

            <button
              type="button"
              onClick={() => setMeniuDeschis((v) => !v)}
              className="rounded-lg border border-slate-200 px-2.5 py-1.5 text-sm font-medium text-slate-700 md:hidden"
              aria-label={meniuDeschis ? 'Închide meniul' : 'Deschide meniul'}
              aria-expanded={meniuDeschis}
            >
              {meniuDeschis ? '✕' : '☰'}
            </button>
          </div>
        </div>

        <BaraStareSistem />

        {/* Banner „Cererea ta activă” la redeschidere (doar codul public de urmărire din localStorage) */}
        {!utilizator && cerereActiva && (
          <div className="border-t border-orange-200 bg-orange-50 px-4 py-2 text-xs text-orange-950 sm:px-6">
            <div className="mx-auto flex max-w-7xl flex-wrap items-center justify-between gap-2">
              <div className="flex flex-wrap items-center gap-2">
                <span className="font-semibold">{t('nav.cerereActivaBanner')}</span>
                <span className="rounded bg-white px-2 py-0.5 font-mono font-extrabold text-slate-900 ring-1 ring-orange-300">
                  {cerereActiva.codUrmarire}
                </span>
              </div>
              <div className="flex items-center gap-2">
                <Link
                  to={`/urmarire?cod=${encodeURIComponent(cerereActiva.codUrmarire)}`}
                  className="rounded-lg bg-orange-700 px-3 py-1 font-semibold text-white hover:bg-orange-800"
                >
                  {t('nav.deschidePeUrme')} →
                </Link>
                <button
                  type="button"
                  onClick={() => {
                    stergeCerereActiva();
                    setCerereActiva(null);
                  }}
                  className="rounded-lg px-2 py-1 text-orange-900 underline hover:bg-orange-100"
                >
                  {t('nav.ascundeBanner')}
                </button>
              </div>
            </div>
          </div>
        )}

        {meniuDeschis && (
          <div className="border-t border-slate-200 bg-white px-4 py-3 md:hidden">
            <div className="flex flex-col gap-1">
              {linkuri.map((item) => (
                <NavLink
                  key={item.to}
                  to={item.to}
                  end={item.end}
                  onClick={() => setMeniuDeschis(false)}
                  className={({ isActive }) =>
                    `rounded-lg px-3 py-2 text-sm font-semibold ${
                      isActive ? 'bg-orange-50 text-orange-800' : 'text-slate-700 hover:bg-slate-100'
                    }`
                  }
                >
                  {item.label}
                </NavLink>
              ))}
              {utilizator && (
                <button
                  type="button"
                  disabled={iesireInCurs}
                  onClick={() => void cereIesire()}
                  className="mt-2 rounded-lg border border-slate-200 px-3 py-2 text-left text-sm font-medium text-slate-700 hover:bg-slate-100"
                >
                  Ieșire ({utilizator.nume})
                </button>
              )}
            </div>
          </div>
        )}
      </header>

      <main id="continut-principal" className="mx-auto w-full max-w-7xl flex-1 px-4 py-6 sm:px-6">
        {children}
      </main>

      <footer className="border-t border-slate-200 bg-white py-4 text-xs text-slate-500">
        <div className="mx-auto flex max-w-7xl flex-wrap items-center justify-between gap-2 px-4 sm:px-6">
          <span>ResQ — Coordonare Situații de Urgență</span>
          <div className="flex flex-wrap items-center gap-4">
            <Link to="/urgenta-munte" className="font-semibold text-red-700 hover:underline">
              {t('nav.munte112')}
            </Link>
            <Link to="/confidentialitate" className="hover:text-slate-900 hover:underline">
              {t('nav.confidentialitate')}
            </Link>
            <Link to="/termeni" className="hover:text-slate-900 hover:underline">
              {t('nav.termeni')}
            </Link>
          </div>
        </div>
      </footer>

      <CautareRapidaModal deschis={cautareDeschisa} onInchide={() => setCautareDeschisa(false)} />
      <TurGhidatGrivei deschis={turDeschis} onInchide={() => setTurDeschis(false)} />

      <ConfirmDialog
        deschis={actiuniNesincronizate !== null}
        titlu="Ai acțiuni nesincronizate"
        textConfirmare="Ieși și renunță la ele"
        textAnulare="Rămân conectat"
        periculos
        inCurs={iesireInCurs}
        onConfirma={() => void iesi(true)}
        onAnuleaza={() => setActiuniNesincronizate(null)}
      >
        <p>
          Pe acest dispozitiv există <strong>{actiuniNesincronizate}</strong>{' '}
          {actiuniNesincronizate === 1 ? 'acțiune' : 'acțiuni'} (pornire/finalizare de misiune) care nu au ajuns încă la
          server.
        </p>
        <p className="mt-2">
          Dacă ieși acum, ele vor fi <strong>șterse</strong> de pe dispozitiv și nu vor mai fi trimise. Rămâi conectat și
          sincronizează din „Misiunile mele” când ai semnal.
        </p>
      </ConfirmDialog>
    </div>
  );
}
