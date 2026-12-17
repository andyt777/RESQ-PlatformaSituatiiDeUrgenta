import { useCallback, useEffect, useState } from 'react';
import { getAuditAdmin, getUtilizatoriAdmin, verificaIntegritateAudit, type RaportIntegritateAuditDto } from '../api/endpoints';
import { extrageMesajEroare } from '../api/client';
import { Paginare } from '../components/Badge';
import { Grivei } from '../components/Grivei';
import type { JurnalAuditDto, PaginaDto, TipActiune, UtilizatorDto } from '../types/api';
import { formateazaData } from '../utils/format';

const ACTIUNI: TipActiune[] = [
  'CONFIRMARE_ALOCARE',
  'MODIFICARE_ALOCARE',
  'MISCARE_STOC',
  'SCHIMBARE_NIVEL',
  'UNIRE_DUPLICATE',
  'PORNIRE_MISIUNE',
  'FINALIZARE_MISIUNE',
  'COD_CONFIRMARE_GRESIT',
  'DEBLOCARE_MISIUNE',
  'CREARE_ADAPOST',
  'EDITARE_ADAPOST',
  'ADMINISTRARE_UTILIZATOR',
  'DECONECTARE',
  'REANTRENARE_ML',
  'CREARE_INCIDENT',
  'INCHIDERE_INCIDENT',
  'GESTIONARE_ZONA_HARTA',
  'VERIFICARE_CERERE',
];

function formateazaJson(detalii: string | null): string {
  if (!detalii) return '—';
  try {
    return JSON.stringify(JSON.parse(detalii), null, 2);
  } catch {
    return detalii;
  }
}

export function AuditPage() {
  const [utilizatori, setUtilizatori] = useState<UtilizatorDto[]>([]);
  const [utilizatorId, setUtilizatorId] = useState<number | ''>('');
  const [actiune, setActiune] = useState<TipActiune | ''>('');
  const [de, setDe] = useState('');
  const [pana, setPana] = useState('');
  const [pagina, setPagina] = useState(0);

  const [date, setDate] = useState<PaginaDto<JurnalAuditDto> | null>(null);
  const [expandatId, setExpandatId] = useState<number | null>(null);
  const [incarca, setIncarca] = useState(true);
  const [eroare, setEroare] = useState<string | null>(null);
  const [raportLant, setRaportLant] = useState<RaportIntegritateAuditDto | null>(null);
  const [verificaLantInCurs, setVerificaLantInCurs] = useState(false);

  const handleVerificaLant = async () => {
    setVerificaLantInCurs(true);
    setEroare(null);
    try {
      setRaportLant(await verificaIntegritateAudit());
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    } finally {
      setVerificaLantInCurs(false);
    }
  };

  useEffect(() => {
    void getUtilizatoriAdmin().then(setUtilizatori).catch(() => {});
  }, []);

  const incarcaAudit = useCallback(async () => {
    setIncarca(true);
    try {
      const raspuns = await getAuditAdmin({
        utilizator: utilizatorId,
        actiune,
        de: de || undefined,
        pana: pana || undefined,
        pagina,
        dimensiune: 20,
      });
      setDate(raspuns);
      setEroare(null);
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    } finally {
      setIncarca(false);
    }
  }, [utilizatorId, actiune, de, pana, pagina]);

  useEffect(() => {
    void incarcaAudit();
  }, [incarcaAudit]);

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Jurnal de audit</h1>
          <p className="text-sm text-slate-600">
            Evidență imuabilă protejată cu lanț criptografic SHA-256.
          </p>
        </div>
        <button
          type="button"
          disabled={verificaLantInCurs}
          onClick={() => void handleVerificaLant()}
          className="rounded-xl bg-slate-900 px-4 py-2 text-xs font-semibold text-white hover:bg-slate-800 disabled:opacity-50"
        >
          {verificaLantInCurs ? 'Se verifică...' : 'Verifică integritatea lanțului SHA-256'}
        </button>
      </div>

      {raportLant && (
        <div
          className={`rounded-xl border px-4 py-3 text-sm ${
            raportLant.intact
              ? 'border-emerald-300 bg-emerald-50 text-emerald-950'
              : 'border-red-300 bg-red-50 text-red-900 font-semibold'
          }`}
        >
          {raportLant.mesaj}
        </div>
      )}

      <div className="grid gap-3 rounded-2xl border border-slate-200 bg-white p-4 shadow-sm sm:grid-cols-2 lg:grid-cols-4">
        <select
          value={utilizatorId}
          onChange={(e) => {
            setUtilizatorId(e.target.value ? Number(e.target.value) : '');
            setPagina(0);
          }}
          className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
        >
          <option value="">Toți utilizatorii</option>
          {utilizatori.map((u) => (
            <option key={u.id} value={u.id}>
              {u.nume} ({u.rol})
            </option>
          ))}
        </select>

        <select
          value={actiune}
          onChange={(e) => {
            setActiune(e.target.value as TipActiune | '');
            setPagina(0);
          }}
          className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
        >
          <option value="">Toate acțiunile</option>
          {ACTIUNI.map((a) => (
            <option key={a} value={a}>
              {a}
            </option>
          ))}
        </select>

        <input
          type="date"
          aria-label="De la data"
          value={de}
          onChange={(e) => {
            setDe(e.target.value);
            setPagina(0);
          }}
          className="rounded-xl border border-slate-300 px-3 py-2 text-sm"
        />

        <input
          type="date"
          aria-label="Până la data"
          value={pana}
          onChange={(e) => {
            setPana(e.target.value);
            setPagina(0);
          }}
          className="rounded-xl border border-slate-300 px-3 py-2 text-sm"
        />
      </div>

      {eroare && (
        <Grivei ipostaza="calm" ton="calm" compact dimensiune="mic" titlu="Eroare la citirea jurnalului" mesaj={eroare} />
      )}

      <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white shadow-sm">
        <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
          <thead className="bg-slate-50 text-xs uppercase text-slate-500">
            <tr>
              <th className="px-4 py-3">Data</th>
              <th className="px-4 py-3">Utilizator</th>
              <th className="px-4 py-3">Acțiune</th>
              <th className="px-4 py-3">Entitate</th>
              <th className="px-4 py-3">Detalii</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {incarca ? (
              <tr>
                <td colSpan={5} className="px-4 py-6">
                  <Grivei
                    ipostaza="alearga"
                    ton="calm"
                    compact
                    mesaj="Se încarcă înregistrările din jurnalul de audit..."
                  />
                </td>
              </tr>
            ) : !date || date.continut.length === 0 ? (
              <tr>
                <td colSpan={5} className="px-4 py-6">
                  <Grivei
                    ipostaza="adulmeca"
                    ton="calm"
                    compact
                    titlu="Nicio intrare în jurnal"
                    mesaj="Nu există acțiuni auditate care să corespundă filtrelor selectate."
                  />
                </td>
              </tr>
            ) : (
              date.continut.map((j) => {
                const deschis = expandatId === j.id;
                return (
                  <tr key={j.id} className="align-top hover:bg-slate-50">
                    <td className="whitespace-nowrap px-4 py-3 text-xs text-slate-600">{formateazaData(j.data)}</td>
                    <td className="px-4 py-3 text-xs font-medium text-slate-800">
                      {j.utilizatorNume ?? 'Sistem'}
                    </td>
                    <td className="px-4 py-3">
                      <span className="rounded-md bg-slate-100 px-2 py-0.5 font-mono text-[11px] font-semibold text-slate-800">
                        {j.actiune}
                      </span>
                    </td>
                    <td className="whitespace-nowrap px-4 py-3 text-xs text-slate-600">
                      {j.entitate}
                      {j.entitateId !== null ? ` #${j.entitateId}` : ''}
                    </td>
                    <td className="max-w-md px-4 py-3 text-xs">
                      {j.detalii ? (
                        <div>
                          <button
                            type="button"
                            onClick={() => setExpandatId(deschis ? null : j.id)}
                            className="font-medium text-indigo-700 hover:underline"
                          >
                            {deschis ? 'Ascunde JSON' : 'Vezi detalii'}
                          </button>
                          {deschis && (
                            <pre className="mt-2 max-h-48 overflow-auto rounded-lg bg-slate-900 p-2.5 text-[11px] text-slate-100">
                              {formateazaJson(j.detalii)}
                            </pre>
                          )}
                        </div>
                      ) : (
                        <span className="text-slate-400">—</span>
                      )}
                    </td>
                  </tr>
                );
              })
            )}
          </tbody>
        </table>
      </div>

      {date && (
        <Paginare
          pagina={date.pagina}
          totalPagini={date.totalPagini}
          totalElemente={date.totalElemente}
          onSchimba={setPagina}
        />
      )}
    </div>
  );
}
