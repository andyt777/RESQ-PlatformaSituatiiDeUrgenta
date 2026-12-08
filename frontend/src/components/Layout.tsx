import { useCallback, useEffect, useRef, useState, type ReactNode } from 'react';
import { Link, NavLink } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import {
  deblocheazaMisiune,
  finalizeazaManualMisiune,
  getAlerte,
  marcheazaAlertaCitita,
} from '../api/endpoints';
import { extrageMesajEroare } from '../api/client';
import type { AlertaDto } from '../types/api';
import { ETICHETE_ALERTA, formateazaData } from '../utils/format';

interface NavItem {
  to: string;
  label: string;
  end?: boolean;
}

export function Layout({ children }: { children: ReactNode }) {
  const { utilizator, logout } = useAuth();
  const [meniuDeschis, setMeniuDeschis] = useState(false);

  // Alerte live + toast-uri în colț (doar pentru COORDONATOR)
  const [alerte, setAlerte] = useState<AlertaDto[]>([]);
  const [panouAlerte, setPanouAlerte] = useState(false);
  const [toasturi, setToasturi] = useState<AlertaDto[]>([]);
  const vazuteRef = useRef<Set<number>>(new Set());
  const primaIncarcareRef = useRef(true);
  const [misiuneManualaId, setMisiuneManualaId] = useState<number | null>(null);
  const [motivManual, setMotivManual] = useState('');
  const [mesajAlerta, setMesajAlerta] = useState<string | null>(null);

  const incarcaAlerte = useCallback(async () => {
    if (utilizator?.rol !== 'COORDONATOR') return;
    try {
      const lista = await getAlerte();
      setAlerte(lista);
      if (primaIncarcareRef.current) {
        lista.forEach((a) => vazuteRef.current.add(a.id));
        primaIncarcareRef.current = false;
      } else {
        const noi = lista.filter((a) => !vazuteRef.current.has(a.id));
        if (noi.length > 0) {
          noi.forEach((a) => vazuteRef.current.add(a.id));
          setToasturi((prev) => [...noi, ...prev].slice(0, 4));
        }
      }
    } catch {
      // Ignorăm erorile temporare la polling de alerte
    }
  }, [utilizator?.rol]);

  useEffect(() => {
    if (utilizator?.rol !== 'COORDONATOR') {
      setAlerte([]);
      setToasturi([]);
      primaIncarcareRef.current = true;
      vazuteRef.current.clear();
      return;
    }
    void incarcaAlerte();
    const timer = window.setInterval(() => void incarcaAlerte(), 10000);
    return () => window.clearInterval(timer);
  }, [utilizator?.rol, incarcaAlerte]);

  const handleCitita = async (id: number) => {
    try {
      await marcheazaAlertaCitita(id);
      setAlerte((prev) => prev.filter((a) => a.id !== id));
      setToasturi((prev) => prev.filter((a) => a.id !== id));
    } catch (err) {
      setMesajAlerta(extrageMesajEroare(err));
    }
  };

  const handleDeblocheaza = async (misiuneId: number) => {
    setMesajAlerta(null);
    try {
      await deblocheazaMisiune(misiuneId);
      setMesajAlerta(`Misiunea #${misiuneId} a fost deblocată și încercările au fost resetate.`);
      await incarcaAlerte();
    } catch (err) {
      setMesajAlerta(extrageMesajEroare(err));
    }
  };

  const handleFinalizareManuala = async () => {
    if (!misiuneManualaId || motivManual.trim().length < 5) {
      setMesajAlerta('Motivul trebuie să aibă cel puțin 5 caractere.');
      return;
    }
    setMesajAlerta(null);
    try {
      await finalizeazaManualMisiune(misiuneManualaId, motivManual.trim());
      setMesajAlerta(`Misiunea #${misiuneManualaId} a fost finalizată manual.`);
      setMisiuneManualaId(null);
      setMotivManual('');
      await incarcaAlerte();
    } catch (err) {
      setMesajAlerta(extrageMesajEroare(err));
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
            <Link to={utilizator ? linkuri[0].to : '/cerere'} className="flex items-center gap-2 font-bold tracking-tight">
              <span className="flex h-8 w-8 items-center justify-center rounded-lg bg-red-700 text-sm font-black text-white">
                +
              </span>
              <span className="text-lg text-slate-900">ResQ</span>
            </Link>

            <nav className="hidden items-center gap-1 md:flex">
              {linkuri.map((item) => (
                <NavLink
                  key={item.to}
                  to={item.to}
                  end={item.end}
                  className={({ isActive }) =>
                    `rounded-lg px-3 py-1.5 text-sm font-medium transition ${
                      isActive ? 'bg-red-50 text-red-700' : 'text-slate-600 hover:bg-slate-100 hover:text-slate-900'
                    }`
                  }
                >
                  {item.label}
                </NavLink>
              ))}
            </nav>
          </div>

          <div className="flex items-center gap-2">
            {utilizator?.rol === 'COORDONATOR' && (
              <button
                type="button"
                onClick={() => setPanouAlerte((v) => !v)}
                className="relative rounded-lg border border-slate-200 bg-white px-3 py-1.5 text-sm font-medium text-slate-700 hover:bg-slate-50"
              >
                Alerte
                {alerte.length > 0 && (
                  <span className="ml-1.5 inline-flex h-5 min-w-5 items-center justify-center rounded-full bg-red-600 px-1.5 text-xs font-bold text-white">
                    {alerte.length}
                  </span>
                )}
              </button>
            )}

            {utilizator && (
              <div className="hidden items-center gap-3 sm:flex">
                <div className="text-right">
                  <div className="text-xs font-semibold text-slate-800">{utilizator.nume}</div>
                  <div className="text-[11px] uppercase tracking-wide text-slate-500">{utilizator.rol}</div>
                </div>
                <button
                  type="button"
                  onClick={logout}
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
              aria-label="Meniu"
            >
              {meniuDeschis ? '✕' : '☰'}
            </button>
          </div>
        </div>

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
                    `rounded-lg px-3 py-2 text-sm font-medium ${
                      isActive ? 'bg-red-50 text-red-700' : 'text-slate-700 hover:bg-slate-100'
                    }`
                  }
                >
                  {item.label}
                </NavLink>
              ))}
              {utilizator && (
                <button
                  type="button"
                  onClick={() => {
                    setMeniuDeschis(false);
                    logout();
                  }}
                  className="mt-2 rounded-lg border border-slate-200 px-3 py-2 text-left text-sm font-medium text-red-700 hover:bg-red-50"
                >
                  Ieșire ({utilizator.nume})
                </button>
              )}
            </div>
          </div>
        )}
      </header>

      <main className="mx-auto max-w-7xl px-4 py-6 sm:px-6">{children}</main>

      {/* Drawer alerte pentru COORDONATOR */}
      {panouAlerte && utilizator?.rol === 'COORDONATOR' && (
        <div className="fixed inset-0 z-40 flex justify-end bg-slate-900/40">
          <div className="flex h-full w-full max-w-md flex-col bg-white shadow-2xl">
            <div className="flex items-center justify-between border-b border-slate-200 px-5 py-4">
              <h2 className="text-base font-bold text-slate-900">Alerte necitite ({alerte.length})</h2>
              <button
                type="button"
                onClick={() => setPanouAlerte(false)}
                className="rounded-lg px-2 py-1 text-slate-500 hover:bg-slate-100"
              >
                ✕
              </button>
            </div>
            <div className="flex-1 space-y-3 overflow-y-auto p-4">
              {mesajAlerta && (
                <div className="rounded-lg border border-blue-200 bg-blue-50 p-3 text-xs text-blue-800">
                  {mesajAlerta}
                </div>
              )}
              {alerte.length === 0 ? (
                <p className="py-8 text-center text-sm text-slate-500">Nu există alerte necitite.</p>
              ) : (
                alerte.map((a) => (
                  <div key={a.id} className="rounded-xl border border-slate-200 bg-slate-50 p-3.5">
                    <div className="flex items-center justify-between gap-2">
                      <span
                        className={`rounded-full px-2 py-0.5 text-xs font-semibold ${
                          a.tip === 'MISIUNE_BLOCATA'
                            ? 'bg-red-100 text-red-800'
                            : a.tip === 'PROGNOZA_EPUIZARE'
                              ? 'bg-purple-100 text-purple-800'
                              : 'bg-amber-100 text-amber-800'
                        }`}
                      >
                        {ETICHETE_ALERTA[a.tip]}
                      </span>
                      <span className="text-[11px] text-slate-500">{formateazaData(a.data)}</span>
                    </div>
                    <p className="mt-2 text-sm text-slate-800">{a.mesaj}</p>
                    <div className="mt-3 flex flex-wrap gap-2">
                      <button
                        type="button"
                        onClick={() => void handleCitita(a.id)}
                        className="rounded-lg border border-slate-300 bg-white px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-100"
                      >
                        Marchează citită
                      </button>
                      {a.stocId && (
                        <Link
                          to={`/stocuri/${a.stocId}`}
                          onClick={() => setPanouAlerte(false)}
                          className="rounded-lg bg-slate-800 px-2.5 py-1 text-xs font-medium text-white hover:bg-slate-700"
                        >
                          Deschide stoc
                        </Link>
                      )}
                      {a.tip === 'MISIUNE_BLOCATA' && a.misiuneId && (
                        <>
                          <button
                            type="button"
                            onClick={() => void handleDeblocheaza(a.misiuneId!)}
                            className="rounded-lg bg-indigo-600 px-2.5 py-1 text-xs font-medium text-white hover:bg-indigo-700"
                          >
                            Deblochează misiunea
                          </button>
                          <button
                            type="button"
                            onClick={() => {
                              setMisiuneManualaId(a.misiuneId);
                              setMotivManual('');
                            }}
                            className="rounded-lg bg-red-700 px-2.5 py-1 text-xs font-medium text-white hover:bg-red-800"
                          >
                            Finalizare manuală
                          </button>
                        </>
                      )}
                    </div>
                  </div>
                ))
              )}

              {misiuneManualaId && (
                <div className="rounded-xl border border-red-200 bg-red-50 p-3.5">
                  <div className="text-xs font-bold text-red-900">
                    Finalizare manuală misiune #{misiuneManualaId}
                  </div>
                  <p className="mt-1 text-xs text-red-800">
                    Introdu motivul (ex. cetățeanul a pierdut codul). Acțiunea se înregistrează în jurnalul de audit.
                  </p>
                  <textarea
                    rows={2}
                    value={motivManual}
                    onChange={(e) => setMotivManual(e.target.value)}
                    placeholder="Motiv finalizare fără cod..."
                    className="mt-2 w-full rounded-lg border border-red-300 bg-white p-2 text-xs"
                  />
                  <div className="mt-2 flex gap-2">
                    <button
                      type="button"
                      onClick={() => void handleFinalizareManuala()}
                      className="rounded-lg bg-red-700 px-3 py-1.5 text-xs font-semibold text-white hover:bg-red-800"
                    >
                      Confirmă finalizarea
                    </button>
                    <button
                      type="button"
                      onClick={() => setMisiuneManualaId(null)}
                      className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs text-slate-700"
                    >
                      Anulează
                    </button>
                  </div>
                </div>
              )}
            </div>
          </div>
        </div>
      )}

      {/* Notificări toast în colț pentru alerte noi */}
      {toasturi.length > 0 && (
        <div className="fixed right-4 bottom-4 z-50 flex w-80 flex-col gap-2">
          {toasturi.map((t) => (
            <div
              key={t.id}
              className="rounded-xl border border-red-200 bg-white p-3 shadow-lg ring-1 ring-slate-900/5"
            >
              <div className="flex items-start justify-between gap-2">
                <span className="text-xs font-bold text-red-700">{ETICHETE_ALERTA[t.tip]}</span>
                <button
                  type="button"
                  onClick={() => setToasturi((prev) => prev.filter((x) => x.id !== t.id))}
                  className="text-xs text-slate-400 hover:text-slate-600"
                >
                  ✕
                </button>
              </div>
              <p className="mt-1 text-xs text-slate-700">{t.mesaj}</p>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
