import { useCallback, useEffect, useState } from 'react';
import {
  aprobaInscriereVoluntar,
  getEfortVoluntari,
  getInscrieriVoluntari,
  respingeInscriereVoluntar,
} from '../api/endpoints';
import { extrageMesajEroare } from '../api/client';
import { Grivei } from '../components/Grivei';
import type { InscriereVoluntarDto, StareEfortVoluntarDto } from '../types/api';
import { ETICHETE_ABILITATE, formateazaData } from '../utils/format';

/** Panoul coordonatorului pentru aprobarea înscrierilor de voluntari și monitorizarea efortului pe tură (Etapa 5). */
export function InscrieriVoluntariPage() {
  const [inscrieri, setInscrieri] = useState<InscriereVoluntarDto[]>([]);
  const [efort, setEfort] = useState<StareEfortVoluntarDto[]>([]);
  const [motiveRespingere, setMotiveRespingere] = useState<Record<number, string>>({});
  const [parolaGenerata, setParolaGenerata] = useState<{ email: string; parola: string } | null>(null);
  const [incarca, setIncarca] = useState(true);
  const [eroare, setEroare] = useState<string | null>(null);
  const [mesaj, setMesaj] = useState<string | null>(null);

  const incarcaDate = useCallback(async () => {
    setIncarca(true);
    try {
      const [ins, ef] = await Promise.all([getInscrieriVoluntari(), getEfortVoluntari()]);
      setInscrieri(ins);
      setEfort(ef);
      setEroare(null);
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    } finally {
      setIncarca(false);
    }
  }, []);

  useEffect(() => {
    void incarcaDate();
  }, [incarcaDate]);

  const handleAproba = async (id: number) => {
    setEroare(null);
    setMesaj(null);
    setParolaGenerata(null);
    try {
      const rez = await aprobaInscriereVoluntar(id);
      setMesaj(`Voluntarul ${rez.nume} a fost aprobat și notificat prin Outbox.`);
      if (rez.parolaTemporara) {
        setParolaGenerata({ email: rez.email, parola: rez.parolaTemporara });
      }
      await incarcaDate();
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    }
  };

  const handleRespinge = async (id: number) => {
    const motiv = (motiveRespingere[id] ?? '').trim();
    if (!motiv) {
      setEroare('Introdu motivul respingerii.');
      return;
    }
    setEroare(null);
    setMesaj(null);
    try {
      await respingeInscriereVoluntar(id, motiv);
      setMesaj(`Cererea de înscriere #${id} a fost respinsă.`);
      await incarcaDate();
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    }
  };

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Voluntari: înscrieri și limita de efort</h1>
        <p className="text-xs text-slate-500">
          Aprobă voluntarii noi din județele tale și urmărește orele/misiunile lucrate pe tura curentă.
        </p>
      </div>

      {mesaj && (
        <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-800">
          {mesaj}
        </div>
      )}
      {parolaGenerata && (
        <div className="rounded-xl border border-indigo-200 bg-indigo-50 px-4 py-3 text-xs text-indigo-950">
          <strong>Cont VOLUNTAR creat:</strong> {parolaGenerata.email} · Parolă temporară:{' '}
          <span className="rounded bg-white px-2 py-0.5 font-mono font-bold">{parolaGenerata.parola}</span>
        </div>
      )}
      {eroare && (
        <Grivei ipostaza="calm" ton="calm" compact dimensiune="mic" titlu="Atenție" mesaj={eroare} />
      )}

      {/* Înscrieri */}
      <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
        <h2 className="text-base font-bold text-slate-900">Cereri de înscriere ({inscrieri.length})</h2>
        {incarca ? (
          <p className="mt-3 text-xs text-slate-500">Se încarcă...</p>
        ) : inscrieri.length === 0 ? (
          <p className="mt-3 text-xs text-slate-500">Nicio cerere de înscriere în județele tale.</p>
        ) : (
          <div className="mt-3 space-y-3">
            {inscrieri.map((ins) => (
              <div key={ins.id} className="rounded-xl border border-slate-200 bg-slate-50/70 p-4 text-xs">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <span className="text-sm font-bold text-slate-900">{ins.nume}</span> · {ins.email} · {ins.telefon}
                    <div className="text-slate-600">
                      {ins.judetNume} ({ins.judetCod}) · {ins.zona} · Disponibilitate: {ins.disponibilitateText}
                    </div>
                  </div>
                  <span
                    className={`rounded-full px-2.5 py-0.5 font-bold ${
                      ins.stare === 'APROBATA'
                        ? 'bg-emerald-100 text-emerald-800'
                        : ins.stare === 'RESPINSA'
                          ? 'bg-red-100 text-red-800'
                          : 'bg-amber-100 text-amber-900'
                    }`}
                  >
                    {ins.stare}
                  </span>
                </div>

                <div className="mt-2 flex flex-wrap gap-1">
                  {ins.abilitati.map((ab) => (
                    <span key={ab} className="rounded bg-white px-2 py-0.5 font-semibold text-slate-700 ring-1 ring-slate-200">
                      {ETICHETE_ABILITATE[ab]}
                    </span>
                  ))}
                </div>

                {ins.stare === 'IN_ASTEPTARE' && (
                  <div className="mt-3 flex flex-wrap items-center gap-2">
                    <button
                      type="button"
                      onClick={() => void handleAproba(ins.id)}
                      className="rounded-lg bg-emerald-700 px-3 py-1.5 font-semibold text-white hover:bg-emerald-800"
                    >
                      Aprobă și creează cont
                    </button>
                    <input
                      type="text"
                      value={motiveRespingere[ins.id] ?? ''}
                      onChange={(e) => setMotiveRespingere((p) => ({ ...p, [ins.id]: e.target.value }))}
                      placeholder="Motiv respingere..."
                      className="flex-1 rounded-lg border border-slate-300 bg-white px-2.5 py-1.5 text-xs"
                    />
                    <button
                      type="button"
                      onClick={() => void handleRespinge(ins.id)}
                      className="rounded-lg border border-red-300 bg-white px-3 py-1.5 font-semibold text-red-700 hover:bg-red-50"
                    >
                      Respinge
                    </button>
                  </div>
                )}
                <div className="mt-1.5 text-[10px] text-slate-400">Trimisă la {formateazaData(ins.creataLa)}</div>
              </div>
            ))}
          </div>
        )}
      </section>

      {/* Monitorizare efort voluntari */}
      <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
        <h2 className="text-base font-bold text-slate-900">Efort pe tura curentă ({efort.length} voluntari)</h2>
        <div className="mt-3 overflow-x-auto">
          <table className="min-w-full divide-y divide-slate-200 text-left text-xs">
            <thead className="bg-slate-50 uppercase text-slate-500">
              <tr>
                <th className="px-3 py-2">Voluntar</th>
                <th className="px-3 py-2">Tură</th>
                <th className="px-3 py-2">Ore</th>
                <th className="px-3 py-2">Misiuni</th>
                <th className="px-3 py-2">Stare efort</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {efort.map((e) => (
                <tr key={e.voluntarId} className={e.pestePrag ? 'bg-red-50/70' : e.aproapeDePrag ? 'bg-amber-50/60' : ''}>
                  <td className="px-3 py-2 font-semibold text-slate-900">
                    {e.voluntarNume} ({e.judetCod})
                  </td>
                  <td className="px-3 py-2">{e.turaActiva ? 'Activă' : 'Neîncepută'}</td>
                  <td className="px-3 py-2">
                    {e.oreLucrate.toFixed(1)} / {e.pragOre} h
                  </td>
                  <td className="px-3 py-2">
                    {e.misiuniFinalizate} / {e.pragMisiuni}
                  </td>
                  <td className="px-3 py-2">
                    {e.pestePrag ? (
                      <span className="rounded-full bg-red-100 px-2 py-0.5 font-bold text-red-800">Peste prag (pauză)</span>
                    ) : e.aproapeDePrag ? (
                      <span className="rounded-full bg-amber-100 px-2 py-0.5 font-semibold text-amber-900">Aproape de prag</span>
                    ) : (
                      <span className="rounded-full bg-emerald-100 px-2 py-0.5 font-semibold text-emerald-800">OK</span>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>
    </div>
  );
}
