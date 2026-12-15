import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { creeazaCerere, getCaptcha, getJudete, getResurse } from '../api/endpoints';
import { extrageMesajEroare } from '../api/client';
import { HartaLeaflet } from '../components/HartaLeaflet';
import { Grivei } from '../components/Grivei';
import type {
  CaptchaDto,
  CerereCreataDto,
  JudetDto,
  NivelUrgenta,
  ResursaCerutaRequest,
  ResursaDto,
} from '../types/api';
import { CENTRU_ROMANIA, COORDONATE_JUDETE, ETICHETE_NIVEL, formateazaMinute } from '../utils/format';

const NIVELE: { valoare: NivelUrgenta; descriere: string }[] = [
  { valoare: 'CRITIC', descriere: 'Pericol imediat pentru viață, persoane blocate sau răniți grav' },
  { valoare: 'RIDICAT', descriere: 'Situație gravă, lipsă apă/medicamente sau vulnerabili afectați' },
  { valoare: 'MEDIU', descriere: 'Nevoie urgentă de provizii, adăpost sau sprijin logistic' },
  { valoare: 'SCAZUT', descriere: 'Nevoie necritică (pături, igienă, suport general)' },
];

export function CererePublicaPage() {
  const [pas, setPas] = useState(1);
  const [judete, setJudete] = useState<JudetDto[]>([]);
  const [resurseDisponibile, setResurseDisponibile] = useState<ResursaDto[]>([]);
  const [captcha, setCaptcha] = useState<CaptchaDto | null>(null);

  // Pas 1
  const [judetCod, setJudetCod] = useState('GL');
  const [nivelUrgenta, setNivelUrgenta] = useState<NivelUrgenta>('MEDIU');
  const [descriere, setDescriere] = useState('');

  // Pas 2
  const [adresa, setAdresa] = useState('');
  const [latitudine, setLatitudine] = useState<number>(COORDONATE_JUDETE.GL[0]);
  const [longitudine, setLongitudine] = useState<number>(COORDONATE_JUDETE.GL[1]);
  const [gpsStatus, setGpsStatus] = useState<string | null>(null);

  // Pas 3
  const [nrPersoane, setNrPersoane] = useState(1);
  const [areVulnerabili, setAreVulnerabili] = useState(false);
  const [areRaniti, setAreRaniti] = useState(false);
  const [resurseSelectate, setResurseSelectate] = useState<Record<number, number>>({});

  // Pas 4
  const [captchaRaspuns, setCaptchaRaspuns] = useState('');
  const [website, setWebsite] = useState(''); // câmp capcană (honeypot)

  const [incarca, setIncarca] = useState(true);
  const [trimite, setTrimite] = useState(false);
  const [eroare, setEroare] = useState<string | null>(null);
  const [rezultat, setRezultat] = useState<CerereCreataDto | null>(null);
  const [copiat, setCopiat] = useState<string | null>(null);

  const reincarcaCaptcha = useCallback(async () => {
    try {
      const c = await getCaptcha();
      setCaptcha(c);
      setCaptchaRaspuns('');
    } catch {
      // Dacă serverul e în profilul demo sau temporar indisponibil
    }
  }, []);

  useEffect(() => {
    let activ = true;
    (async () => {
      try {
        const [listaJudete, listaResurse, cap] = await Promise.all([
          getJudete(),
          getResurse(),
          getCaptcha().catch(() => null),
        ]);
        if (!activ) return;
        setJudete(listaJudete);
        setResurseDisponibile(listaResurse);
        setCaptcha(cap);
        if (listaResurse.length > 0) {
          setResurseSelectate({ [listaResurse[0].id]: 2 });
        }
      } catch (err) {
        if (activ) setEroare(extrageMesajEroare(err, 'Nu am putut încărca datele formularului.'));
      } finally {
        if (activ) setIncarca(false);
      }
    })();
    return () => {
      activ = false;
    };
  }, []);

  const schimbaJudet = (cod: string) => {
    setJudetCod(cod);
    const coord = COORDONATE_JUDETE[cod];
    if (coord) {
      setLatitudine(coord[0]);
      setLongitudine(coord[1]);
    }
  };

  const detecteazaGps = () => {
    if (!navigator.geolocation) {
      setGpsStatus('Browserul nu suportă localizarea GPS.');
      return;
    }
    setGpsStatus('Se obține poziția GPS...');
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        setLatitudine(Math.round(pos.coords.latitude * 100000) / 100000);
        setLongitudine(Math.round(pos.coords.longitude * 100000) / 100000);
        setGpsStatus('Coordonatele GPS au fost completate.');
      },
      () => {
        setGpsStatus('Nu am putut accesa GPS-ul. Selectează locația direct pe hartă.');
      },
      { enableHighAccuracy: true, timeout: 8000 },
    );
  };

  const toggleResursa = (resursaId: number) => {
    setResurseSelectate((prev) => {
      const copie = { ...prev };
      if (copie[resursaId]) {
        delete copie[resursaId];
      } else {
        copie[resursaId] = 1;
      }
      return copie;
    });
  };

  const seteazaCantitate = (resursaId: number, valoare: number) => {
    setResurseSelectate((prev) => ({
      ...prev,
      [resursaId]: Math.max(1, Math.min(10000, Number.isNaN(valoare) ? 1 : valoare)),
    }));
  };

  const valideazaPas = (pasCurent: number): string | null => {
    if (pasCurent === 1) {
      if (!judetCod) return 'Selectează județul.';
      if (descriere.trim().length < 10) return 'Descrierea trebuie să aibă cel puțin 10 caractere.';
    }
    if (pasCurent === 2) {
      if (adresa.trim().length < 3) return 'Introdu adresa sau un reper clar.';
      if (latitudine < -90 || latitudine > 90 || longitudine < -180 || longitudine > 180) {
        return 'Coordonatele sunt invalide.';
      }
    }
    if (pasCurent === 3) {
      if (nrPersoane < 1 || nrPersoane > 1000) return 'Numărul de persoane trebuie să fie între 1 și 1000.';
      if (Object.keys(resurseSelectate).length === 0) return 'Selectează cel puțin o resursă necesară.';
    }
    if (pasCurent === 4) {
      if (captcha && captchaRaspuns.trim() === '') return 'Completează răspunsul la întrebarea de verificare.';
    }
    return null;
  };

  const pasUrmator = () => {
    const msg = valideazaPas(pas);
    if (msg) {
      setEroare(msg);
      return;
    }
    setEroare(null);
    setPas((p) => Math.min(4, p + 1));
  };

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    const msg = valideazaPas(4);
    if (msg) {
      setEroare(msg);
      return;
    }
    setEroare(null);
    setTrimite(true);
    try {
      const resurse: ResursaCerutaRequest[] = Object.entries(resurseSelectate).map(([id, cantitate]) => ({
        resursaId: Number(id),
        cantitate,
      }));
      const raspuns = await creeazaCerere({
        descriere: descriere.trim(),
        adresa: adresa.trim(),
        latitudine,
        longitudine,
        nrPersoane,
        areVulnerabili,
        areRaniti,
        nivelUrgenta,
        judetCod,
        resurse,
        captchaId: captcha?.id ?? '',
        captchaRaspuns: captchaRaspuns.trim() === '' ? null : Number(captchaRaspuns),
        website,
      });
      setRezultat(raspuns);
    } catch (err) {
      setEroare(extrageMesajEroare(err));
      await reincarcaCaptcha();
    } finally {
      setTrimite(false);
    }
  };

  const copiaza = async (text: string, eticheta: string) => {
    try {
      await navigator.clipboard.writeText(text);
      setCopiat(eticheta);
      window.setTimeout(() => setCopiat(null), 2000);
    } catch {
      // Clipboard indisponibil
    }
  };

  if (rezultat) {
    return (
      <div className="mx-auto max-w-2xl rounded-2xl border border-emerald-200 bg-white p-6 shadow-sm sm:p-8">
        <div className="inline-flex rounded-full bg-emerald-100 px-3 py-1 text-xs font-bold text-emerald-800">
          Cerere înregistrată cu succes
        </div>
        <h1 className="mt-3 text-2xl font-bold text-slate-900">Păstrează cele două coduri de mai jos</h1>
        <p className="mt-1 text-sm text-slate-600">
          Cererea ta a intrat în coada de prioritate a coordonatorilor din județ.
        </p>

        <div className="mt-6 grid gap-4 sm:grid-cols-2">
          <div className="rounded-xl border border-slate-200 bg-slate-50 p-4">
            <div className="text-xs font-semibold uppercase tracking-wide text-slate-500">Cod de urmărire</div>
            <div className="mt-1 font-mono text-2xl font-extrabold tracking-wider text-slate-900">
              {rezultat.codUrmarire}
            </div>
            <p className="mt-2 text-xs text-slate-600">{rezultat.explicatieUrmarire}</p>
            <button
              type="button"
              onClick={() => void copiaza(rezultat.codUrmarire, 'urmarire')}
              className="mt-3 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-100"
            >
              {copiat === 'urmarire' ? 'Copiat!' : 'Copiază codul'}
            </button>
          </div>

          <div className="rounded-xl border-2 border-orange-400 bg-orange-50 p-4">
            <div className="text-xs font-semibold uppercase tracking-wide text-orange-900">
              Cod de confirmare livrare (unic)
            </div>
            <div className="mt-1 font-mono text-3xl font-extrabold tracking-widest text-slate-900">
              {rezultat.codConfirmare}
            </div>
            <p className="mt-2 text-xs font-medium text-orange-950">{rezultat.explicatieConfirmare}</p>
            <button
              type="button"
              onClick={() => void copiaza(rezultat.codConfirmare, 'confirmare')}
              className="mt-3 rounded-lg bg-orange-700 px-3 py-1.5 text-xs font-semibold text-white hover:bg-orange-800"
            >
              {copiat === 'confirmare' ? 'Copiat!' : 'Copiază codul'}
            </button>
          </div>
        </div>

        <div className="mt-4">
          <Grivei
            ipostaza="calm"
            ton="calm"
            compact
            dimensiune="mic"
            mesaj="Echipa din județ vede deja solicitarea ta. Oferă codul de 6 cifre voluntarului doar în momentul în care primești ajutoarele."
          />
        </div>

        {rezultat.timpEstimatMinute !== null && (
          <div className="mt-4 rounded-xl border border-purple-200 bg-purple-50 px-4 py-3 text-sm text-purple-900">
            Timp estimat de rezolvare (sugestie AI):{' '}
            <strong className="font-bold">{formateazaMinute(rezultat.timpEstimatMinute)}</strong>
          </div>
        )}

        <div className="mt-6 flex flex-wrap gap-3">
          <Link
            to={`/urmarire?cod=${encodeURIComponent(rezultat.codUrmarire)}`}
            className="rounded-xl bg-slate-900 px-4 py-2.5 text-sm font-semibold text-white hover:bg-slate-800"
          >
            Urmărește statusul cererii
          </Link>
          <button
            type="button"
            onClick={() => {
              setRezultat(null);
              setPas(1);
              setDescriere('');
              setAdresa('');
              void reincarcaCaptcha();
            }}
            className="rounded-xl border border-slate-300 bg-white px-4 py-2.5 text-sm font-medium text-slate-700 hover:bg-slate-50"
          >
            Trimite altă cerere
          </button>
        </div>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-3xl">
      {/* Banner 112 vizibil din Pasul 1 — roșul este rezervat strict pericolului imediat / CRITIC */}
      <div
        role="region"
        aria-label="Apel de urgență 112"
        className="mb-5 flex flex-wrap items-center justify-between gap-3 rounded-2xl border-2 border-red-600 bg-red-50 px-4 py-3.5"
      >
        <div className="text-sm text-red-950">
          <strong className="font-bold">Dacă ești în pericol imediat, sună întâi la 112.</strong>{' '}
          <span className="text-red-900">
            ResQ coordonează apă, alimente, adăpost și voluntari în sprijinul autorităților.
          </span>
        </div>
        <a
          href="tel:112"
          className="inline-flex shrink-0 items-center gap-1.5 rounded-xl bg-red-700 px-4 py-2 text-xs font-extrabold uppercase tracking-wide text-white hover:bg-red-800"
        >
          Sună la 112
        </a>
      </div>

      <div className="mb-6">
        <h1 className="text-2xl font-bold text-slate-900">Solicită ajutor de urgență</h1>
        <p className="mt-1 text-sm text-slate-600">
          Nu ai nevoie de cont. Completează pașii de mai jos, iar echipa din județul tău va prelua cererea.
        </p>
      </div>

      {/* Indicator pași */}
      <ol className="mb-6 grid grid-cols-4 gap-2">
        {['1. Problema', '2. Locația', '3. Resurse', '4. Trimitere'].map((eticheta, idx) => {
          const numar = idx + 1;
          const activ = pas === numar;
          const gata = pas > numar;
          return (
            <li
              key={eticheta}
              className={`rounded-xl border px-3 py-2 text-center text-xs font-semibold ${
                activ
                  ? 'border-orange-600 bg-orange-50 text-orange-900'
                  : gata
                    ? 'border-emerald-300 bg-emerald-50 text-emerald-800'
                    : 'border-slate-200 bg-white text-slate-500'
              }`}
            >
              {eticheta}
            </li>
          );
        })}
      </ol>

      {eroare && (
        <div role="alert" className="mb-4">
          <Grivei ipostaza="calm" ton="calm" compact dimensiune="mic" titlu="Verifică datele introduse" mesaj={eroare} />
        </div>
      )}

      {incarca ? (
        <Grivei
          ipostaza="calm"
          ton="calm"
          titlu="Se pregătește formularul de ajutor"
          mesaj="Încărcăm lista județelor și resursele disponibile. Rămâi pe pagină câteva momente."
        />
      ) : (
        <form onSubmit={handleSubmit} className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
          {/* Câmp capcană (honeypot) ascuns pentru utilizatori */}
          <div className="sr-only" aria-hidden="true">
            <label htmlFor="website-field">Website</label>
            <input
              id="website-field"
              type="text"
              tabIndex={-1}
              autoComplete="off"
              value={website}
              onChange={(e) => setWebsite(e.target.value)}
            />
          </div>

          {pas === 1 && (
            <div className="space-y-5">
              <div>
                <label className="block text-sm font-semibold text-slate-700" htmlFor="judet">
                  Județ
                </label>
                <select
                  id="judet"
                  value={judetCod}
                  onChange={(e) => schimbaJudet(e.target.value)}
                  className="mt-1.5 w-full rounded-xl border border-slate-300 bg-white px-3 py-2.5 text-sm focus:border-orange-600 focus:outline-none"
                >
                  {judete.map((j) => (
                    <option key={j.id} value={j.cod}>
                      {j.nume} ({j.cod})
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <span className="block text-sm font-semibold text-slate-700">Nivel de urgență</span>
                <div className="mt-2 grid gap-2 sm:grid-cols-2">
                  {NIVELE.map((n) => (
                    <button
                      key={n.valoare}
                      type="button"
                      onClick={() => setNivelUrgenta(n.valoare)}
                      className={`rounded-xl border p-3 text-left transition ${
                        nivelUrgenta === n.valoare
                          ? n.valoare === 'CRITIC'
                            ? 'border-red-600 bg-red-50 ring-1 ring-red-600'
                            : 'border-orange-600 bg-orange-50 ring-1 ring-orange-600'
                          : 'border-slate-200 hover:bg-slate-50'
                      }`}
                    >
                      <div className="text-sm font-bold text-slate-900">{ETICHETE_NIVEL[n.valoare]}</div>
                      <div className="mt-0.5 text-xs text-slate-600">{n.descriere}</div>
                    </button>
                  ))}
                </div>
              </div>

              <div>
                <label className="block text-sm font-semibold text-slate-700" htmlFor="descriere">
                  Descrie situația (minim 10 caractere)
                </label>
                <textarea
                  id="descriere"
                  rows={4}
                  value={descriere}
                  onChange={(e) => setDescriere(e.target.value)}
                  placeholder="Ex.: Apa a intrat în curte, 3 persoane blocate în casă, avem nevoie de apă potabilă și alimente."
                  className="mt-1.5 w-full rounded-xl border border-slate-300 px-3 py-2.5 text-sm focus:border-orange-600 focus:outline-none"
                />
              </div>
            </div>
          )}

          {pas === 2 && (
            <div className="space-y-4">
              <div>
                <label className="block text-sm font-semibold text-slate-700" htmlFor="adresa">
                  Adresă / reper local
                </label>
                <input
                  id="adresa"
                  type="text"
                  value={adresa}
                  onChange={(e) => setAdresa(e.target.value)}
                  placeholder="Ex.: Str. Principală nr. 45, sat Pechea"
                  className="mt-1.5 w-full rounded-xl border border-slate-300 px-3 py-2.5 text-sm focus:border-orange-600 focus:outline-none"
                />
              </div>

              <div className="flex flex-wrap items-center justify-between gap-2">
                <span className="text-xs text-slate-600">
                  Apasă pe hartă pentru a marca locația exactă sau folosește GPS-ul dispozitivului.
                </span>
                <button
                  type="button"
                  onClick={detecteazaGps}
                  className="rounded-lg border border-slate-300 bg-slate-50 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-100"
                >
                  Folosește GPS-ul meu
                </button>
              </div>
              {gpsStatus && <p className="text-xs font-medium text-slate-600">{gpsStatus}</p>}

              <HartaLeaflet
                centru={[latitudine || CENTRU_ROMANIA[0], longitudine || CENTRU_ROMANIA[1]]}
                zoom={11}
                inaltime="h-72"
                punctSelectat={[latitudine, longitudine]}
                onSelecteazaPunct={(lat, lon) => {
                  setLatitudine(lat);
                  setLongitudine(lon);
                }}
              />

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-medium text-slate-600" htmlFor="lat">
                    Latitudine
                  </label>
                  <input
                    id="lat"
                    type="number"
                    step="0.00001"
                    value={latitudine}
                    onChange={(e) => setLatitudine(Number(e.target.value))}
                    className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-600" htmlFor="lon">
                    Longitudine
                  </label>
                  <input
                    id="lon"
                    type="number"
                    step="0.00001"
                    value={longitudine}
                    onChange={(e) => setLongitudine(Number(e.target.value))}
                    className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                  />
                </div>
              </div>
            </div>
          )}

          {pas === 3 && (
            <div className="space-y-5">
              <div className="grid gap-4 sm:grid-cols-3">
                <div>
                  <label className="block text-sm font-semibold text-slate-700" htmlFor="nrPersoane">
                    Număr persoane
                  </label>
                  <input
                    id="nrPersoane"
                    type="number"
                    min={1}
                    max={1000}
                    value={nrPersoane}
                    onChange={(e) => setNrPersoane(Math.max(1, Number(e.target.value)))}
                    className="mt-1.5 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
                  />
                </div>
                <label className="flex cursor-pointer items-center gap-2.5 rounded-xl border border-slate-200 p-3 text-sm">
                  <input
                    type="checkbox"
                    checked={areVulnerabili}
                    onChange={(e) => setAreVulnerabili(e.target.checked)}
                    className="h-4 w-4 accent-orange-700"
                  />
                  <span>Copii / vârstnici / vulnerabili</span>
                </label>
                <label className="flex cursor-pointer items-center gap-2.5 rounded-xl border border-slate-200 p-3 text-sm">
                  <input
                    type="checkbox"
                    checked={areRaniti}
                    onChange={(e) => setAreRaniti(e.target.checked)}
                    className="h-4 w-4 accent-orange-700"
                  />
                  <span>Există persoane rănite</span>
                </label>
              </div>

              <div>
                <span className="block text-sm font-semibold text-slate-700">Resurse necesare</span>
                <div className="mt-2 divide-y divide-slate-100 rounded-xl border border-slate-200">
                  {resurseDisponibile.map((r) => {
                    const selectata = resurseSelectate[r.id] !== undefined;
                    return (
                      <div key={r.id} className="flex flex-wrap items-center justify-between gap-3 px-4 py-3">
                        <label className="flex cursor-pointer items-center gap-3 text-sm">
                          <input
                            type="checkbox"
                            checked={selectata}
                            onChange={() => toggleResursa(r.id)}
                            className="h-4 w-4 accent-orange-700"
                          />
                          <div>
                            <div className="font-medium text-slate-900">{r.nume}</div>
                            <div className="text-xs text-slate-500">Unitate: {r.unitateMasura}</div>
                          </div>
                        </label>
                        {selectata && (
                          <div className="flex items-center gap-2">
                            <input
                              type="number"
                              min={1}
                              max={10000}
                              value={resurseSelectate[r.id]}
                              onChange={(e) => seteazaCantitate(r.id, Number(e.target.value))}
                              className="w-24 rounded-lg border border-slate-300 px-2.5 py-1.5 text-right text-sm"
                            />
                            <span className="text-xs text-slate-500">{r.unitateMasura}</span>
                          </div>
                        )}
                      </div>
                    );
                  })}
                </div>
              </div>
            </div>
          )}

          {pas === 4 && (
            <div className="space-y-5">
              <div className="rounded-xl border border-slate-200 bg-slate-50 p-4 text-sm">
                <div className="font-bold text-slate-900">Rezumatul cererii</div>
                <dl className="mt-2 grid gap-1.5 text-xs sm:grid-cols-2">
                  <div>
                    <dt className="text-slate-500">Județ / Urgență</dt>
                    <dd className="font-semibold text-slate-900">
                      {judetCod} — {ETICHETE_NIVEL[nivelUrgenta]}
                    </dd>
                  </div>
                  <div>
                    <dt className="text-slate-500">Persoane</dt>
                    <dd className="font-semibold text-slate-900">
                      {nrPersoane}
                      {areVulnerabili ? ' • vulnerabili' : ''}
                      {areRaniti ? ' • răniți' : ''}
                    </dd>
                  </div>
                  <div className="sm:col-span-2">
                    <dt className="text-slate-500">Adresă</dt>
                    <dd className="font-semibold text-slate-900">{adresa}</dd>
                  </div>
                  <div className="sm:col-span-2">
                    <dt className="text-slate-500">Resurse</dt>
                    <dd className="font-semibold text-slate-900">
                      {Object.entries(resurseSelectate)
                        .map(([id, cant]) => {
                          const r = resurseDisponibile.find((x) => x.id === Number(id));
                          return r ? `${r.nume}: ${cant} ${r.unitateMasura}` : '';
                        })
                        .filter(Boolean)
                        .join(', ')}
                    </dd>
                  </div>
                </dl>
              </div>

              {captcha && (
                <div className="rounded-xl border border-slate-200 p-4">
                  <div className="flex items-center justify-between">
                    <label className="text-sm font-semibold text-slate-800" htmlFor="captchaRaspuns">
                      Verificare anti-abuz: <span className="font-mono text-base text-orange-800">{captcha.intrebare}</span>
                    </label>
                    <button
                      type="button"
                      onClick={() => void reincarcaCaptcha()}
                      className="text-xs font-medium text-slate-600 underline hover:text-slate-900"
                    >
                      Altă întrebare
                    </button>
                  </div>
                  <input
                    id="captchaRaspuns"
                    type="number"
                    value={captchaRaspuns}
                    onChange={(e) => setCaptchaRaspuns(e.target.value)}
                    placeholder="Introdu rezultatul"
                    className="mt-2 w-40 rounded-lg border border-slate-300 px-3 py-2 text-sm"
                  />
                </div>
              )}
            </div>
          )}

          <div className="mt-6 flex items-center justify-between border-t border-slate-100 pt-4">
            <button
              type="button"
              disabled={pas === 1}
              onClick={() => {
                setEroare(null);
                setPas((p) => Math.max(1, p - 1));
              }}
              className="rounded-xl border border-slate-300 bg-white px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50 disabled:invisible"
            >
              Înapoi
            </button>

            {pas < 4 ? (
              <button
                type="button"
                onClick={pasUrmator}
                className="rounded-xl bg-slate-900 px-5 py-2.5 text-sm font-semibold text-white hover:bg-slate-800"
              >
                Pasul următor
              </button>
            ) : (
              <button
                type="submit"
                disabled={trimite}
                className="rounded-xl bg-orange-700 px-6 py-2.5 text-sm font-semibold text-white hover:bg-orange-800 disabled:opacity-50"
              >
                {trimite ? 'Se trimite...' : 'Trimite cererea de ajutor'}
              </button>
            )}
          </div>
        </form>
      )}
    </div>
  );
}
