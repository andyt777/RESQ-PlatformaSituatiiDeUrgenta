import { useRegisterSW } from 'virtual:pwa-register/react';

/**
 * Banner „versiune nouă disponibilă” (registerType: 'prompt'). Service worker-ul nou se activează
 * doar când utilizatorul apasă „Actualizează”, deci pagina nu se reîncarcă singură în timp ce
 * un voluntar introduce un cod de confirmare.
 */
export function ActualizareAplicatie() {
  const {
    needRefresh: [necesitaActualizare, setNecesitaActualizare],
    updateServiceWorker,
  } = useRegisterSW({
    onRegisterError(error: unknown) {
      console.warn('Înregistrarea service worker-ului a eșuat.', error);
    },
  });

  if (!necesitaActualizare) return null;

  return (
    <div
      role="status"
      aria-live="polite"
      className="fixed inset-x-4 bottom-4 z-[55] mx-auto flex max-w-lg flex-wrap items-center justify-between gap-3 rounded-2xl border border-indigo-200 bg-white p-4 text-sm shadow-xl sm:inset-x-auto sm:left-4"
    >
      <span className="text-slate-800">
        Este disponibilă o versiune nouă a aplicației. Salvează ce lucrezi, apoi actualizează.
      </span>
      <div className="flex gap-2">
        <button
          type="button"
          onClick={() => setNecesitaActualizare(false)}
          className="rounded-xl border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
        >
          Mai târziu
        </button>
        <button
          type="button"
          onClick={() => void updateServiceWorker(true)}
          className="rounded-xl bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700"
        >
          Actualizează
        </button>
      </div>
    </div>
  );
}
