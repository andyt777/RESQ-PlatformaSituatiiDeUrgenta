import { useState, type ReactNode } from 'react';
import { Link, NavLink } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import { numaraActiuniInCoada } from '../offline/db';
import { AlertePanel } from './AlertePanel';
import { BaraStareSistem } from './BaraStareSistem';
import { ConfirmDialog } from './ConfirmDialog';
import { LogoResq } from './Grivei';

interface NavItem {
  to: string;
  label: string;
  end?: boolean;
}

export function Layout({ children }: { children: ReactNode }) {
  const { utilizator, logout } = useAuth();
  const [meniuDeschis, setMeniuDeschis] = useState(false);
  const [actiuniNesincronizate, setActiuniNesincronizate] = useState<number | null>(null);
  const [iesireInCurs, setIesireInCurs] = useState(false);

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

  const linkuri: NavItem[] = !utilizator
    ? [
        { to: '/cerere', label: 'Cere ajutor' },
        { to: '/urmarire', label: 'Urmărește cerere' },
        { to: '/login', label: 'Autentificare' },
      ]
    : utilizator.rol === 'COORDONATOR'
      ? [
          { to: '/coordonator', label: 'Dashboard', end: true },
          { to: '/coordonator/coada', label: 'Coadă' },
          { to: '/coordonator/duplicate', label: 'Duplicate' },
          { to: '/adaposturi', label: 'Adăposturi' },
          { to: '/rapoarte', label: 'Rapoarte' },
          { to: '/ml', label: 'Modele ML' },
        ]
      : utilizator.rol === 'VOLUNTAR'
        ? [{ to: '/voluntar', label: 'Misiunile mele', end: true }]
        : [
            { to: '/admin', label: 'Administrare', end: true },
            { to: '/adaposturi', label: 'Adăposturi' },
            { to: '/admin/audit', label: 'Jurnal audit' },
            { to: '/ml', label: 'Modele ML' },
          ];

  return (
    <div className="min-h-screen bg-slate-50 text-slate-900">
      <header className="sticky top-0 z-30 border-b border-slate-200 bg-white/95 backdrop-blur">
        <div className="mx-auto flex max-w-7xl items-center justify-between px-4 py-3 sm:px-6">
          <div className="flex items-center gap-6">
            <Link to={utilizator ? linkuri[0].to : '/cerere'} className="flex items-center gap-2.5 font-bold tracking-tight">
              <LogoResq className="h-9 w-9 shrink-0 shadow-xs rounded-lg" />
              <div className="leading-tight">
                <span className="block text-lg font-extrabold text-slate-900">ResQ</span>
                <span className="hidden text-[10px] font-semibold uppercase tracking-wider text-orange-700 sm:block">
                  Coordonare & Grivei
                </span>
              </div>
            </Link>

            <nav className="hidden items-center gap-1 md:flex">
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

      <main className="mx-auto max-w-7xl px-4 py-6 sm:px-6">{children}</main>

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
