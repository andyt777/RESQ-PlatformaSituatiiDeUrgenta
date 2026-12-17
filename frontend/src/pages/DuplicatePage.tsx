import { useCallback, useEffect, useState } from 'react';
import { getGrupuriDuplicate, rezolvaGrupDuplicat } from '../api/endpoints';
import { extrageMesajEroare } from '../api/client';
import { BadgeUrgenta, EtichetaSugestieAi } from '../components/Badge';
import { ButonFeedbackAi } from '../components/ButonFeedbackAi';
import { Grivei } from '../components/Grivei';
import type { GrupDuplicatDto } from '../types/api';
import { formateazaData } from '../utils/format';

export function DuplicatePage() {
  const [grupuri, setGrupuri] = useState<GrupDuplicatDto[]>([]);
  const [selectate, setSelectate] = useState<Record<number, number>>({});
  const [incarca, setIncarca] = useState(true);
  const [proceseazaId, setProceseazaId] = useState<number | null>(null);
  const [eroare, setEroare] = useState<string | null>(null);
  const [mesaj, setMesaj] = useState<string | null>(null);

  const incarcaGrupuri = useCallback(async () => {
    try {
      const lista = await getGrupuriDuplicate();
      setGrupuri(lista);
      const implicite: Record<number, number> = {};
      for (const g of lista) {
        if (g.cereri.length > 0) {
          implicite[g.id] = g.cereri[0].id;
        }
      }
      setSelectate(implicite);
      setEroare(null);
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    } finally {
      setIncarca(false);
    }
  }, []);

  useEffect(() => {
    void incarcaGrupuri();
  }, [incarcaGrupuri]);

  const handleUneste = async (grupId: number) => {
    const repId = selectate[grupId];
    if (!repId) return;
    setProceseazaId(grupId);
    setEroare(null);
    setMesaj(null);
    try {
      await rezolvaGrupDuplicat(grupId, { cerereReprezentativaId: repId });
      setMesaj(`Grupul #${grupId} a fost unit. Celelalte cereri au fost marcate DUPLICAT.`);
      await incarcaGrupuri();
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    } finally {
      setProceseazaId(null);
    }
  };

  const handleRespinge = async (grupId: number) => {
    setProceseazaId(grupId);
    setEroare(null);
    setMesaj(null);
    try {
      await rezolvaGrupDuplicat(grupId, { respinge: true });
      setMesaj(`Grupul #${grupId} a fost desfăcut; cererile rămân separate.`);
      await incarcaGrupuri();
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    } finally {
      setProceseazaId(null);
    }
  };

  return (
    <div className="space-y-5">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Posibile cereri duplicate</h1>
        <p className="mt-1 text-sm text-slate-600">
          Alege cererea reprezentativă pentru fiecare grup propus de serviciul ML sau respinge gruparea. Nimic nu se unește automat.
        </p>
      </div>

      {mesaj && (
        <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-800">
          {mesaj}
        </div>
      )}
      {eroare && (
        <Grivei ipostaza="calm" ton="calm" compact dimensiune="mic" titlu="Eroare la procesarea duplicatelor" mesaj={eroare} />
      )}

      {incarca ? (
        <Grivei
          ipostaza="adulmeca"
          ton="jucaus"
          titlu="Grivei adulmecă posibilele cereri duplicate"
          mesaj="Verificăm similaritatea textului, distanța geografică și fereastra de timp dintre solicitările noi..."
        />
      ) : grupuri.length === 0 ? (
        <Grivei
          ipostaza="multumit"
          ton="jucaus"
          titlu="Niciun grup de duplicate nerezolvat"
          mesaj="Nu există posibile cereri duplicate în așteptarea deciziei tale în acest moment."
        />
      ) : (
        <div className="space-y-5">
          {grupuri.map((g) => (
            <div key={g.id} className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-100 pb-3">
                <div>
                  <h2 className="flex flex-wrap items-center gap-2 text-base font-bold text-slate-900">
                    Grup #{g.id} ({g.cereri.length} cereri)
                    <EtichetaSugestieAi titlu="Grup propus automat de modelul ML de detectare a duplicatelor; nimic nu se unește fără decizia ta." />
                  </h2>
                  <p className="text-xs text-slate-500">Propus automat la {formateazaData(g.dataCreare)}</p>
                  {g.explicatie && (
                    <div className="mt-1.5 flex flex-wrap items-center gap-1.5 text-xs">
                      <span className="font-semibold text-amber-900">Ce i-a dat de bănuit:</span>
                      <span className="text-slate-700">{g.explicatie}</span>
                      {g.cuvinteComune &&
                        g.cuvinteComune.map((cuv) => (
                          <span
                            key={cuv}
                            className="rounded bg-amber-100 px-1.5 py-0.5 font-mono text-[10px] font-semibold text-amber-900"
                          >
                            {cuv}
                          </span>
                        ))}
                    </div>
                  )}
                </div>
                <div className="flex flex-wrap items-center gap-2">
                  <ButonFeedbackAi tipSugestie="DUPLICAT" entitateId={g.id} />
                  <button
                    type="button"
                    disabled={proceseazaId === g.id}
                    onClick={() => void handleRespinge(g.id)}
                    className="rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                  >
                    Respinge (nu sunt duplicate)
                  </button>
                  <button
                    type="button"
                    disabled={proceseazaId === g.id || !selectate[g.id]}
                    onClick={() => void handleUneste(g.id)}
                    className="rounded-xl bg-orange-700 px-4 py-2 text-xs font-semibold text-white hover:bg-orange-800 disabled:opacity-50"
                  >
                    Unește pe cea selectată
                  </button>
                </div>
              </div>

              <div className="mt-4 grid gap-3 md:grid-cols-2">
                {g.cereri.map((c) => {
                  const aleasa = selectate[g.id] === c.id;
                  return (
                    <label
                      key={c.id}
                      className={`block cursor-pointer rounded-xl border p-4 transition ${
                        aleasa
                          ? 'border-orange-500 bg-orange-50/50 ring-1 ring-orange-500'
                          : 'border-slate-200 hover:bg-slate-50'
                      }`}
                    >
                      <div className="flex items-center justify-between gap-2">
                        <div className="flex items-center gap-2">
                          <input
                            type="radio"
                            name={`grup-${g.id}`}
                            checked={aleasa}
                            onChange={() => setSelectate((prev) => ({ ...prev, [g.id]: c.id }))}
                            className="h-4 w-4 accent-orange-700"
                          />
                          <span className="font-mono text-xs font-bold text-slate-900">{c.codUrmarire}</span>
                        </div>
                        <BadgeUrgenta nivel={c.nivelUrgenta} />
                      </div>
                      <p className="mt-2 text-sm text-slate-800">{c.descriere}</p>
                      <div className="mt-2 text-xs text-slate-500">
                        {c.adresa} • {c.nrPersoane} pers. • Scor {c.scor.toFixed(1)}
                      </div>
                      <div className="mt-1 text-[11px] text-slate-400">
                        Trimisă la {formateazaData(c.dataCreare)}
                      </div>
                    </label>
                  );
                })}
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
