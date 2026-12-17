import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link, useParams } from 'react-router-dom';
import { getMiscariStoc, inregistreazaMiscareStoc } from '../api/endpoints';
import { extrageMesajEroare } from '../api/client';
import { Paginare } from '../components/Badge';
import { Grivei } from '../components/Grivei';
import type { MiscareStocDto, TipMiscare } from '../types/api';
import { formateazaData } from '../utils/format';

const PE_PAGINA = 12;

export function StocuriPage() {
  const { id } = useParams();
  const stocId = Number(id);

  const [miscari, setMiscari] = useState<MiscareStocDto[]>([]);
  const [tip, setTip] = useState<TipMiscare>('INTRARE');
  const [cantitate, setCantitate] = useState(10);
  const [dataExpirare, setDataExpirare] = useState('');
  const [pagina, setPagina] = useState(0);

  const [incarca, setIncarca] = useState(true);
  const [salveaza, setSalveaza] = useState(false);
  const [eroare, setEroare] = useState<string | null>(null);
  const [mesaj, setMesaj] = useState<string | null>(null);

  const incarcaIstoric = useCallback(async () => {
    if (!stocId || Number.isNaN(stocId)) {
      setEroare('Id de stoc invalid.');
      setIncarca(false);
      return;
    }
    try {
      const lista = await getMiscariStoc(stocId);
      setMiscari(lista);
      setEroare(null);
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    } finally {
      setIncarca(false);
    }
  }, [stocId]);

  useEffect(() => {
    void incarcaIstoric();
  }, [incarcaIstoric]);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    if (cantitate < 1) {
      setEroare('Cantitatea trebuie să fie cel puțin 1.');
      return;
    }
    setSalveaza(true);
    setEroare(null);
    setMesaj(null);
    try {
      await inregistreazaMiscareStoc(
        stocId,
        tip,
        cantitate,
        tip === 'INTRARE' && dataExpirare ? dataExpirare : undefined,
      );
      setMesaj(
        tip === 'INTRARE'
          ? `Intrare (donație) de ${cantitate} înregistrată cu succes${dataExpirare ? ` (lot FEFO exp. ${dataExpirare})` : ''}.`
          : `Ieșire (distribuire) de ${cantitate} înregistrată cu succes (consum FEFO din loturile care expiră primele).`,
      );
      setDataExpirare('');
      await incarcaIstoric();
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    } finally {
      setSalveaza(false);
    }
  };

  const totalPagini = Math.max(1, Math.ceil(miscari.length / PE_PAGINA));
  const paginaCurenta = Math.min(pagina, totalPagini - 1);
  const randuri = miscari.slice(paginaCurenta * PE_PAGINA, (paginaCurenta + 1) * PE_PAGINA);

  return (
    <div className="mx-auto max-w-4xl space-y-5">
      <div>
        <Link to="/adaposturi" className="text-xs font-medium text-slate-500 hover:text-slate-900">
          ← Înapoi la adăposturi
        </Link>
        <h1 className="mt-1 text-2xl font-bold text-slate-900">Mișcări stoc #{stocId}</h1>
        <p className="text-sm text-slate-600">
          Înregistrează donații (intrări) sau distribuiri (ieșiri) și consultă istoricul complet.
        </p>
      </div>

      {mesaj && (
        <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-800">
          {mesaj}
        </div>
      )}
      {eroare && (
        <div className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">{eroare}</div>
      )}

      <form
        onSubmit={handleSubmit}
        className="grid gap-4 rounded-2xl border border-slate-200 bg-white p-5 shadow-sm sm:grid-cols-4 sm:items-end"
      >
        <div>
          <label className="block text-xs font-semibold text-slate-600" htmlFor="misc-tip">
            Tip mișcare
          </label>
          <select
            id="misc-tip"
            value={tip}
            onChange={(e) => setTip(e.target.value as TipMiscare)}
            className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3 py-2.5 text-sm"
          >
            <option value="INTRARE">INTRARE (Donație / Aprovizionare)</option>
            <option value="IESIRE">IESIRE (Distribuire FEFO)</option>
          </select>
        </div>

        <div>
          <label className="block text-xs font-semibold text-slate-600" htmlFor="misc-cant">
            Cantitate
          </label>
          <input
            id="misc-cant"
            type="number"
            min={1}
            max={1000000}
            value={cantitate}
            onChange={(e) => setCantitate(Number(e.target.value))}
            className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2.5 text-sm"
          />
        </div>

        <div>
          <label className="block text-xs font-semibold text-slate-600" htmlFor="misc-exp">
            Expirare lot FEFO (opțional)
          </label>
          <input
            id="misc-exp"
            type="date"
            disabled={tip !== 'INTRARE'}
            value={tip === 'INTRARE' ? dataExpirare : ''}
            onChange={(e) => setDataExpirare(e.target.value)}
            className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3 py-2.5 text-sm disabled:bg-slate-100 disabled:text-slate-400"
          />
        </div>

        <button
          type="submit"
          disabled={salveaza}
          className="rounded-xl bg-orange-700 px-5 py-2.5 text-sm font-semibold text-white hover:bg-orange-800 disabled:opacity-50"
        >
          {salveaza ? 'Se înregistrează...' : 'Înregistrează mișcarea'}
        </button>
      </form>

      <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white shadow-sm">
        <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
          <thead className="bg-slate-50 text-xs uppercase text-slate-500">
            <tr>
              <th className="px-4 py-3">Data</th>
              <th className="px-4 py-3">Tip</th>
              <th className="px-4 py-3">Cantitate</th>
              <th className="px-4 py-3">Responsabil</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {incarca ? (
              <tr>
                <td colSpan={4} className="px-4 py-6">
                  <Grivei
                    ipostaza="alearga"
                    ton="jucaus"
                    compact
                    mesaj="Se încarcă istoricul mișcărilor de stoc..."
                  />
                </td>
              </tr>
            ) : randuri.length === 0 ? (
              <tr>
                <td colSpan={4} className="px-4 py-6">
                  <Grivei
                    ipostaza="multumit"
                    ton="calm"
                    compact
                    mesaj="Nu există mișcări înregistrate încă pentru acest stoc."
                  />
                </td>
              </tr>
            ) : (
              randuri.map((m) => (
                <tr key={m.id}>
                  <td className="px-4 py-3 text-xs text-slate-600">{formateazaData(m.data)}</td>
                  <td className="px-4 py-3">
                    <span
                      className={`inline-flex rounded-full px-2.5 py-0.5 text-xs font-semibold ${
                        m.tip === 'INTRARE' ? 'bg-emerald-100 text-emerald-800' : 'bg-orange-100 text-orange-800'
                      }`}
                    >
                      {m.tip === 'INTRARE' ? '+ INTRARE' : '- IESIRE'}
                    </span>
                  </td>
                  <td className="px-4 py-3 font-bold text-slate-900">{m.cantitate}</td>
                  <td className="px-4 py-3 text-slate-700">{m.responsabil}</td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>

      <Paginare
        pagina={paginaCurenta}
        totalPagini={totalPagini}
        totalElemente={miscari.length}
        onSchimba={setPagina}
      />
    </div>
  );
}
