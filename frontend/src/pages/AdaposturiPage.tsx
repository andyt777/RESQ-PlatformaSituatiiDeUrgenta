import { useCallback, useEffect, useMemo, useState, type FormEvent } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import QRCode from 'qrcode';
import {
  checkinQrAdapost,
  creeazaAdapost,
  editeazaAdapost,
  getAdaposturi,
  getJudete,
  getQrAdapost,
  getStocuriAdapost,
} from '../api/endpoints';
import { extrageMesajEroare } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { HartaLeaflet } from '../components/HartaLeaflet';
import { EtichetaSugestieAi, Paginare } from '../components/Badge';
import { Grivei } from '../components/Grivei';
import type { AdapostDto, AdapostRequest, JudetDto, StocDto } from '../types/api';
import {
  CENTRU_ROMANIA,
  COORDONATE_JUDETE,
  ETICHETE_STARE_CLADIRE,
  formateazaData,
  formateazaOreEpuizare,
} from '../utils/format';

const PE_PAGINA = 8;

const FORMULAR_GOL: AdapostRequest = {
  nume: '',
  adresa: '',
  latitudine: COORDONATE_JUDETE.GL[0],
  longitudine: COORDONATE_JUDETE.GL[1],
  capacitate: 100,
  ocupare: 0,
  judetCod: 'GL',
  acceptaAnimale: false,
};

export function AdaposturiPage() {
  const { utilizator } = useAuth();
  const [searchParams] = useSearchParams();
  const [judete, setJudete] = useState<JudetDto[]>([]);
  const [filtruJudet, setFiltruJudet] = useState('');
  const [cautare, setCautare] = useState('');
  const [pagina, setPagina] = useState(0);

  const [adaposturi, setAdaposturi] = useState<AdapostDto[]>([]);
  const [selectatId, setSelectatId] = useState<number | null>(() => {
    const s = searchParams.get('selectat');
    return s ? Number(s) : null;
  });
  const [stocuri, setStocuri] = useState<StocDto[]>([]);
  const [incarcaStocuri, setIncarcaStocuri] = useState(false);

  const [formularDeschis, setFormularDeschis] = useState(false);
  const [editId, setEditId] = useState<number | null>(null);
  const [form, setForm] = useState<AdapostRequest>(FORMULAR_GOL);
  const [salveaza, setSalveaza] = useState(false);

  const [incarca, setIncarca] = useState(true);
  const [eroare, setEroare] = useState<string | null>(null);
  const [mesaj, setMesaj] = useState<string | null>(null);
  const [qrAdapost, setQrAdapost] = useState<{ adapost: AdapostDto; dataUrl: string } | null>(null);
  const [qrInCurs, setQrInCurs] = useState(false);

  const deschideQr = async (a: AdapostDto) => {
    setEroare(null);
    try {
      const actualizat = await getQrAdapost(a.id);
      const cod = actualizat.codQrCheckin ?? `QR-${actualizat.judetCod}-${actualizat.id}`;
      const dataUrl = await QRCode.toDataURL(cod, { width: 180, margin: 1 });
      setQrAdapost({ adapost: actualizat, dataUrl });
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    }
  };

  const executaCheckInQr = async (delta: number) => {
    if (!qrAdapost || !qrAdapost.adapost.codQrCheckin) return;
    setQrInCurs(true);
    setEroare(null);
    try {
      const actualizat = await checkinQrAdapost(qrAdapost.adapost.id, qrAdapost.adapost.codQrCheckin, delta);
      setQrAdapost({ ...qrAdapost, adapost: actualizat });
      setAdaposturi((prev) => prev.map((x) => (x.id === actualizat.id ? actualizat : x)));
      setMesaj(
        `Check-in QR (${delta > 0 ? `+${delta}` : delta} pers.) înregistrat la ${actualizat.nume}: ${actualizat.ocupare}/${actualizat.capacitate}.`,
      );
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    } finally {
      setQrInCurs(false);
    }
  };

  const incarcaAdaposturi = useCallback(async () => {
    try {
      const lista = await getAdaposturi(filtruJudet || undefined);
      setAdaposturi(lista);
      setEroare(null);
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    } finally {
      setIncarca(false);
    }
  }, [filtruJudet]);

  useEffect(() => {
    void getJudete().then(setJudete).catch(() => {});
  }, []);

  useEffect(() => {
    setIncarca(true);
    setPagina(0);
    void incarcaAdaposturi();
  }, [incarcaAdaposturi]);

  useEffect(() => {
    if (!selectatId) {
      setStocuri([]);
      return;
    }
    let activ = true;
    setIncarcaStocuri(true);
    void getStocuriAdapost(selectatId)
      .then((lista) => {
        if (activ) setStocuri(lista);
      })
      .catch((err) => {
        if (activ) setEroare(extrageMesajEroare(err));
      })
      .finally(() => {
        if (activ) setIncarcaStocuri(false);
      });
    return () => {
      activ = false;
    };
  }, [selectatId]);

  const filtrate = useMemo(() => {
    const q = cautare.trim().toLowerCase();
    return q
      ? adaposturi.filter(
          (a) =>
            a.nume.toLowerCase().includes(q) ||
            a.adresa.toLowerCase().includes(q) ||
            a.judetNume.toLowerCase().includes(q),
        )
      : adaposturi;
  }, [adaposturi, cautare]);

  const totalPagini = Math.max(1, Math.ceil(filtrate.length / PE_PAGINA));
  const paginaCurenta = Math.min(pagina, totalPagini - 1);
  const randuri = filtrate.slice(paginaCurenta * PE_PAGINA, (paginaCurenta + 1) * PE_PAGINA);

  const deschideNou = () => {
    setEditId(null);
    setForm(FORMULAR_GOL);
    setFormularDeschis(true);
    setEroare(null);
    setMesaj(null);
  };

  const deschideEditare = (a: AdapostDto) => {
    setEditId(a.id);
    setForm({
      nume: a.nume,
      adresa: a.adresa,
      latitudine: a.latitudine,
      longitudine: a.longitudine,
      capacitate: a.capacitate,
      ocupare: a.ocupare,
      judetCod: a.judetCod,
      acceptaAnimale: Boolean(a.acceptaAnimale),
    });
    setFormularDeschis(true);
    setEroare(null);
    setMesaj(null);
  };

  const handleSalveaza = async (e: FormEvent) => {
    e.preventDefault();
    if (!form.nume.trim() || !form.adresa.trim()) {
      setEroare('Numele și adresa sunt obligatorii.');
      return;
    }
    if (form.ocupare > form.capacitate) {
      setEroare('Ocuparea nu poate depăși capacitatea adăpostului.');
      return;
    }
    setSalveaza(true);
    setEroare(null);
    setMesaj(null);
    try {
      if (editId) {
        const salvat = await editeazaAdapost(editId, form);
        setMesaj(`Adăpostul „${salvat.nume}” a fost actualizat.`);
      } else {
        const salvat = await creeazaAdapost(form);
        setMesaj(`Adăpostul „${salvat.nume}” a fost adăugat (cu stocurile inițiale create automat).`);
      }
      setFormularDeschis(false);
      await incarcaAdaposturi();
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    } finally {
      setSalveaza(false);
    }
  };

  const adapostSelectat = adaposturi.find((a) => a.id === selectatId) ?? null;

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Adăposturi și stocuri</h1>
          <p className="text-xs text-slate-500">
            Vizualizează gradul de ocupare, stocurile pe resurse și prognoza în zile.
          </p>
        </div>
        <button
          type="button"
          onClick={deschideNou}
          className="rounded-xl bg-orange-700 px-4 py-2.5 text-sm font-semibold text-white hover:bg-orange-800"
        >
          + Adaugă adăpost
        </button>
      </div>

      {mesaj && (
        <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-800">
          {mesaj}
        </div>
      )}
      {eroare && (
        <div className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">{eroare}</div>
      )}

      {/* Formular adăugare / editare adăpost */}
      {formularDeschis && (
        <form onSubmit={handleSalveaza} className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
          <div className="flex items-center justify-between border-b border-slate-100 pb-3">
            <h2 className="text-base font-bold text-slate-900">
              {editId ? `Editează adăpost #${editId}` : 'Adăpost nou'}
            </h2>
            <button
              type="button"
              onClick={() => setFormularDeschis(false)}
              className="text-xs font-semibold text-slate-500 hover:text-slate-900"
            >
              Închide ✕
            </button>
          </div>

          <div className="mt-4 grid gap-4 sm:grid-cols-2">
            <div>
              <label className="block text-xs font-semibold text-slate-600" htmlFor="adap-nume">
                Nume adăpost
              </label>
              <input
                id="adap-nume"
                required
                value={form.nume}
                onChange={(e) => setForm({ ...form, nume: e.target.value })}
                className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-600" htmlFor="adap-judet">
                Județ
              </label>
              <select
                id="adap-judet"
                value={form.judetCod}
                onChange={(e) => {
                  const cod = e.target.value;
                  const coord = COORDONATE_JUDETE[cod];
                  setForm({
                    ...form,
                    judetCod: cod,
                    latitudine: coord ? coord[0] : form.latitudine,
                    longitudine: coord ? coord[1] : form.longitudine,
                  });
                }}
                className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
              >
                {judete.map((j) => (
                  <option key={j.id} value={j.cod}>
                    {j.nume} ({j.cod})
                  </option>
                ))}
              </select>
            </div>
            <div className="sm:col-span-2">
              <label className="block text-xs font-semibold text-slate-600" htmlFor="adap-adresa">
                Adresă
              </label>
              <input
                id="adap-adresa"
                required
                value={form.adresa}
                onChange={(e) => setForm({ ...form, adresa: e.target.value })}
                className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-600" htmlFor="adap-cap">
                Capacitate (locuri)
              </label>
              <input
                id="adap-cap"
                type="number"
                min={1}
                required
                value={form.capacitate}
                onChange={(e) => setForm({ ...form, capacitate: Number(e.target.value) })}
                className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-600" htmlFor="adap-ocup">
                Ocupare curentă
              </label>
              <input
                id="adap-ocup"
                type="number"
                min={0}
                required
                value={form.ocupare}
                onChange={(e) => setForm({ ...form, ocupare: Number(e.target.value) })}
                className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <label className="sm:col-span-2 flex items-center gap-2 text-xs font-semibold text-slate-700 cursor-pointer">
              <input
                type="checkbox"
                checked={Boolean(form.acceptaAnimale)}
                onChange={(e) => setForm({ ...form, acceptaAnimale: e.target.checked })}
                className="h-4 w-4 rounded"
              />
              Adăpostul acceptă animale de companie
            </label>
          </div>

          <div className="mt-4">
            <div className="mb-1.5 text-xs text-slate-500">
              Click pe hartă pentru coordonate: ({form.latitudine.toFixed(4)}, {form.longitudine.toFixed(4)})
            </div>
            <HartaLeaflet
              centru={[form.latitudine || CENTRU_ROMANIA[0], form.longitudine || CENTRU_ROMANIA[1]]}
              zoom={11}
              inaltime="h-56"
              punctSelectat={[form.latitudine, form.longitudine]}
              onSelecteazaPunct={(lat, lon) => setForm((f) => ({ ...f, latitudine: lat, longitudine: lon }))}
            />
          </div>

          <div className="mt-4 flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setFormularDeschis(false)}
              className="rounded-xl border border-slate-300 px-4 py-2 text-sm text-slate-700"
            >
              Anulează
            </button>
            <button
              type="submit"
              disabled={salveaza}
              className="rounded-xl bg-orange-700 px-5 py-2 text-sm font-semibold text-white hover:bg-orange-800 disabled:opacity-50"
            >
              {salveaza ? 'Se salvează...' : 'Salvează'}
            </button>
          </div>
        </form>
      )}

      {/* Filtre */}
      <div className="grid gap-3 rounded-2xl border border-slate-200 bg-white p-4 shadow-sm sm:grid-cols-2">
        <input
          type="search"
          value={cautare}
          onChange={(e) => {
            setCautare(e.target.value);
            setPagina(0);
          }}
          placeholder="Caută adăpost după nume sau adresă..."
          className="rounded-xl border border-slate-300 px-3 py-2 text-sm"
        />
        <select
          value={filtruJudet}
          onChange={(e) => setFiltruJudet(e.target.value)}
          className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
        >
          <option value="">Toate județele</option>
          {judete.map((j) => (
            <option key={j.id} value={j.cod}>
              {j.nume} ({j.cod})
            </option>
          ))}
        </select>
      </div>

      {/* Lista adăposturi */}
      <div className="grid gap-4 md:grid-cols-2">
        {incarca ? (
          <div className="col-span-full">
            <Grivei
              ipostaza="alearga"
              ton="jucaus"
              titlu="Se încarcă adăposturile"
              mesaj="Grivei verifică gradul de ocupare și stocurile disponibile din adăposturi..."
            />
          </div>
        ) : randuri.length === 0 ? (
          <div className="col-span-full">
            <Grivei
              ipostaza="adulmeca"
              ton="jucaus"
              titlu="Niciun adăpost găsit"
              mesaj="Nu există adăposturi care să corespundă căutării sau județului selectat."
            />
          </div>
        ) : (
          randuri.map((a) => {
            const procent = Math.round(a.gradOcupare * 100);
            const activ = selectatId === a.id;
            return (
              <div
                key={a.id}
                className={`rounded-2xl border bg-white p-5 shadow-sm transition ${
                  activ ? 'border-orange-500 ring-1 ring-orange-500' : 'border-slate-200'
                }`}
              >
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <h3 className="text-base font-bold text-slate-900">{a.nume}</h3>
                    <p className="text-xs text-slate-500">
                      {a.adresa} • {a.judetNume} ({a.judetCod})
                    </p>
                    <div className="mt-1 flex flex-wrap gap-1.5 text-[11px]">
                      {a.acceptaAnimale && (
                        <span className="rounded-full bg-sky-100 px-2 py-0.5 font-semibold text-sky-900">
                          Acceptă animale ✓
                        </span>
                      )}
                      {a.stareCladire && (
                        <span
                          className={`rounded-full px-2 py-0.5 font-semibold ${
                            a.stareCladire === 'SIGURA'
                              ? 'bg-emerald-100 text-emerald-800'
                              : a.stareCladire === 'PERICULOASA'
                                ? 'bg-red-100 text-red-800'
                                : 'bg-amber-100 text-amber-900'
                          }`}
                        >
                          Clădire: {ETICHETE_STARE_CLADIRE[a.stareCladire] ?? a.stareCladire}
                        </span>
                      )}
                    </div>
                  </div>
                  <span
                    className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${
                      procent >= 90
                        ? 'bg-red-100 text-red-800'
                        : procent >= 70
                          ? 'bg-amber-100 text-amber-800'
                          : 'bg-emerald-100 text-emerald-800'
                    }`}
                  >
                    {procent}% ocupat
                  </span>
                </div>

                <div className="mt-3">
                  <div className="flex justify-between text-xs text-slate-600">
                    <span>Ocupare: {a.ocupare} / {a.capacitate} locuri</span>
                    <span>Libere: {a.capacitate - a.ocupare}</span>
                  </div>
                  <div className="mt-1 h-2 overflow-hidden rounded-full bg-slate-100">
                    <div
                      className={`h-full ${
                        procent >= 90 ? 'bg-red-600' : procent >= 70 ? 'bg-amber-500' : 'bg-emerald-500'
                      }`}
                      style={{ width: `${Math.min(100, procent)}%` }}
                    />
                  </div>
                </div>

                <div className="mt-4 flex flex-wrap gap-2">
                  <button
                    type="button"
                    onClick={() => setSelectatId(activ ? null : a.id)}
                    className="rounded-xl bg-slate-900 px-3.5 py-1.5 text-xs font-semibold text-white hover:bg-slate-800"
                  >
                    {activ ? 'Ascunde stocurile' : 'Vezi stocurile'}
                  </button>
                  <button
                    type="button"
                    onClick={() => deschideEditare(a)}
                    className="rounded-xl border border-slate-300 bg-white px-3.5 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50"
                  >
                    Editează
                  </button>
                  <button
                    type="button"
                    onClick={() => void deschideQr(a)}
                    className="rounded-xl border border-indigo-300 bg-indigo-50 px-3.5 py-1.5 text-xs font-semibold text-indigo-900 hover:bg-indigo-100"
                  >
                    Check-in QR
                  </button>
                </div>
              </div>
            );
          })
        )}
      </div>

      <Paginare
        pagina={paginaCurenta}
        totalPagini={totalPagini}
        totalElemente={filtrate.length}
        onSchimba={setPagina}
      />

      {/* Panou Check-in QR la intrarea în adăpost (Etapa 6) */}
      {qrAdapost && (
        <div className="rounded-2xl border border-indigo-200 bg-indigo-50/60 p-5 shadow-sm">
          <div className="flex flex-wrap items-start justify-between gap-4">
            <div className="space-y-1.5">
              <h2 className="text-base font-bold text-slate-900">Check-in QR — {qrAdapost.adapost.nume}</h2>
              <p className="text-xs text-slate-600">
                Cod QR: <span className="font-mono font-bold text-slate-900">{qrAdapost.adapost.codQrCheckin}</span> ·
                Ocupare: <strong>{qrAdapost.adapost.ocupare}</strong> / {qrAdapost.adapost.capacitate}
              </p>
              <div className="flex flex-wrap gap-2 pt-2">
                <button
                  type="button"
                  disabled={qrInCurs}
                  onClick={() => void executaCheckInQr(1)}
                  className="rounded-xl bg-emerald-700 px-3.5 py-1.5 text-xs font-semibold text-white hover:bg-emerald-800 disabled:opacity-50"
                >
                  +1 persoană (intrare)
                </button>
                <button
                  type="button"
                  disabled={qrInCurs}
                  onClick={() => void executaCheckInQr(2)}
                  className="rounded-xl bg-emerald-700 px-3.5 py-1.5 text-xs font-semibold text-white hover:bg-emerald-800 disabled:opacity-50"
                >
                  +2 persoane
                </button>
                <button
                  type="button"
                  disabled={qrInCurs}
                  onClick={() => void executaCheckInQr(-1)}
                  className="rounded-xl border border-slate-300 bg-white px-3.5 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50"
                >
                  -1 (ieșire)
                </button>
                <button
                  type="button"
                  onClick={() => setQrAdapost(null)}
                  className="rounded-xl px-3 py-1.5 text-xs font-medium text-slate-600 underline"
                >
                  Închide
                </button>
              </div>
            </div>
            <img
              src={qrAdapost.dataUrl}
              alt={`Cod QR check-in ${qrAdapost.adapost.nume}`}
              className="h-32 w-32 rounded-xl border border-indigo-200 bg-white p-1.5"
            />
          </div>
        </div>
      )}

      {/* Panou stocuri pentru adăpostul selectat */}
      {adapostSelectat && (
        <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
          <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-100 pb-3">
            <div>
              <h2 className="text-lg font-bold text-slate-900">Stocuri — {adapostSelectat.nume}</h2>
              <p className="text-xs text-slate-500">{adapostSelectat.adresa}</p>
            </div>
          </div>

          {incarcaStocuri ? (
            <div className="mt-3">
              <Grivei
                ipostaza="alearga"
                ton="jucaus"
                compact
                dimensiune="mic"
                mesaj="Se încarcă stocurile și prognoza în zile pentru acest adăpost..."
              />
            </div>
          ) : (
            <div className="mt-3 overflow-x-auto">
              <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
                <thead className="bg-slate-50 text-xs uppercase text-slate-500">
                  <tr>
                    <th className="px-3 py-2.5">Resursă</th>
                    <th className="px-3 py-2.5">Cantitate</th>
                    <th className="px-3 py-2.5">Prag alertă</th>
                    <th className="px-3 py-2.5">Expirare / Loturi FEFO</th>
                    <th className="px-3 py-2.5">Epuizare estimată</th>
                    <th className="px-3 py-2.5">Actualizat</th>
                    {utilizator?.rol === 'COORDONATOR' && <th className="px-3 py-2.5 text-right">Mișcări</th>}
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {stocuri.map((s) => (
                    <tr key={s.id} className={s.subPrag ? 'bg-amber-50/70' : ''}>
                      <td className="px-3 py-2.5">
                        <div className="font-semibold text-slate-900">{s.resursaNume}</div>
                        <div className="text-xs text-slate-500">{s.tipResursa}</div>
                      </td>
                      <td className="px-3 py-2.5 font-bold text-slate-900">
                        {s.cantitate} {s.unitateMasura}
                        {s.subPrag && (
                          <span className="ml-2 rounded-full bg-red-100 px-2 py-0.5 text-[11px] font-semibold text-red-700">
                            Sub prag
                          </span>
                        )}
                      </td>
                      <td className="px-3 py-2.5 text-xs text-slate-600">
                        {s.pragAlerta} {s.unitateMasura}
                      </td>
                      <td className="px-3 py-2.5 text-xs text-slate-600">
                        {!s.perisabila ? (
                          'Neperisabilă'
                        ) : s.loturi && s.loturi.length > 0 ? (
                          <div className="space-y-1">
                            {s.loturi.map((lot) => (
                              <div
                                key={lot.id}
                                className={`flex flex-wrap items-center gap-1.5 rounded-md px-1.5 py-0.5 ${
                                  lot.expiraInCurand
                                    ? 'bg-orange-100 text-orange-900'
                                    : 'bg-slate-100 text-slate-700'
                                }`}
                              >
                                <span className="font-mono text-[11px] font-semibold">{lot.codLot}</span>
                                <span>
                                  {lot.cantitate} {s.unitateMasura}
                                </span>
                                <span className="text-[11px]">· exp. {lot.dataExpirare}</span>
                                {lot.expiraInCurand && (
                                  <span className="rounded bg-red-600 px-1 text-[10px] font-bold text-white">
                                    FEFO urgent
                                  </span>
                                )}
                              </div>
                            ))}
                          </div>
                        ) : (
                          s.dataExpirare ?? '—'
                        )}
                      </td>
                      <td className="px-3 py-2.5 text-xs">
                        <div className="flex flex-col gap-1">
                          {s.oreRamaseEstimat != null && (
                            <span
                              className={`font-semibold ${
                                s.oreRamaseEstimat <= 24 ? 'text-red-700' : 'text-amber-800'
                              }`}
                              title="Estimare deterministă din ritmul recent al ieșirilor (funcționează și fără ML)"
                            >
                              {formateazaOreEpuizare(s.oreRamaseEstimat)} (ritm actual)
                            </span>
                          )}
                          {s.zileRamase !== null ? (
                            <span className="inline-flex flex-wrap items-center gap-1.5">
                              <span className="font-semibold text-purple-800">~{s.zileRamase.toFixed(1)} zile</span>
                              <EtichetaSugestieAi titlu="Prognoză de consum generată de modelul ML; estimare, nu valoare sigură." />
                            </span>
                          ) : s.oreRamaseEstimat == null ? (
                            <span
                              className="text-slate-400"
                              title="Fără prognoză (consum recent zero sau model indisponibil)"
                            >
                              —
                            </span>
                          ) : null}
                        </div>
                      </td>
                      <td className="px-3 py-2.5 text-xs text-slate-500">{formateazaData(s.dataActualizare)}</td>
                      {utilizator?.rol === 'COORDONATOR' && (
                        <td className="px-3 py-2.5 text-right">
                          <Link
                            to={`/stocuri/${s.id}`}
                            className="rounded-lg bg-slate-800 px-3 py-1.5 text-xs font-semibold text-white hover:bg-slate-700"
                          >
                            Gestionează
                          </Link>
                        </td>
                      )}
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
