import { useCallback, useEffect, useState, type FormEvent } from 'react';
import {
  adaugaNotitaCerere,
  adaugaNotitaMisiune,
  getNotiteCerere,
  getNotiteMisiune,
} from '../api/endpoints';
import { extrageMesajEroare } from '../api/client';
import type { NotitaDto } from '../types/api';
import { formateazaData } from '../utils/format';

interface NotitePanelProps {
  /** Folosește fie cerereId (coordonator), fie misiuneId (voluntar / coordonator). */
  cerereId?: number;
  misiuneId?: number;
  titlu?: string;
}

/** Fir de notițe operaționale între coordonator și voluntar pe cerere / misiune (Etapa 3). */
export function NotitePanel({ cerereId, misiuneId, titlu = 'Notițe coordonator ↔ voluntar' }: NotitePanelProps) {
  const [notite, setNotite] = useState<NotitaDto[]>([]);
  const [mesaj, setMesaj] = useState('');
  const [incarca, setIncarca] = useState(true);
  const [trimite, setTrimite] = useState(false);
  const [eroare, setEroare] = useState<string | null>(null);

  const incarcaNotite = useCallback(async () => {
    if (!cerereId && !misiuneId) return;
    setIncarca(true);
    try {
      const lista = misiuneId ? await getNotiteMisiune(misiuneId) : await getNotiteCerere(cerereId!);
      setNotite(lista);
      setEroare(null);
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    } finally {
      setIncarca(false);
    }
  }, [cerereId, misiuneId]);

  useEffect(() => {
    void incarcaNotite();
  }, [incarcaNotite]);

  const handleTrimite = async (e: FormEvent) => {
    e.preventDefault();
    const text = mesaj.trim();
    if (!text) return;
    setTrimite(true);
    setEroare(null);
    try {
      const noua = misiuneId
        ? await adaugaNotitaMisiune(misiuneId, text)
        : await adaugaNotitaCerere(cerereId!, text);
      setNotite((prev) => [...prev, noua]);
      setMesaj('');
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    } finally {
      setTrimite(false);
    }
  };

  return (
    <div className="rounded-xl border border-slate-200 bg-slate-50/70 p-3">
      <div className="flex items-center justify-between gap-2">
        <h3 className="text-xs font-bold uppercase tracking-wide text-slate-600">
          {titlu} ({notite.length})
        </h3>
        <button
          type="button"
          onClick={() => void incarcaNotite()}
          className="text-[11px] font-semibold text-slate-500 hover:text-slate-800"
        >
          Actualizează
        </button>
      </div>

      {eroare && <p className="mt-1.5 text-xs text-red-700">{eroare}</p>}

      {incarca ? (
        <p className="mt-2 text-xs text-slate-400">Se încarcă notițele...</p>
      ) : notite.length === 0 ? (
        <p className="mt-2 text-xs text-slate-500">Nicio notiță încă. Lasă un detaliu de acces sau o indicație utilă.</p>
      ) : (
        <ul className="mt-2 max-h-40 space-y-1.5 overflow-y-auto">
          {notite.map((n) => (
            <li key={n.id} className="rounded-lg border border-slate-200 bg-white px-2.5 py-2 text-xs">
              <div className="flex items-center justify-between gap-2">
                <span className="font-bold text-slate-800">
                  {n.autorNume}{' '}
                  <span className="rounded bg-slate-100 px-1.5 py-0.5 text-[10px] font-semibold text-slate-600">
                    {n.autorRol}
                  </span>
                </span>
                <span className="text-[10px] text-slate-400">{formateazaData(n.creataLa)}</span>
              </div>
              <p className="mt-1 text-slate-700">{n.mesaj}</p>
            </li>
          ))}
        </ul>
      )}

      <form onSubmit={handleTrimite} className="mt-2.5 flex gap-2">
        <input
          type="text"
          maxLength={1000}
          value={mesaj}
          onChange={(e) => setMesaj(e.target.value)}
          placeholder="Adaugă o notiță (ex. poarta verde, drum ocolitor)..."
          className="flex-1 rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs"
        />
        <button
          type="submit"
          disabled={trimite || !mesaj.trim()}
          className="rounded-lg bg-slate-900 px-3 py-1.5 text-xs font-semibold text-white hover:bg-slate-800 disabled:opacity-50"
        >
          {trimite ? '...' : 'Trimite'}
        </button>
      </form>
    </div>
  );
}
