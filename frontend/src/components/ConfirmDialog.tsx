import { useEffect, useId, useRef, type ReactNode } from 'react';
import { createPortal } from 'react-dom';

export interface ConfirmDialogProps {
  deschis: boolean;
  titlu: string;
  children: ReactNode;
  textConfirmare: string;
  textAnulare?: string;
  periculos?: boolean;
  inCurs?: boolean;
  onConfirma: () => void;
  onAnuleaza: () => void;
}

/**
 * Dialog modal accesibil (role="dialog", aria-modal): focus inițial pe „Anulează”,
 * Escape închide, Tab rămâne în dialog, focusul revine la elementul anterior la închidere.
 */
export function ConfirmDialog({
  deschis,
  titlu,
  children,
  textConfirmare,
  textAnulare = 'Anulează',
  periculos = false,
  inCurs = false,
  onConfirma,
  onAnuleaza,
}: ConfirmDialogProps) {
  const idTitlu = useId();
  const idDescriere = useId();
  const dialogRef = useRef<HTMLDivElement | null>(null);
  const anuleazaRef = useRef<HTMLButtonElement | null>(null);
  const onAnuleazaRef = useRef(onAnuleaza);
  useEffect(() => {
    onAnuleazaRef.current = onAnuleaza;
  }, [onAnuleaza]);

  useEffect(() => {
    if (!deschis) return;
    const anterior = document.activeElement instanceof HTMLElement ? document.activeElement : null;
    anuleazaRef.current?.focus();

    const laTasta = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        e.preventDefault();
        onAnuleazaRef.current();
        return;
      }
      if (e.key !== 'Tab' || !dialogRef.current) return;
      const focusabile = Array.from(
        dialogRef.current.querySelectorAll<HTMLElement>('button:not([disabled]), [href], input, textarea, select'),
      );
      if (focusabile.length === 0) return;
      const primul = focusabile[0];
      const ultimul = focusabile[focusabile.length - 1];
      if (e.shiftKey && document.activeElement === primul) {
        e.preventDefault();
        ultimul.focus();
      } else if (!e.shiftKey && document.activeElement === ultimul) {
        e.preventDefault();
        primul.focus();
      }
    };
    document.addEventListener('keydown', laTasta);
    return () => {
      document.removeEventListener('keydown', laTasta);
      anterior?.focus();
    };
  }, [deschis]);

  if (!deschis) return null;

  return createPortal(
    <div className="fixed inset-0 z-[60] flex items-center justify-center bg-slate-900/50 p-4">
      <div
        ref={dialogRef}
        role="dialog"
        aria-modal="true"
        aria-labelledby={idTitlu}
        aria-describedby={idDescriere}
        className="w-full max-w-md rounded-2xl bg-white p-5 shadow-2xl"
      >
        <h2 id={idTitlu} className="text-base font-bold text-slate-900">
          {titlu}
        </h2>
        <div id={idDescriere} className="mt-2 text-sm text-slate-700">
          {children}
        </div>
        <div className="mt-5 flex flex-wrap justify-end gap-2">
          <button
            ref={anuleazaRef}
            type="button"
            onClick={onAnuleaza}
            disabled={inCurs}
            className="rounded-xl border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50"
          >
            {textAnulare}
          </button>
          <button
            type="button"
            onClick={onConfirma}
            disabled={inCurs}
            className={`rounded-xl px-4 py-2 text-sm font-semibold text-white disabled:opacity-50 ${
              periculos ? 'bg-red-700 hover:bg-red-800' : 'bg-slate-900 hover:bg-slate-800'
            }`}
          >
            {inCurs ? 'Se procesează...' : textConfirmare}
          </button>
        </div>
      </div>
    </div>,
    document.body,
  );
}
