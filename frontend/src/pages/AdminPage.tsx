import { useCallback, useEffect, useState, type FormEvent } from 'react';
import {
  creeazaJudetAdmin,
  creeazaUtilizatorAdmin,
  editeazaJudetAdmin,
  editeazaUtilizatorAdmin,
  getJudeteAdmin,
  getUtilizatoriAdmin,
} from '../api/endpoints';
import { extrageMesajEroare } from '../api/client';
import { Grivei } from '../components/Grivei';
import type { Abilitate, JudetDto, Rol, UtilizatorDto, UtilizatorRequest } from '../types/api';
import { ETICHETE_ABILITATE } from '../utils/format';

const TOATE_ABILITATILE: Abilitate[] = [
  'SOFER',
  'PRIM_AJUTOR',
  'LOGISTICA',
  'MEDIC',
  'BARCA',
  'MASINA_4X4',
  'PSIHOLOG',
  'INGINER_STRUCTURIST',
];
const REGEX_TELEFON_RO = /^(\+40|0)7\d{8}$/;

export function AdminPage() {
  const [tab, setTab] = useState<'utilizatori' | 'judete'>('utilizatori');
  const [utilizatori, setUtilizatori] = useState<UtilizatorDto[]>([]);
  const [judete, setJudete] = useState<JudetDto[]>([]);
  const [incarca, setIncarca] = useState(true);
  const [eroare, setEroare] = useState<string | null>(null);
  const [mesaj, setMesaj] = useState<string | null>(null);

  // Formular utilizator
  const [editUserId, setEditUserId] = useState<number | null>(null);
  const [uNume, setUNume] = useState('');
  const [uEmail, setUEmail] = useState('');
  const [uParola, setUParola] = useState('');
  const [uRol, setURol] = useState<Rol>('COORDONATOR');
  const [uTelefon, setUTelefon] = useState('');
  const [uJudet, setUJudet] = useState('GL');
  const [uAbilitati, setUAbilitati] = useState<Abilitate[]>([]);
  const [uJudeteCoord, setUJudeteCoord] = useState<string[]>(['GL']);
  const [salveazaUser, setSalveazaUser] = useState(false);

  // Formular județ
  const [editJudetId, setEditJudetId] = useState<number | null>(null);
  const [jCod, setJCod] = useState('');
  const [jNume, setJNume] = useState('');
  const [salveazaJudet, setSalveazaJudet] = useState(false);

  const incarcaDate = useCallback(async () => {
    try {
      const [u, j] = await Promise.all([getUtilizatoriAdmin(), getJudeteAdmin()]);
      setUtilizatori(u);
      setJudete(j);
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

  const reseteazaFormUser = () => {
    setEditUserId(null);
    setUNume('');
    setUEmail('');
    setUParola('');
    setURol('COORDONATOR');
    setUTelefon('');
    setUJudet('GL');
    setUAbilitati([]);
    setUJudeteCoord(['GL']);
  };

  const editeazaUser = (u: UtilizatorDto) => {
    setEditUserId(u.id);
    setUNume(u.nume);
    setUEmail(u.email);
    setUParola('');
    setURol(u.rol);
    setUTelefon(u.telefon ?? '');
    setUJudet(u.judetCod ?? 'GL');
    setUAbilitati(u.abilitati ?? []);
    setUJudeteCoord(u.judeteCoduri ?? []);
    setEroare(null);
    setMesaj(null);
  };

  const toggleAbilitate = (ab: Abilitate) => {
    setUAbilitati((prev) => (prev.includes(ab) ? prev.filter((x) => x !== ab) : [...prev, ab]));
  };

  const toggleJudetCoord = (cod: string) => {
    setUJudeteCoord((prev) => (prev.includes(cod) ? prev.filter((x) => x !== cod) : [...prev, cod]));
  };

  const handleSalveazaUser = async (e: FormEvent) => {
    e.preventDefault();
    setEroare(null);
    setMesaj(null);

    if (!editUserId && uParola.length < 8) {
      setEroare('Parola este obligatorie la creare (minim 8 caractere).');
      return;
    }
    if (uParola && uParola.length < 8) {
      setEroare('Parola nouă trebuie să aibă minim 8 caractere.');
      return;
    }
    if (uRol === 'VOLUNTAR' && !REGEX_TELEFON_RO.test(uTelefon.trim())) {
      setEroare('Telefonul voluntarului trebuie să fie un număr românesc valid (ex. 0712345678 sau +40712345678).');
      return;
    }

    const req: UtilizatorRequest = {
      nume: uNume.trim(),
      email: uEmail.trim(),
      parola: uParola ? uParola : null,
      rol: uRol,
      telefon: uRol === 'VOLUNTAR' ? uTelefon.trim() : null,
      judetCod: uRol === 'VOLUNTAR' ? uJudet : null,
      abilitati: uRol === 'VOLUNTAR' ? uAbilitati : null,
      judeteCoduri: uRol === 'COORDONATOR' ? uJudeteCoord : null,
    };

    setSalveazaUser(true);
    try {
      if (editUserId) {
        const salvat = await editeazaUtilizatorAdmin(editUserId, req);
        setMesaj(`Utilizatorul ${salvat.email} a fost actualizat.`);
      } else {
        const salvat = await creeazaUtilizatorAdmin(req);
        setMesaj(`Utilizatorul ${salvat.email} a fost creat.`);
      }
      reseteazaFormUser();
      await incarcaDate();
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    } finally {
      setSalveazaUser(false);
    }
  };

  const handleSalveazaJudet = async (e: FormEvent) => {
    e.preventDefault();
    if (!/^[A-Za-z]{1,2}$/.test(jCod.trim())) {
      setEroare('Codul auto al județului trebuie să aibă 1 sau 2 litere (ex. B, GL).');
      return;
    }
    setSalveazaJudet(true);
    setEroare(null);
    setMesaj(null);
    try {
      if (editJudetId) {
        await editeazaJudetAdmin(editJudetId, jCod.trim().toUpperCase(), jNume.trim());
        setMesaj(`Județul ${jNume.trim()} a fost actualizat.`);
      } else {
        await creeazaJudetAdmin(jCod.trim().toUpperCase(), jNume.trim());
        setMesaj(`Județul ${jNume.trim()} a fost adăugat.`);
      }
      setEditJudetId(null);
      setJCod('');
      setJNume('');
      await incarcaDate();
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    } finally {
      setSalveazaJudet(false);
    }
  };

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Administrare sistem</h1>
          <p className="text-sm text-slate-600">Gestionare conturi, roluri, profiluri de voluntari și județe.</p>
        </div>

        <div className="flex rounded-xl border border-slate-200 bg-white p-1">
          <button
            type="button"
            onClick={() => setTab('utilizatori')}
            className={`rounded-lg px-4 py-1.5 text-sm font-semibold ${
              tab === 'utilizatori' ? 'bg-orange-700 text-white' : 'text-slate-600 hover:text-slate-900'
            }`}
          >
            Utilizatori ({utilizatori.length})
          </button>
          <button
            type="button"
            onClick={() => setTab('judete')}
            className={`rounded-lg px-4 py-1.5 text-sm font-semibold ${
              tab === 'judete' ? 'bg-orange-700 text-white' : 'text-slate-600 hover:text-slate-900'
            }`}
          >
            Județe ({judete.length})
          </button>
        </div>
      </div>

      {mesaj && (
        <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-800">
          {mesaj}
        </div>
      )}
      {eroare && (
        <Grivei ipostaza="calm" ton="calm" compact dimensiune="mic" titlu="Verifică datele administrării" mesaj={eroare} />
      )}

      {tab === 'utilizatori' ? (
        <div className="grid gap-6 lg:grid-cols-3">
          <form
            onSubmit={handleSalveazaUser}
            className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm lg:col-span-1"
          >
            <div className="flex items-center justify-between">
              <h2 className="text-base font-bold text-slate-900">
                {editUserId ? `Editează cont #${editUserId}` : 'Cont nou'}
              </h2>
              {editUserId && (
                <button
                  type="button"
                  onClick={reseteazaFormUser}
                  className="text-xs font-medium text-slate-500 underline"
                >
                  Anulează
                </button>
              )}
            </div>

            <div className="mt-4 space-y-3">
              <div>
                <label className="block text-xs font-semibold text-slate-600" htmlFor="u-nume">
                  Nume complet
                </label>
                <input
                  id="u-nume"
                  required
                  value={uNume}
                  onChange={(e) => setUNume(e.target.value)}
                  className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-600" htmlFor="u-email">
                  Email
                </label>
                <input
                  id="u-email"
                  type="email"
                  required
                  value={uEmail}
                  onChange={(e) => setUEmail(e.target.value)}
                  className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-600" htmlFor="u-parola">
                  Parolă {editUserId ? '(opțională — lasă gol pentru a păstra)' : '(minim 8 caractere)'}
                </label>
                <input
                  id="u-parola"
                  type="password"
                  value={uParola}
                  onChange={(e) => setUParola(e.target.value)}
                  className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-600" htmlFor="u-rol">
                  Rol
                </label>
                <select
                  id="u-rol"
                  value={uRol}
                  onChange={(e) => setURol(e.target.value as Rol)}
                  className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
                >
                  <option value="ADMIN">ADMIN</option>
                  <option value="COORDONATOR">COORDONATOR</option>
                  <option value="VOLUNTAR">VOLUNTAR</option>
                  <option value="SPITAL">SPITAL</option>
                  <option value="PARTENER">PARTENER</option>
                  <option value="INGINER">INGINER</option>
                </select>
              </div>

              {uRol === 'COORDONATOR' && (
                <div>
                  <span className="block text-xs font-semibold text-slate-600">
                    Județe atribuite ({uJudeteCoord.length})
                  </span>
                  <p className="mt-0.5 text-[11px] text-slate-500">
                    Politică implicit închis: fără județe bifate, coordonatorul nu vede nicio cerere.
                  </p>
                  <div className="mt-1.5 grid max-h-40 grid-cols-3 gap-1.5 overflow-y-auto rounded-xl border border-slate-200 p-2">
                    {judete.map((j) => (
                      <label
                        key={j.id}
                        className="flex cursor-pointer items-center gap-1.5 rounded-md px-1.5 py-0.5 text-xs hover:bg-slate-50"
                      >
                        <input
                          type="checkbox"
                          checked={uJudeteCoord.includes(j.cod)}
                          onChange={() => toggleJudetCoord(j.cod)}
                          className="accent-orange-700"
                        />
                        <span className="font-mono font-semibold">{j.cod}</span>
                      </label>
                    ))}
                  </div>
                </div>
              )}

              {uRol === 'VOLUNTAR' && (
                <>
                  <div>
                    <label className="block text-xs font-semibold text-slate-600" htmlFor="u-tel">
                      Telefon (format românesc)
                    </label>
                    <input
                      id="u-tel"
                      required
                      value={uTelefon}
                      onChange={(e) => setUTelefon(e.target.value)}
                      placeholder="0712345678"
                      className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-slate-600" htmlFor="u-judet">
                      Județ
                    </label>
                    <select
                      id="u-judet"
                      value={uJudet}
                      onChange={(e) => setUJudet(e.target.value)}
                      className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
                    >
                      {judete.map((j) => (
                        <option key={j.id} value={j.cod}>
                          {j.nume} ({j.cod})
                        </option>
                      ))}
                    </select>
                  </div>
                  <div>
                    <span className="block text-xs font-semibold text-slate-600">Abilități</span>
                    <div className="mt-1.5 flex flex-wrap gap-2">
                      {TOATE_ABILITATILE.map((ab) => (
                        <label
                          key={ab}
                          className="flex cursor-pointer items-center gap-1.5 rounded-lg border border-slate-200 px-2.5 py-1 text-xs"
                        >
                          <input
                            type="checkbox"
                            checked={uAbilitati.includes(ab)}
                            onChange={() => toggleAbilitate(ab)}
                            className="accent-orange-700"
                          />
                          {ETICHETE_ABILITATE[ab]}
                        </label>
                      ))}
                    </div>
                  </div>
                </>
              )}

              <button
                type="submit"
                disabled={salveazaUser}
                className="w-full rounded-xl bg-orange-700 py-2.5 text-sm font-semibold text-white hover:bg-orange-800 disabled:opacity-50"
              >
                {salveazaUser ? 'Se salvează...' : editUserId ? 'Actualizează contul' : 'Creează cont'}
              </button>
            </div>
          </form>

          <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white shadow-sm lg:col-span-2">
            <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
              <thead className="bg-slate-50 text-xs uppercase text-slate-500">
                <tr>
                  <th className="px-4 py-3">Nume & Email</th>
                  <th className="px-4 py-3">Rol</th>
                  <th className="px-4 py-3">Arie / Detalii</th>
                  <th className="px-4 py-3 text-right">Acțiuni</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {incarca ? (
                  <tr>
                    <td colSpan={4} className="px-4 py-6">
                      <Grivei
                        ipostaza="alearga"
                        ton="calm"
                        compact
                        mesaj="Se încarcă lista conturilor și profilurile de voluntari..."
                      />
                    </td>
                  </tr>
                ) : (
                  utilizatori.map((u) => (
                    <tr key={u.id} className="hover:bg-slate-50">
                      <td className="px-4 py-3">
                        <div className="font-semibold text-slate-900">{u.nume}</div>
                        <div className="text-xs text-slate-500">{u.email}</div>
                      </td>
                      <td className="px-4 py-3">
                        <span className="rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-semibold text-slate-800">
                          {u.rol}
                        </span>
                      </td>
                      <td className="px-4 py-3 text-xs text-slate-600">
                        {u.rol === 'VOLUNTAR' ? (
                          <div>
                            <div>
                              {u.judetCod} • {u.telefon} •{' '}
                              <strong className={u.disponibil ? 'text-emerald-700' : 'text-amber-700'}>
                                {u.disponibil ? 'Disponibil' : 'Ocupat/Indisponibil'}
                              </strong>
                            </div>
                            {u.abilitati && u.abilitati.length > 0 && (
                              <div className="mt-0.5 text-slate-500">
                                {u.abilitati.map((a) => ETICHETE_ABILITATE[a]).join(', ')}
                              </div>
                            )}
                          </div>
                        ) : u.rol === 'COORDONATOR' ? (
                          u.judeteCoduri && u.judeteCoduri.length > 0 ? (
                            <div className="flex flex-wrap gap-1">
                              {u.judeteCoduri.map((cod) => (
                                <span
                                  key={cod}
                                  className="rounded-md bg-orange-50 px-2 py-0.5 font-mono text-[11px] font-bold text-orange-900"
                                >
                                  {cod}
                                </span>
                              ))}
                            </div>
                          ) : (
                            <span className="font-medium text-amber-800">Fără județe (acces blocat)</span>
                          )
                        ) : (
                          'Acces global'
                        )}
                      </td>
                      <td className="px-4 py-3 text-right">
                        <button
                          type="button"
                          onClick={() => editeazaUser(u)}
                          className="rounded-lg border border-slate-300 px-3 py-1 text-xs font-medium text-slate-700 hover:bg-slate-100"
                        >
                          Editează
                        </button>
                      </td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </div>
      ) : (
        <div className="grid gap-6 lg:grid-cols-3">
          <form
            onSubmit={handleSalveazaJudet}
            className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm lg:col-span-1"
          >
            <div className="flex items-center justify-between">
              <h2 className="text-base font-bold text-slate-900">
                {editJudetId ? `Editează județ #${editJudetId}` : 'Județ nou'}
              </h2>
              {editJudetId && (
                <button
                  type="button"
                  onClick={() => {
                    setEditJudetId(null);
                    setJCod('');
                    setJNume('');
                  }}
                  className="text-xs text-slate-500 underline"
                >
                  Anulează
                </button>
              )}
            </div>
            <div className="mt-4 space-y-3">
              <div>
                <label className="block text-xs font-semibold text-slate-600" htmlFor="j-cod">
                  Cod auto (1–2 litere)
                </label>
                <input
                  id="j-cod"
                  required
                  maxLength={2}
                  value={jCod}
                  onChange={(e) => setJCod(e.target.value.toUpperCase())}
                  placeholder="GL"
                  className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 font-mono text-sm uppercase"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-600" htmlFor="j-nume">
                  Nume județ
                </label>
                <input
                  id="j-nume"
                  required
                  value={jNume}
                  onChange={(e) => setJNume(e.target.value)}
                  placeholder="Galați"
                  className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <button
                type="submit"
                disabled={salveazaJudet}
                className="w-full rounded-xl bg-orange-700 py-2.5 text-sm font-semibold text-white hover:bg-orange-800 disabled:opacity-50"
              >
                {salveazaJudet ? 'Se salvează...' : editJudetId ? 'Actualizează' : 'Adaugă județ'}
              </button>
            </div>
          </form>

          <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white shadow-sm lg:col-span-2">
            <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
              <thead className="bg-slate-50 text-xs uppercase text-slate-500">
                <tr>
                  <th className="px-4 py-3">Cod</th>
                  <th className="px-4 py-3">Nume</th>
                  <th className="px-4 py-3 text-right">Acțiuni</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {judete.map((j) => (
                  <tr key={j.id} className="hover:bg-slate-50">
                    <td className="px-4 py-2.5 font-mono font-bold text-slate-900">{j.cod}</td>
                    <td className="px-4 py-2.5 text-slate-800">{j.nume}</td>
                    <td className="px-4 py-2.5 text-right">
                      <button
                        type="button"
                        onClick={() => {
                          setEditJudetId(j.id);
                          setJCod(j.cod);
                          setJNume(j.nume);
                        }}
                        className="rounded-lg border border-slate-300 px-3 py-1 text-xs font-medium text-slate-700 hover:bg-slate-100"
                      >
                        Editează
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}
    </div>
  );
}
