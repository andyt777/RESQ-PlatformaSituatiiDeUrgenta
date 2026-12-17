import { useEffect, useState, type FormEvent } from 'react';
import { getJudete, trimiteInscriereVoluntar } from '../api/endpoints';
import { extrageMesajEroare } from '../api/client';
import { Grivei } from '../components/Grivei';
import type { Abilitate, InscriereVoluntarDto, JudetDto } from '../types/api';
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

/** Formular public de înscriere voluntari (IMPLEMENTARE.md — Etapa 5). */
export function InscriereVoluntarPage() {
  const [judete, setJudete] = useState<JudetDto[]>([]);
  const [nume, setNume] = useState('');
  const [email, setEmail] = useState('');
  const [telefon, setTelefon] = useState('');
  const [judetCod, setJudetCod] = useState('GL');
  const [zona, setZona] = useState('');
  const [disponibilitateText, setDisponibilitateText] = useState('');
  const [motivatie, setMotivatie] = useState('');
  const [abilitati, setAbilitati] = useState<Abilitate[]>(['LOGISTICA']);
  const [gdpr, setGdpr] = useState(false);
  const [website, setWebsite] = useState('');

  const [trimite, setTrimite] = useState(false);
  const [eroare, setEroare] = useState<string | null>(null);
  const [trimisa, setTrimisa] = useState<InscriereVoluntarDto | null>(null);

  useEffect(() => {
    void getJudete().then(setJudete).catch(() => {});
  }, []);

  const toggleAb = (ab: Abilitate) => {
    setAbilitati((prev) => (prev.includes(ab) ? prev.filter((x) => x !== ab) : [...prev, ab]));
  };

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setEroare(null);
    if (!gdpr) {
      setEroare('Este necesar consimțământul GDPR pentru înscrierea ca voluntar.');
      return;
    }
    setTrimite(true);
    try {
      const rez = await trimiteInscriereVoluntar({
        nume: nume.trim(),
        email: email.trim(),
        telefon: telefon.trim(),
        judetCod,
        zona: zona.trim(),
        disponibilitateText: disponibilitateText.trim(),
        motivatie: motivatie.trim() || undefined,
        abilitati: abilitati.length > 0 ? abilitati : ['LOGISTICA'],
        consimtamantGdpr: gdpr,
        website,
      });
      setTrimisa(rez);
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    } finally {
      setTrimite(false);
    }
  };

  if (trimisa) {
    return (
      <div className="mx-auto max-w-2xl">
        <Grivei
          ipostaza="multumit"
          ton="jucaus"
          dimensiune="mare"
          titlu="Mulțumim, cererea ta de voluntariat a fost înregistrată!"
          mesaj={`Înscrierea ta #${trimisa.id} pentru județul ${trimisa.judetNume} (${trimisa.zona}) așteaptă aprobarea coordonatorului. Vei primi datele de acces imediat ce este validată.`}
        />
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-2xl space-y-5">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Devino voluntar ResQ</h1>
        <p className="mt-1 text-sm text-slate-600">
          Completează formularul de mai jos cu abilitățile, zona și disponibilitatea ta. Un coordonator din județul tău
          va verifica și aproba înscrierea.
        </p>
      </div>

      {eroare && (
        <Grivei ipostaza="calm" ton="calm" compact dimensiune="mic" titlu="Verifică formularul" mesaj={eroare} />
      )}

      <form onSubmit={handleSubmit} className="space-y-4 rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
        <div className="sr-only" aria-hidden="true">
          <input tabIndex={-1} autoComplete="off" value={website} onChange={(e) => setWebsite(e.target.value)} />
        </div>

        <div className="grid gap-4 sm:grid-cols-2">
          <div>
            <label htmlFor="vol-nume" className="block text-xs font-semibold text-slate-700">
              Nume complet
            </label>
            <input
              id="vol-nume"
              required
              value={nume}
              onChange={(e) => setNume(e.target.value)}
              className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label htmlFor="vol-email" className="block text-xs font-semibold text-slate-700">
              Email
            </label>
            <input
              id="vol-email"
              type="email"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label htmlFor="vol-tel" className="block text-xs font-semibold text-slate-700">
              Telefon (RO: 07... sau +407...)
            </label>
            <input
              id="vol-tel"
              required
              value={telefon}
              onChange={(e) => setTelefon(e.target.value)}
              placeholder="07xxxxxxxx"
              className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label htmlFor="vol-judet" className="block text-xs font-semibold text-slate-700">
              Județ
            </label>
            <select
              id="vol-judet"
              value={judetCod}
              onChange={(e) => setJudetCod(e.target.value)}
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
            <label htmlFor="vol-zona" className="block text-xs font-semibold text-slate-700">
              Localitate / zonă de acoperire
            </label>
            <input
              id="vol-zona"
              required
              value={zona}
              onChange={(e) => setZona(e.target.value)}
              placeholder="Ex. Galați Centru, Tecuci, Pechea"
              className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label htmlFor="vol-disp" className="block text-xs font-semibold text-slate-700">
              Disponibilitate
            </label>
            <input
              id="vol-disp"
              required
              value={disponibilitateText}
              onChange={(e) => setDisponibilitateText(e.target.value)}
              placeholder="Ex. Luni–Vineri după 17:00, weekend integral"
              className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
        </div>

        <div>
          <span className="block text-xs font-semibold text-slate-700">Abilități și echipamente</span>
          <div className="mt-2 flex flex-wrap gap-2">
            {TOATE_ABILITATILE.map((ab) => {
              const selectat = abilitati.includes(ab);
              return (
                <button
                  key={ab}
                  type="button"
                  onClick={() => toggleAb(ab)}
                  aria-pressed={selectat}
                  className={`rounded-full border px-3 py-1 text-xs font-semibold transition ${
                    selectat
                      ? 'border-orange-600 bg-orange-50 text-orange-900'
                      : 'border-slate-300 bg-white text-slate-700 hover:bg-slate-50'
                  }`}
                >
                  {ETICHETE_ABILITATE[ab]}
                </button>
              );
            })}
          </div>
        </div>

        <div>
          <label htmlFor="vol-mot" className="block text-xs font-semibold text-slate-700">
            Experiență / observații (opțional)
          </label>
          <textarea
            id="vol-mot"
            rows={2}
            value={motivatie}
            onChange={(e) => setMotivatie(e.target.value)}
            className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
          />
        </div>

        <label className="flex items-start gap-2 text-xs text-slate-700">
          <input
            type="checkbox"
            checked={gdpr}
            onChange={(e) => setGdpr(e.target.checked)}
            className="mt-0.5 h-4 w-4 accent-orange-700"
          />
          <span>
            Sunt de acord cu prelucrarea datelor de contact pentru coordonarea intervențiilor de voluntariat în ResQ.
          </span>
        </label>

        <button
          type="submit"
          disabled={trimite}
          className="rounded-xl bg-orange-700 px-5 py-2.5 text-sm font-semibold text-white hover:bg-orange-800 disabled:opacity-50"
        >
          {trimite ? 'Se trimite...' : 'Trimite cererea de înscriere'}
        </button>
      </form>
    </div>
  );
}
