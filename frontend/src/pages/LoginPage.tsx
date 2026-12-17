import { useState, type FormEvent } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { rutaAcasaPentruRol, useAuth, type StareLocatieLogin } from '../auth/AuthContext';
import { extrageMesajEroare } from '../api/client';
import { Grivei } from '../components/Grivei';

/** Acceptă doar căi interne relative (fără open redirect către alt domeniu). */
function destinatieSigura(from: unknown): string | null {
  if (typeof from !== 'string') return null;
  if (!from.startsWith('/') || from.startsWith('//') || from.startsWith('/\\')) return null;
  if (from === '/login' || from.startsWith('/login?')) return null;
  return from;
}

export function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const stareLocatie = (location.state ?? null) as StareLocatieLogin | null;
  const sesiuneExpirata = stareLocatie?.motiv === 'expirat';

  const [email, setEmail] = useState('');
  const [parola, setParola] = useState('');
  const [incarca, setIncarca] = useState(false);
  const [eroare, setEroare] = useState<string | null>(null);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    if (!email.trim() || !parola) {
      setEroare('Introdu emailul și parola.');
      return;
    }
    setEroare(null);
    setIncarca(true);
    try {
      const sesiune = await login(email.trim(), parola);
      // RutaProtejata redirecționează oricum spre pagina de acasă dacă rolul nu are acces la `from`.
      navigate(destinatieSigura(stareLocatie?.from) ?? rutaAcasaPentruRol(sesiune.rol), { replace: true });
    } catch (err) {
      setEroare(extrageMesajEroare(err, 'Email sau parolă greșite.'));
    } finally {
      setIncarca(false);
    }
  };

  return (
    <div className="mx-auto max-w-md pt-6">
      <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm sm:p-8">
        <h1 className="text-2xl font-bold text-slate-900">Autentificare personal</h1>
        <p className="mt-1 text-sm text-slate-600">
          Acces pentru administratori, coordonatori, voluntari, spitale, parteneri și ingineri structuriști.
        </p>

        <div className="mt-4">
          <Grivei
            ipostaza="atent"
            ton="calm"
            compact
            dimensiune="mic"
            mesaj="Grivei e la post în dispecerat. Cetățenii pot cere ajutor direct din meniu, fără cont."
          />
        </div>

        {sesiuneExpirata && !eroare && (
          <div
            role="status"
            className="mt-4 rounded-xl border border-amber-300 bg-amber-50 px-4 py-3 text-sm text-amber-900"
          >
            Sesiunea a expirat. Autentifică-te din nou. Acțiunile offline nesincronizate au fost păstrate pe acest
            dispozitiv și se trimit după autentificare.
          </div>
        )}

        {eroare && (
          <div role="alert" className="mt-4 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800">
            {eroare}
          </div>
        )}

        <form onSubmit={handleSubmit} className="mt-5 space-y-4">
          <div>
            <label className="block text-sm font-semibold text-slate-700" htmlFor="email">
              Email
            </label>
            <input
              id="email"
              type="email"
              autoComplete="email"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="coordonator@resq.ro"
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-orange-600 focus:outline-none"
            />
          </div>

          <div>
            <label className="block text-sm font-semibold text-slate-700" htmlFor="parola">
              Parolă
            </label>
            <input
              id="parola"
              type="password"
              autoComplete="current-password"
              required
              value={parola}
              onChange={(e) => setParola(e.target.value)}
              className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-orange-600 focus:outline-none"
            />
          </div>

          <button
            type="submit"
            disabled={incarca}
            className="w-full rounded-xl bg-orange-700 py-2.5 text-sm font-semibold text-white hover:bg-orange-800 disabled:opacity-50"
          >
            {incarca ? 'Se autentifică...' : 'Intră în cont'}
          </button>
        </form>
      </div>
    </div>
  );
}
