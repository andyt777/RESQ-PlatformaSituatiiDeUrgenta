import { useEffect, useRef, useState } from 'react';
import { createPortal } from 'react-dom';
import { Link } from 'react-router-dom';
import { deblocheazaMisiune, finalizeazaManualMisiune, marcheazaAlertaCitita } from '../api/endpoints';
import { extrageMesajEroare } from '../api/client';
import { useAlerte } from '../alerte/AlerteContext';
import type { AlertaDto } from '../types/api';
import { ETICHETE_ALERTA, formateazaData } from '../utils/format';
import { Grivei } from './Grivei';

/**
 * Butonul „Alerte” din header, drawer-ul cu alertele necitite și notificările toast pentru
 * alertele noi. Datele vin din AlerteProvider (un singur polling pentru toată aplicația).
 * Drawer-ul și toast-urile se randează printr-un portal în body, pentru că header-ul are
 * `backdrop-filter`, care ar deveni containing block pentru elementele `fixed`.
 */
export function AlertePanel() {
  const { alerte, incarcat, reincarca, ascundeLocal } = useAlerte();
  const [panouDeschis, setPanouDeschis] = useState(false);
  const [toasturi, setToasturi] = useState<AlertaDto[]>([]);
  const vazuteRef = useRef<Set<number> | null>(null);
  const [misiuneManualaId, setMisiuneManualaId] = useState<number | null>(null);
  const [motivManual, setMotivManual] = useState('');
  const [mesajAlerta, setMesajAlerta] = useState<string | null>(null);
  const butonRef = useRef<HTMLButtonElement | null>(null);
  const inchideRef = useRef<HTMLButtonElement | null>(null);

  // Toast doar pentru alertele apărute după prima încărcare
  useEffect(() => {
    if (!incarcat) return;
    if (vazuteRef.current === null) {
      vazuteRef.current = new Set(alerte.map((a) => a.id));
      return;
    }
    const vazute = vazuteRef.current;
    const noi = alerte.filter((a) => !vazute.has(a.id));
    if (noi.length > 0) {
      noi.forEach((a) => vazute.add(a.id));
      setToasturi((prev) => [...noi, ...prev].slice(0, 4));
    }
  }, [alerte, incarcat]);

  // Focus în drawer la deschidere, înapoi pe buton la închidere; Escape închide
  useEffect(() => {
    if (!panouDeschis) return;
    inchideRef.current?.focus();
    const buton = butonRef.current;
    const laTasta = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setPanouDeschis(false);
    };
    document.addEventListener('keydown', laTasta);
    return () => {
      document.removeEventListener('keydown', laTasta);
      buton?.focus();
    };
  }, [panouDeschis]);

  const handleCitita = async (id: number) => {
    try {
      await marcheazaAlertaCitita(id);
      ascundeLocal(id);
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
      await reincarca();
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
      await reincarca();
    } catch (err) {
      setMesajAlerta(extrageMesajEroare(err));
    }
  };

  return (
    <>
      <button
        ref={butonRef}
        type="button"
        onClick={() => setPanouDeschis((v) => !v)}
        aria-haspopup="dialog"
        aria-expanded={panouDeschis}
        className="relative rounded-lg border border-slate-200 bg-white px-3 py-1.5 text-sm font-medium text-slate-700 hover:bg-slate-50"
      >
        Alerte
        {alerte.length > 0 && (
          <span className="ml-1.5 inline-flex h-5 min-w-5 items-center justify-center rounded-full bg-red-600 px-1.5 text-xs font-bold text-white">
            <span className="sr-only">necitite: </span>
            {alerte.length}
          </span>
        )}
      </button>

      {panouDeschis &&
        createPortal(
          <div
            className="fixed inset-0 z-40 flex justify-end bg-slate-900/40"
            onClick={(e) => {
              if (e.target === e.currentTarget) setPanouDeschis(false);
            }}
          >
            <div
              role="dialog"
              aria-modal="true"
              aria-labelledby="titlu-panou-alerte"
              className="flex h-full w-full max-w-md flex-col bg-white shadow-2xl"
            >
              <div className="flex items-center justify-between border-b border-slate-200 px-5 py-4">
                <h2 id="titlu-panou-alerte" className="text-base font-bold text-slate-900">
                  Alerte necitite ({alerte.length})
                </h2>
                <button
                  ref={inchideRef}
                  type="button"
                  aria-label="Închide panoul de alerte"
                  onClick={() => setPanouDeschis(false)}
                  className="rounded-lg px-2 py-1 text-slate-500 hover:bg-slate-100"
                >
                  ✕
                </button>
              </div>
              <div className="flex-1 space-y-3 overflow-y-auto p-4">
                {mesajAlerta && (
                  <div role="status" className="rounded-lg border border-blue-200 bg-blue-50 p-3 text-xs text-blue-800">
                    {mesajAlerta}
                  </div>
                )}
                {alerte.length === 0 ? (
                  <Grivei
                    ipostaza="multumit"
                    ton="jucaus"
                    titlu="Toate alertele sunt rezolvate"
                    mesaj="Grivei a verificat adăposturile și misiunile active: nu există alerte necitite în acest moment."
                  />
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
                            onClick={() => setPanouDeschis(false)}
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
                    <div className="text-xs font-bold text-red-900">Finalizare manuală misiune #{misiuneManualaId}</div>
                    <p className="mt-1 text-xs text-red-800">
                      Introdu motivul (ex. cetățeanul a pierdut codul). Acțiunea se înregistrează în jurnalul de audit.
                    </p>
                    <label htmlFor="motiv-finalizare-manuala" className="sr-only">
                      Motiv finalizare fără cod
                    </label>
                    <textarea
                      id="motiv-finalizare-manuala"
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
          </div>,
          document.body,
        )}

      {toasturi.length > 0 &&
        createPortal(
          <div className="fixed right-4 bottom-4 z-50 flex w-80 flex-col gap-2" role="status" aria-live="polite">
            {toasturi.map((t) => (
              <div key={t.id} className="rounded-xl border border-red-200 bg-white p-3 shadow-lg ring-1 ring-slate-900/5">
                <div className="flex items-start justify-between gap-2">
                  <span className="text-xs font-bold text-red-700">{ETICHETE_ALERTA[t.tip]}</span>
                  <button
                    type="button"
                    aria-label="Închide notificarea"
                    onClick={() => setToasturi((prev) => prev.filter((x) => x.id !== t.id))}
                    className="text-xs text-slate-400 hover:text-slate-600"
                  >
                    ✕
                  </button>
                </div>
                <p className="mt-1 text-xs text-slate-700">{t.mesaj}</p>
              </div>
            ))}
          </div>,
          document.body,
        )}
    </>
  );
}
