import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import {
  creeazaCerere,
  extrageCerereDinText,
  getCaptcha,
  getJudete,
  getResurse,
  getSfaturiContextGrivei,
} from '../api/endpoints';
import { esteEroareDeRetea, extrageMesajEroare } from '../api/client';
import { BiletCerere } from '../components/BiletCerere';
import { Grivei } from '../components/Grivei';
import { GriveiSfaturiPanel } from '../components/GriveiSfaturiPanel';
import { HartaLeaflet } from '../components/HartaLeaflet';
import { EVENIMENT_CERERE_ACTIVA } from '../components/Layout';
import { ProgresGrivei } from '../components/ProgresGrivei';
import { evalueazaContextOffline } from '../data/instructiuniOficialeOffline';
import {
  citesteCereriOffline,
  salveazaCerereActiva,
  salveazaCerereOffline,
  stergeCerereOffline,
  type CerereOfflineInCoada,
} from '../offline/cereriOffline';
import { genereazaIdActiune } from '../offline/db';
import type {
  CaptchaDto,
  CartonasSfatDto,
  CerereCreataDto,
  CerereRequest,
  JudetDto,
  NivelUrgenta,
  ResursaCerutaRequest,
  ResursaDto,
  TipCerere,
} from '../types/api';
import { CENTRU_ROMANIA, COORDONATE_JUDETE, ETICHETE_TIP_CERERE, formateazaMinute } from '../utils/format';

const NIVELE_ORDINE: NivelUrgenta[] = ['CRITIC', 'RIDICAT', 'MEDIU', 'SCAZUT'];
const CHEIE_CACHE_NOMENCLATOR = 'resq_cache_nomenclator_v1';

const JUDETE_IMPLICITE: JudetDto[] = [
  { id: 1, cod: 'GL', nume: 'Galați' },
  { id: 2, cod: 'B', nume: 'București' },
  { id: 3, cod: 'CJ', nume: 'Cluj' },
  { id: 4, cod: 'TM', nume: 'Timiș' },
  { id: 5, cod: 'IS', nume: 'Iași' },
];

const RESURSE_IMPLICITE: ResursaDto[] = [
  { id: 1, nume: 'Apă potabilă', tip: 'APA', unitateMasura: 'litri', perisabila: false },
  { id: 2, nume: 'Conserve', tip: 'ALIMENT', unitateMasura: 'buc', perisabila: true },
  { id: 3, nume: 'Trusă prim ajutor', tip: 'MEDICAMENT', unitateMasura: 'buc', perisabila: true },
];

function citesteCacheNomenclator(): { judete: JudetDto[]; resurse: ResursaDto[] } | null {
  try {
    const brut = localStorage.getItem(CHEIE_CACHE_NOMENCLATOR);
    if (!brut) return null;
    const parsed = JSON.parse(brut) as { judete?: JudetDto[]; resurse?: ResursaDto[] };
    if (Array.isArray(parsed.judete) && Array.isArray(parsed.resurse) && parsed.resurse.length > 0) {
      return { judete: parsed.judete, resurse: parsed.resurse };
    }
  } catch {
    // ignoră
  }
  return null;
}

export function CererePublicaPage() {
  const { t, i18n } = useTranslation();

  const [modUnDeget, setModUnDeget] = useState(false);
  const [pas, setPas] = useState(1);
  const totalPasi = modUnDeget ? 6 : 4;

  const [judete, setJudete] = useState<JudetDto[]>([]);
  const [resurseDisponibile, setResurseDisponibile] = useState<ResursaDto[]>([]);
  const [captcha, setCaptcha] = useState<CaptchaDto | null>(null);
  const [online, setOnline] = useState<boolean>(() => (typeof navigator !== 'undefined' ? navigator.onLine : true));

  // Pas 1 — Problema
  const [judetCod, setJudetCod] = useState('GL');
  const [tipCerere, setTipCerere] = useState<TipCerere>('PROVIZII');
  const [nivelUrgenta, setNivelUrgenta] = useState<NivelUrgenta>('MEDIU');
  const [descriere, setDescriere] = useState('');
  const [extragereAiFolosita, setExtragereAiFolosita] = useState(false);
  const [extragereInCurs, setExtragereInCurs] = useState(false);
  const [notaExtragereAi, setNotaExtragereAi] = useState<string | null>(null);
  const [dictareActiva, setDictareActiva] = useState(false);
  const [sfaturiContext, setSfaturiContext] = useState<CartonasSfatDto[]>([]);

  // Pas 2 — Locația
  const [adresa, setAdresa] = useState('');
  const [latitudine, setLatitudine] = useState<number>(COORDONATE_JUDETE.GL[0]);
  const [longitudine, setLongitudine] = useState<number>(COORDONATE_JUDETE.GL[1]);
  const [gpsStatus, setGpsStatus] = useState<string | null>(null);

  // Pas 3 — Persoane, raportare pentru altcineva & resurse
  const [nrPersoane, setNrPersoane] = useState(1);
  const [areVulnerabili, setAreVulnerabili] = useState(false);
  const [areRaniti, setAreRaniti] = useState(false);
  const [raportatPentruAltcineva, setRaportatPentruAltcineva] = useState(false);
  const [raportorNume, setRaportorNume] = useState('');
  const [raportorContact, setRaportorContact] = useState('');
  const [beneficiarNume, setBeneficiarNume] = useState('');
  const [resurseSelectate, setResurseSelectate] = useState<Record<number, number>>({});

  // Pas 4 — GDPR, Captcha & Trimitere
  const [consimtamantGdpr, setConsimtamantGdpr] = useState(false);
  const [captchaRaspuns, setCaptchaRaspuns] = useState('');
  const [website, setWebsite] = useState(''); // câmp capcană (honeypot)

  // Cheie de idempotență stabilă pe sesiunea de trimitere (evită dublarea la retrimitere)
  const idempotencyKeyRef = useRef<string>(genereazaIdActiune());

  // Coadă offline cetățean
  const [cerereOfflineSalvata, setCerereOfflineSalvata] = useState<CerereOfflineInCoada | null>(null);
  const [captchaOfflineRaspuns, setCaptchaOfflineRaspuns] = useState('');
  const [trimiteOffline, setTrimiteOffline] = useState(false);

  const [incarca, setIncarca] = useState(true);
  const [trimite, setTrimite] = useState(false);
  const [eroare, setEroare] = useState<string | null>(null);
  const [rezultat, setRezultat] = useState<CerereCreataDto | null>(null);
  const [rezultatJudet, setRezultatJudet] = useState('GL');
  const [rezultatPentruAltcineva, setRezultatPentruAltcineva] = useState(false);
  const [copiat, setCopiat] = useState<string | null>(null);

  const reincarcaCaptcha = useCallback(async (): Promise<CaptchaDto | null> => {
    try {
      const c = await getCaptcha();
      setCaptcha(c);
      setCaptchaRaspuns('');
      setCaptchaOfflineRaspuns('');
      return c;
    } catch {
      setCaptcha(null);
      return null;
    }
  }, []);

  const finalizeazaSucces = useCallback(
    (raspuns: CerereCreataDto, judet: string, pentruAltcineva: boolean) => {
      salveazaCerereActiva(raspuns.codUrmarire, judet);
      window.dispatchEvent(new Event(EVENIMENT_CERERE_ACTIVA));
      setRezultatJudet(judet);
      setRezultatPentruAltcineva(pentruAltcineva);
      setRezultat(raspuns);
      idempotencyKeyRef.current = genereazaIdActiune();
    },
    [],
  );

  // Verifică la încărcare dacă există cereri salvate offline + încarcă nomenclatorul (cu rezervă din cache offline)
  useEffect(() => {
    let activ = true;
    (async () => {
      try {
        const offline = await citesteCereriOffline().catch(() => []);
        if (activ && offline.length > 0) {
          setCerereOfflineSalvata(offline[0]);
        }

        const [listaJudete, listaResurse, cap] = await Promise.all([
          getJudete(),
          getResurse(),
          getCaptcha().catch(() => null),
        ]);
        if (!activ) return;
        setJudete(listaJudete);
        setResurseDisponibile(listaResurse);
        setCaptcha(cap);
        try {
          localStorage.setItem(CHEIE_CACHE_NOMENCLATOR, JSON.stringify({ judete: listaJudete, resurse: listaResurse }));
        } catch {
          // ignoră
        }
        if (listaResurse.length > 0) {
          setResurseSelectate({ [listaResurse[0].id]: 2 });
        }
      } catch (err) {
        if (!activ) return;
        const dinCache = citesteCacheNomenclator();
        const j = dinCache?.judete ?? JUDETE_IMPLICITE;
        const r = dinCache?.resurse ?? RESURSE_IMPLICITE;
        setJudete(j);
        setResurseDisponibile(r);
        if (r.length > 0) setResurseSelectate({ [r[0].id]: 2 });
        if (!esteEroareDeRetea(err)) {
          setEroare(extrageMesajEroare(err));
        }
      } finally {
        if (activ) setIncarca(false);
      }
    })();
    return () => {
      activ = false;
    };
  }, []);

  // Reacție automată la revenirea semnalului (online/offline)
  const trimiteCerereaOffline = useCallback(
    async (salvata: CerereOfflineInCoada, raspunsCaptchaManual?: string) => {
      setTrimiteOffline(true);
      setEroare(null);
      try {
        const cap = captcha ?? (await reincarcaCaptcha());
        if (cap && (!raspunsCaptchaManual || raspunsCaptchaManual.trim() === '')) {
          // Captcha activ -> așteptăm completarea lui de către utilizator
          setTrimiteOffline(false);
          return;
        }
        const payloadComplet: CerereRequest = {
          ...salvata.payload,
          captchaId: cap?.id ?? '',
          captchaRaspuns:
            !raspunsCaptchaManual || raspunsCaptchaManual.trim() === '' ? null : Number(raspunsCaptchaManual),
        };
        const raspuns = await creeazaCerere(payloadComplet, salvata.idempotencyKey);
        await stergeCerereOffline(salvata.idempotencyKey);
        setCerereOfflineSalvata(null);
        finalizeazaSucces(raspuns, salvata.payload.judetCod, Boolean(salvata.payload.raportatPentruAltcineva));
      } catch (err) {
        if (!esteEroareDeRetea(err)) {
          setEroare(extrageMesajEroare(err));
          await reincarcaCaptcha();
        }
      } finally {
        setTrimiteOffline(false);
      }
    },
    [captcha, reincarcaCaptcha, finalizeazaSucces],
  );

  useEffect(() => {
    const laOnline = () => {
      setOnline(true);
      void (async () => {
        const cap = await reincarcaCaptcha();
        const lista = await citesteCereriOffline().catch(() => []);
        if (lista.length > 0) {
          setCerereOfflineSalvata(lista[0]);
          // Dacă backend-ul nu cere captcha (profil demo), pleacă complet automat
          if (!cap) {
            await trimiteCerereaOffline(lista[0]);
          }
        }
      })();
    };
    const laOffline = () => setOnline(false);
    window.addEventListener('online', laOnline);
    window.addEventListener('offline', laOffline);
    return () => {
      window.removeEventListener('online', laOnline);
      window.removeEventListener('offline', laOffline);
    };
  }, [reincarcaCaptcha, trimiteCerereaOffline]);

  // Sfaturi declanșate de context fără AI (local imediat + verificare zone hartă pe server dacă suntem online)
  useEffect(() => {
    const limba = (i18n.language || 'ro').toUpperCase();
    const locale = evalueazaContextOffline(descriere, limba);
    setSfaturiContext(locale);
    if (!online || descriere.trim().length < 4) return;
    const timer = window.setTimeout(() => {
      void getSfaturiContextGrivei({ descriere, latitudine, longitudine, limba })
        .then((dinServer) => {
          if (dinServer.length > 0) setSfaturiContext(dinServer);
        })
        .catch(() => {});
    }, 450);
    return () => window.clearTimeout(timer);
  }, [descriere, latitudine, longitudine, online, i18n.language]);

  const handleCompleteazaCuGrivei = async () => {
    if (descriere.trim().length < 5) {
      setEroare('Scrie sau dictează câteva cuvinte (ex. „suntem 4, bunicul e rănit, nu mai avem apă”).');
      return;
    }
    setExtragereInCurs(true);
    setEroare(null);
    setNotaExtragereAi(null);
    try {
      const rez = await extrageCerereDinText(descriere.trim());
      if (rez.nrPersoane && rez.nrPersoane >= 1) setNrPersoane(rez.nrPersoane);
      setAreRaniti(rez.areRaniti);
      setAreVulnerabili(rez.areVulnerabili);
      if (rez.nivelSugerat) setNivelUrgenta(rez.nivelSugerat);
      if (rez.resurse && rez.resurse.length > 0) {
        const noi: Record<number, number> = {};
        for (const r of rez.resurse) {
          const potrivita = resurseDisponibile.find(
            (d) => d.nume.toLowerCase() === r.numeResursa.toLowerCase(),
          );
          if (potrivita) noi[potrivita.id] = r.cantitate;
        }
        if (Object.keys(noi).length > 0) {
          setResurseSelectate(noi);
        }
      }
      setExtragereAiFolosita(true);
      setNotaExtragereAi(rez.notaGrivei);
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    } finally {
      setExtragereInCurs(false);
    }
  };

  const pornesteDictareVoce = () => {
    const win = window as unknown as {
      SpeechRecognition?: new () => {
        lang: string;
        interimResults: boolean;
        onresult: ((ev: { results: ArrayLike<ArrayLike<{ transcript: string }>> }) => void) | null;
        onerror: (() => void) | null;
        onend: (() => void) | null;
        start: () => void;
      };
      webkitSpeechRecognition?: new () => {
        lang: string;
        interimResults: boolean;
        onresult: ((ev: { results: ArrayLike<ArrayLike<{ transcript: string }>> }) => void) | null;
        onerror: (() => void) | null;
        onend: (() => void) | null;
        start: () => void;
      };
    };
    const SpeechRec = win.SpeechRecognition || win.webkitSpeechRecognition;
    if (!SpeechRec) {
      setEroare('Dictarea vocală (Web Speech API) nu este disponibilă în acest browser.');
      return;
    }
    const rec = new SpeechRec();
    rec.lang = i18n.language === 'en' ? 'en-US' : i18n.language === 'ua' ? 'uk-UA' : i18n.language === 'hu' ? 'hu-HU' : 'ro-RO';
    rec.interimResults = false;
    setDictareActiva(true);
    rec.onresult = (ev) => {
      const text = ev.results?.[0]?.[0]?.transcript ?? '';
      if (text) setDescriere((prev) => (prev ? `${prev} ${text}` : text));
    };
    rec.onerror = () => setDictareActiva(false);
    rec.onend = () => setDictareActiva(false);
    rec.start();
  };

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
      setGpsStatus(t('cerere.campuri.gpsNesuportat'));
      return;
    }
    setGpsStatus(t('cerere.campuri.gpsSeObtine'));
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        setLatitudine(Math.round(pos.coords.latitude * 100000) / 100000);
        setLongitudine(Math.round(pos.coords.longitude * 100000) / 100000);
        setGpsStatus(t('cerere.campuri.gpsCompletat'));
      },
      () => {
        setGpsStatus(t('cerere.campuri.gpsEroare'));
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
    const verificaProblema = () => {
      if (!judetCod) return t('cerere.validare.judet');
      if (descriere.trim().length < 10) return t('cerere.validare.descriere');
      return null;
    };
    const verificaLocatia = () => {
      if (adresa.trim().length < 3) return t('cerere.validare.adresa');
      if (latitudine < -90 || latitudine > 90 || longitudine < -180 || longitudine > 180) {
        return t('cerere.validare.coordonate');
      }
      return null;
    };
    const verificaPersoaneSiRaportor = () => {
      if (nrPersoane < 1 || nrPersoane > 1000) return t('cerere.validare.persoane');
      if (raportatPentruAltcineva) {
        if (!raportorNume.trim()) return t('cerere.validare.raportorNume');
        if (!raportorContact.trim()) return t('cerere.validare.raportorContact');
      }
      return null;
    };
    const verificaResurse = () => {
      if (Object.keys(resurseSelectate).length === 0) return t('cerere.validare.resurse');
      return null;
    };
    const verificaFinal = () => {
      if (!consimtamantGdpr) return t('cerere.validare.gdpr');
      if (online && captcha && captchaRaspuns.trim() === '') return t('cerere.validare.captcha');
      return null;
    };

    if (!modUnDeget) {
      if (pasCurent === 1) return verificaProblema();
      if (pasCurent === 2) return verificaLocatia();
      if (pasCurent === 3) return verificaPersoaneSiRaportor() ?? verificaResurse();
      if (pasCurent === 4) return verificaFinal();
      return null;
    }

    // Mod „un deget” (6 ecrane scurte, o întrebare pe ecran)
    if (pasCurent === 1) return !judetCod ? t('cerere.validare.judet') : null;
    if (pasCurent === 2) return descriere.trim().length < 10 ? t('cerere.validare.descriere') : null;
    if (pasCurent === 3) return verificaLocatia();
    if (pasCurent === 4) return verificaPersoaneSiRaportor();
    if (pasCurent === 5) return verificaResurse();
    if (pasCurent === 6) return verificaFinal();
    return null;
  };

  const pasUrmator = () => {
    const msg = valideazaPas(pas);
    if (msg) {
      setEroare(msg);
      return;
    }
    setEroare(null);
    setPas((p) => Math.min(totalPasi, p + 1));
  };

  const construiestePayloadFaraCaptcha = (): Omit<CerereRequest, 'captchaId' | 'captchaRaspuns'> => {
    const resurse: ResursaCerutaRequest[] = Object.entries(resurseSelectate).map(([id, cantitate]) => ({
      resursaId: Number(id),
      cantitate,
    }));
    return {
      descriere: descriere.trim(),
      adresa: adresa.trim(),
      latitudine,
      longitudine,
      nrPersoane,
      areVulnerabili,
      areRaniti,
      nivelUrgenta,
      tipCerere,
      judetCod,
      resurse,
      website,
      consimtamantGdpr,
      raportatPentruAltcineva,
      ...(raportatPentruAltcineva
        ? {
            raportorNume: raportorNume.trim(),
            raportorContact: raportorContact.trim(),
            beneficiarNume: beneficiarNume.trim() || undefined,
          }
        : {}),
      extragereAiFolosita,
    };
  };

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    const msg = valideazaPas(totalPasi);
    if (msg) {
      setEroare(msg);
      return;
    }
    setEroare(null);
    const payloadBaza = construiestePayloadFaraCaptcha();
    const cheieIdempotenta = idempotencyKeyRef.current;

    if (!navigator.onLine) {
      const salvata = await salveazaCerereOffline(payloadBaza, cheieIdempotenta);
      setCerereOfflineSalvata(salvata);
      idempotencyKeyRef.current = genereazaIdActiune();
      return;
    }

    setTrimite(true);
    try {
      const raspuns = await creeazaCerere(
        {
          ...payloadBaza,
          captchaId: captcha?.id ?? '',
          captchaRaspuns: captchaRaspuns.trim() === '' ? null : Number(captchaRaspuns),
        },
        cheieIdempotenta,
      );
      // Codurile apar IMEDIAT fără nicio întârziere artificială!
      finalizeazaSucces(raspuns, judetCod, raportatPentruAltcineva);
    } catch (err) {
      if (esteEroareDeRetea(err)) {
        const salvata = await salveazaCerereOffline(payloadBaza, cheieIdempotenta);
        setCerereOfflineSalvata(salvata);
        setOnline(false);
        idempotencyKeyRef.current = genereazaIdActiune();
      } else {
        setEroare(extrageMesajEroare(err));
        await reincarcaCaptcha();
      }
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

  const etichetePasi = modUnDeget
    ? ['1', '2', '3', '4', '5', '6']
    : [
        t('cerere.pasi.problema'),
        t('cerere.pasi.locatia'),
        t('cerere.pasi.resurse'),
        t('cerere.pasi.trimitere'),
      ];

  // =========================================================================
  // Ecranul de confirmare — codurile apar IMEDIAT + bilet PNG salvabil cu QR
  // =========================================================================
  if (rezultat) {
    return (
      <div className="mx-auto max-w-2xl rounded-2xl border border-emerald-200 bg-white p-6 shadow-sm sm:p-8">
        <div className="inline-flex rounded-full bg-emerald-100 px-3 py-1 text-xs font-bold text-emerald-800">
          {t('cerere.confirmare.badge')}
        </div>
        <h1 className="mt-3 text-2xl font-bold text-slate-900">{t('cerere.confirmare.titlu')}</h1>
        <p className="mt-1 text-sm text-slate-600">{t('cerere.confirmare.subtitlu')}</p>

        {/* Codurile apar imediat, fără nicio blocare sau animație de așteptare */}
        <div className="mt-6 grid gap-4 sm:grid-cols-2">
          <div className="rounded-xl border border-slate-200 bg-slate-50 p-4">
            <div className="text-xs font-semibold uppercase tracking-wide text-slate-500">
              {t('cerere.confirmare.codUrmarire')}
            </div>
            <div className="mt-1 font-mono text-2xl font-extrabold tracking-wider text-slate-900">
              {rezultat.codUrmarire}
            </div>
            <p className="mt-2 text-xs text-slate-600">{rezultat.explicatieUrmarire}</p>
            <button
              type="button"
              onClick={() => void copiaza(rezultat.codUrmarire, 'urmarire')}
              className="mt-3 rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-100"
            >
              {copiat === 'urmarire' ? t('cerere.butoane.copiat') : t('cerere.butoane.copiaza')}
            </button>
          </div>

          <div className="rounded-xl border-2 border-orange-500 bg-orange-50 p-4">
            <div className="text-xs font-semibold uppercase tracking-wide text-orange-900">
              {t('cerere.confirmare.codConfirmare')}
            </div>
            <div className="mt-1 font-mono text-3xl font-extrabold tracking-widest text-slate-900">
              {rezultat.codConfirmare}
            </div>
            <p className="mt-2 text-xs font-semibold text-orange-950">{t('cerere.confirmare.avertismentSecret')}</p>
            {rezultatPentruAltcineva && (
              <p className="mt-1.5 rounded-lg bg-white/80 px-2.5 py-1.5 text-xs font-semibold text-slate-800">
                {t('cerere.confirmare.avertismentRaportor')}
              </p>
            )}
            <button
              type="button"
              onClick={() => void copiaza(rezultat.codConfirmare, 'confirmare')}
              className="mt-3 rounded-lg bg-orange-700 px-3 py-2 text-xs font-semibold text-white hover:bg-orange-800"
            >
              {copiat === 'confirmare' ? t('cerere.butoane.copiat') : t('cerere.butoane.copiaza')}
            </button>
          </div>
        </div>

        {/* Bilet PNG salvabil cu QR spre „Pe urme” — FĂRĂ codul secret de confirmare */}
        <BiletCerere
          codUrmarire={rezultat.codUrmarire}
          judetCod={rezultatJudet}
          timpEstimatText={
            rezultat.timpEstimatMinute !== null
              ? `${t('cerere.confirmare.timpEstimat')} ${formateazaMinute(rezultat.timpEstimatMinute)}`
              : null
          }
        />

        {rezultat.timpEstimatMinute !== null && (
          <div className="mt-4 rounded-xl border border-purple-200 bg-purple-50 px-4 py-3 text-sm text-purple-900">
            {t('cerere.confirmare.timpEstimat')}{' '}
            <strong className="font-bold">{formateazaMinute(rezultat.timpEstimatMinute)}</strong>
          </div>
        )}

        <div className="mt-6 flex flex-wrap gap-3">
          <Link
            to={`/urmarire?cod=${encodeURIComponent(rezultat.codUrmarire)}`}
            className="rounded-xl bg-slate-900 px-5 py-3 text-sm font-semibold text-white hover:bg-slate-800"
          >
            {t('cerere.butoane.urmaresteStatus')}
          </Link>
          <button
            type="button"
            onClick={() => {
              setRezultat(null);
              setPas(1);
              setDescriere('');
              setAdresa('');
              setConsimtamantGdpr(false);
              setRaportatPentruAltcineva(false);
              setRaportorNume('');
              setRaportorContact('');
              setBeneficiarNume('');
              void reincarcaCaptcha();
            }}
            className="rounded-xl border border-slate-300 bg-white px-5 py-3 text-sm font-medium text-slate-700 hover:bg-slate-50"
          >
            {t('cerere.butoane.trimiteAlta')}
          </button>
        </div>

        <div className="mt-6">
          <GriveiSfaturiPanel
            tipIncident="CUTREMUR"
            titlu="Cât aștepți ajutorul: sfaturi scurte de la Grivei"
          />
        </div>
      </div>
    );
  }

  // Ce secțiuni se afișează la pasul curent (4 pași clasici vs. 6 ecrane „un deget”)
  const arataJudetSiNivel = !modUnDeget ? pas === 1 : pas === 1;
  const arataDescriere = !modUnDeget ? pas === 1 : pas === 2;
  const arataLocatie = !modUnDeget ? pas === 2 : pas === 3;
  const arataPersoaneSiRaportor = !modUnDeget ? pas === 3 : pas === 4;
  const arataResurse = !modUnDeget ? pas === 3 : pas === 5;
  const arataRezumatSiFinal = !modUnDeget ? pas === 4 : pas === 6;

  return (
    <div className="mx-auto max-w-3xl">
      {/* Banner 112 vizibil din Pasul 1 + acces rapid spre ecranul „Ești pe munte / nu știi unde ești?” */}
      <div
        role="region"
        aria-label="112"
        className="mb-5 flex flex-col gap-3 rounded-2xl border-2 border-red-600 bg-red-50 px-4 py-3.5 sm:flex-row sm:items-center sm:justify-between"
      >
        <div className="text-sm text-red-950">
          <strong className="font-bold">{t('banner112.titlu')}</strong>{' '}
          <span className="text-red-900">{t('banner112.descriere')}</span>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <a
            href="tel:112"
            className="inline-flex min-h-10 shrink-0 items-center justify-center rounded-xl bg-red-700 px-4 py-2 text-xs font-extrabold uppercase tracking-wide text-white hover:bg-red-800"
          >
            {t('banner112.buton112')}
          </a>
          <Link
            to="/urgenta-munte"
            className="inline-flex min-h-10 shrink-0 items-center justify-center rounded-xl border border-red-300 bg-white px-3 py-2 text-xs font-semibold text-red-900 hover:bg-red-100"
          >
            {t('banner112.butonMunte')}
          </Link>
        </div>
      </div>

      {/* Banner offline sau cerere salvată offline gata de trimitere */}
      {!online && (
        <div role="status" className="mb-4">
          <Grivei
            ipostaza="calm"
            ton="calm"
            compact
            dimensiune="mic"
            titlu={t('cerere.offline.bannerFaraSemnal')}
            mesaj={t('cerere.offline.salvataMesaj')}
          />
        </div>
      )}

      {cerereOfflineSalvata && (
        <div
          role="status"
          aria-live="polite"
          className="mb-5 rounded-2xl border-2 border-orange-400 bg-orange-50 p-4 sm:p-5"
        >
          <Grivei
            ipostaza={online ? 'alearga' : 'calm'}
            ton="calm"
            compact
            dimensiune="mic"
            titlu={online ? t('cerere.offline.inAsteptareTitlu') : t('cerere.offline.salvataTitlu')}
            mesaj={
              trimiteOffline
                ? t('cerere.offline.trimitereAutomata')
                : online
                  ? t('cerere.offline.inAsteptareMesaj')
                  : t('cerere.offline.salvataMesaj')
            }
          />
          {online && (
            <div className="mt-4 space-y-3">
              {captcha && (
                <div className="rounded-xl border border-orange-200 bg-white p-3.5">
                  <div className="flex items-center justify-between">
                    <label className="text-sm font-semibold text-slate-800" htmlFor="captchaOfflineRaspuns">
                      {t('cerere.campuri.captchaEticheta')}{' '}
                      <span className="font-mono text-base text-orange-800">{captcha.intrebare}</span>
                    </label>
                    <button
                      type="button"
                      onClick={() => void reincarcaCaptcha()}
                      className="text-xs font-medium text-slate-600 underline hover:text-slate-900"
                    >
                      {t('cerere.campuri.captchaAlta')}
                    </button>
                  </div>
                  <input
                    id="captchaOfflineRaspuns"
                    type="number"
                    value={captchaOfflineRaspuns}
                    onChange={(e) => setCaptchaOfflineRaspuns(e.target.value)}
                    placeholder={t('cerere.campuri.captchaPlaceholder')}
                    className="mt-2 w-44 rounded-xl border border-slate-300 px-3 py-2 text-sm"
                  />
                </div>
              )}
              <div className="flex flex-wrap gap-2">
                <button
                  type="button"
                  disabled={trimiteOffline}
                  onClick={() => void trimiteCerereaOffline(cerereOfflineSalvata, captchaOfflineRaspuns)}
                  className="rounded-xl bg-orange-700 px-4 py-2.5 text-sm font-semibold text-white hover:bg-orange-800 disabled:opacity-50"
                >
                  {trimiteOffline ? t('cerere.butoane.seTrimite') : t('cerere.offline.trimiteSalvata')}
                </button>
                <button
                  type="button"
                  onClick={() => {
                    void stergeCerereOffline(cerereOfflineSalvata.idempotencyKey);
                    setCerereOfflineSalvata(null);
                  }}
                  className="rounded-xl border border-slate-300 bg-white px-4 py-2.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                >
                  {t('cerere.offline.stergeSalvata')}
                </button>
              </div>
            </div>
          )}
        </div>
      )}

      <div className="mb-4 flex flex-wrap items-start justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">{t('cerere.titlu')}</h1>
          <p className="mt-1 text-sm text-slate-600">{t('cerere.subtitlu')}</p>
        </div>

        <button
          type="button"
          onClick={() => {
            setModUnDeget((v) => !v);
            setPas(1);
            setEroare(null);
          }}
          aria-pressed={modUnDeget}
          className={`rounded-xl border px-3.5 py-2 text-xs font-semibold transition ${
            modUnDeget
              ? 'border-orange-600 bg-orange-50 text-orange-900'
              : 'border-slate-300 bg-white text-slate-700 hover:bg-slate-50'
          }`}
        >
          {modUnDeget ? t('cerere.modCompact') : t('cerere.modUnDeget')}
        </button>
      </div>

      {/* Bara de progres cu Grivei și urme de lăbuțe */}
      <ProgresGrivei
        pasCurent={pas}
        totalPasi={totalPasi}
        inTrimitere={trimite}
        etichetePasi={etichetePasi}
      />

      {eroare && (
        <div role="alert" className="mb-4">
          <Grivei
            ipostaza="calm"
            ton="calm"
            compact
            dimensiune="mic"
            titlu={t('cerere.validare.titluEroare')}
            mesaj={eroare}
          />
        </div>
      )}

      {incarca ? (
        <Grivei
          ipostaza="calm"
          ton="calm"
          titlu={t('cerere.validare.seIncarcaTitlu')}
          mesaj={t('cerere.validare.seIncarcaMesaj')}
        />
      ) : (
        <form onSubmit={handleSubmit} className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm sm:p-6">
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

          {arataJudetSiNivel && (
            <div className="space-y-5">
              <div>
                <label className="block text-sm font-semibold text-slate-700" htmlFor="judet">
                  {t('cerere.campuri.judet')}
                </label>
                <select
                  id="judet"
                  value={judetCod}
                  onChange={(e) => schimbaJudet(e.target.value)}
                  className={`mt-1.5 w-full rounded-xl border border-slate-300 bg-white px-3.5 focus:border-orange-600 focus:outline-none ${
                    modUnDeget ? 'min-h-14 text-base' : 'py-2.5 text-sm'
                  }`}
                >
                  {judete.map((j) => (
                    <option key={j.id} value={j.cod}>
                      {j.nume} ({j.cod})
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <span className="block text-sm font-semibold text-slate-700">Tipul cererii</span>
                <div className="mt-1.5 grid grid-cols-2 gap-2 sm:grid-cols-4">
                  {(['PROVIZII', 'EVACUARE', 'SPRIJIN_PSIHOLOGIC', 'ANIMALE'] as TipCerere[]).map((tc) => (
                    <button
                      key={tc}
                      type="button"
                      onClick={() => setTipCerere(tc)}
                      className={`rounded-xl border px-2.5 py-2 text-xs font-semibold transition ${
                        tipCerere === tc
                          ? 'border-orange-600 bg-orange-50 text-orange-950'
                          : 'border-slate-200 bg-white text-slate-700 hover:bg-slate-50'
                      }`}
                    >
                      {ETICHETE_TIP_CERERE[tc]}
                    </button>
                  ))}
                </div>
              </div>

              <div>
                <span className="block text-sm font-semibold text-slate-700">{t('cerere.campuri.nivelUrgenta')}</span>
                <div className={`mt-2 grid gap-2.5 ${modUnDeget ? 'grid-cols-1' : 'sm:grid-cols-2'}`}>
                  {NIVELE_ORDINE.map((valoare) => (
                    <button
                      key={valoare}
                      type="button"
                      onClick={() => setNivelUrgenta(valoare)}
                      aria-pressed={nivelUrgenta === valoare}
                      className={`rounded-xl border text-left transition ${
                        modUnDeget ? 'min-h-16 p-4' : 'p-3'
                      } ${
                        nivelUrgenta === valoare
                          ? valoare === 'CRITIC'
                            ? 'border-red-600 bg-red-50 ring-2 ring-red-600'
                            : 'border-orange-600 bg-orange-50 ring-2 ring-orange-600'
                          : 'border-slate-200 hover:bg-slate-50'
                      }`}
                    >
                      <div className="text-sm font-bold text-slate-900">{t(`cerere.nivele.${valoare}.nume`)}</div>
                      <div className="mt-0.5 text-xs text-slate-600">{t(`cerere.nivele.${valoare}.desc`)}</div>
                    </button>
                  ))}
                </div>
              </div>
            </div>
          )}

          {arataDescriere && (
            <div className={arataJudetSiNivel ? 'mt-5' : ''}>
              <div className="flex flex-wrap items-center justify-between gap-2">
                <label className="block text-sm font-semibold text-slate-700" htmlFor="descriere">
                  {t('cerere.campuri.descriere')}
                </label>
                <div className="flex flex-wrap items-center gap-1.5">
                  <button
                    type="button"
                    onClick={pornesteDictareVoce}
                    className={`rounded-lg border px-2.5 py-1 text-xs font-semibold ${
                      dictareActiva
                        ? 'border-red-500 bg-red-50 text-red-800'
                        : 'border-slate-300 bg-white text-slate-700 hover:bg-slate-50'
                    }`}
                  >
                    {dictareActiva ? '🎙️ Ascult...' : '🎙️ Dictează vocal'}
                  </button>
                  <button
                    type="button"
                    disabled={extragereInCurs || !online}
                    onClick={() => void handleCompleteazaCuGrivei()}
                    className="rounded-lg bg-slate-900 px-2.5 py-1 text-xs font-semibold text-white hover:bg-slate-800 disabled:opacity-50"
                  >
                    {extragereInCurs ? 'Se analizează...' : '✨ Completează cu Grivei'}
                  </button>
                </div>
              </div>
              <textarea
                id="descriere"
                rows={modUnDeget ? 5 : 4}
                value={descriere}
                onChange={(e) => setDescriere(e.target.value)}
                placeholder={t('cerere.campuri.descrierePlaceholder')}
                className={`mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 focus:border-orange-600 focus:outline-none ${
                  modUnDeget ? 'text-base' : 'text-sm'
                }`}
              />
              {notaExtragereAi && (
                <div className="mt-2 rounded-xl border border-indigo-200 bg-indigo-50 px-3 py-2 text-xs text-indigo-950">
                  <strong>Grivei a completat propunerea:</strong> {notaExtragereAi} (persoane: {nrPersoane}, răniți:{' '}
                  {areRaniti ? 'DA' : 'NU'}, vulnerabili: {areVulnerabili ? 'DA' : 'NU'}).
                </div>
              )}
              {sfaturiContext.length > 0 && (
                <div className="mt-2.5 space-y-2">
                  {sfaturiContext.map((sf) => (
                    <div
                      key={sf.cod}
                      className="rounded-xl border border-amber-300 bg-amber-50 p-3 text-xs text-amber-950"
                    >
                      <div className="flex flex-wrap items-center justify-between gap-1 font-bold">
                        <span>⚠️ Sfat oficial Grivei: {sf.titlu}</span>
                        <span className="font-mono text-[10px] text-amber-800">{sf.cod}</span>
                      </div>
                      <p className="mt-1 leading-relaxed">{sf.continut}</p>
                      <div className="mt-1 text-[10px] text-amber-800">Sursă: {sf.sursaOficiala}</div>
                    </div>
                  ))}
                </div>
              )}
            </div>
          )}

          {arataLocatie && (
            <div className="space-y-4">
              <div>
                <label className="block text-sm font-semibold text-slate-700" htmlFor="adresa">
                  {t('cerere.campuri.adresa')}
                </label>
                <input
                  id="adresa"
                  type="text"
                  value={adresa}
                  onChange={(e) => setAdresa(e.target.value)}
                  placeholder={t('cerere.campuri.adresaPlaceholder')}
                  className={`mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 focus:border-orange-600 focus:outline-none ${
                    modUnDeget ? 'min-h-14 text-base' : 'py-2.5 text-sm'
                  }`}
                />
              </div>

              <div className="flex flex-wrap items-center justify-between gap-2">
                <span className="text-xs text-slate-600">{t('cerere.campuri.hartaAjutor')}</span>
                <button
                  type="button"
                  onClick={detecteazaGps}
                  className={`rounded-xl border border-slate-300 bg-slate-50 font-semibold text-slate-700 hover:bg-slate-100 ${
                    modUnDeget ? 'min-h-12 px-4 text-sm' : 'px-3 py-1.5 text-xs'
                  }`}
                >
                  {t('cerere.campuri.butonGps')}
                </button>
              </div>
              {gpsStatus && (
                <p role="status" className="text-xs font-medium text-slate-600">
                  {gpsStatus}
                </p>
              )}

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
                    {t('cerere.campuri.latitudine')}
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
                    {t('cerere.campuri.longitudine')}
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

          {arataPersoaneSiRaportor && (
            <div className="space-y-5">
              <div className={`grid gap-3 ${modUnDeget ? 'grid-cols-1' : 'sm:grid-cols-3'}`}>
                <div>
                  <label className="block text-sm font-semibold text-slate-700" htmlFor="nrPersoane">
                    {t('cerere.campuri.nrPersoane')}
                  </label>
                  <input
                    id="nrPersoane"
                    type="number"
                    min={1}
                    max={1000}
                    value={nrPersoane}
                    onChange={(e) => setNrPersoane(Math.max(1, Number(e.target.value)))}
                    className={`mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 ${
                      modUnDeget ? 'min-h-14 text-base' : 'py-2 text-sm'
                    }`}
                  />
                </div>
                <label
                  className={`flex cursor-pointer items-center gap-3 rounded-xl border border-slate-200 text-sm ${
                    modUnDeget ? 'min-h-14 px-4' : 'p-3'
                  }`}
                >
                  <input
                    type="checkbox"
                    checked={areVulnerabili}
                    onChange={(e) => setAreVulnerabili(e.target.checked)}
                    className="h-5 w-5 accent-orange-700"
                  />
                  <span>{t('cerere.campuri.vulnerabili')}</span>
                </label>
                <label
                  className={`flex cursor-pointer items-center gap-3 rounded-xl border border-slate-200 text-sm ${
                    modUnDeget ? 'min-h-14 px-4' : 'p-3'
                  }`}
                >
                  <input
                    type="checkbox"
                    checked={areRaniti}
                    onChange={(e) => setAreRaniti(e.target.checked)}
                    className="h-5 w-5 accent-orange-700"
                  />
                  <span>{t('cerere.campuri.raniti')}</span>
                </label>
              </div>

              {/* Raportare pentru altcineva (vecin / rudă fără telefon) */}
              <div className="rounded-xl border border-slate-200 bg-slate-50 p-4">
                <label className="flex cursor-pointer items-start gap-3 text-sm font-semibold text-slate-800">
                  <input
                    type="checkbox"
                    checked={raportatPentruAltcineva}
                    onChange={(e) => setRaportatPentruAltcineva(e.target.checked)}
                    className="mt-0.5 h-5 w-5 accent-orange-700"
                  />
                  <span>{t('cerere.campuri.raportareAltcineva')}</span>
                </label>

                {raportatPentruAltcineva && (
                  <div className="mt-3 space-y-3 border-t border-slate-200 pt-3">
                    <p className="text-xs text-slate-600">{t('cerere.campuri.raportareAltcinevaNota')}</p>
                    <div className="grid gap-3 sm:grid-cols-2">
                      <div>
                        <label className="block text-xs font-semibold text-slate-700" htmlFor="raportorNume">
                          {t('cerere.campuri.raportorNume')}
                        </label>
                        <input
                          id="raportorNume"
                          type="text"
                          maxLength={100}
                          value={raportorNume}
                          onChange={(e) => setRaportorNume(e.target.value)}
                          placeholder={t('cerere.campuri.raportorNumePlaceholder')}
                          className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
                        />
                      </div>
                      <div>
                        <label className="block text-xs font-semibold text-slate-700" htmlFor="raportorContact">
                          {t('cerere.campuri.raportorContact')}
                        </label>
                        <input
                          id="raportorContact"
                          type="text"
                          maxLength={100}
                          value={raportorContact}
                          onChange={(e) => setRaportorContact(e.target.value)}
                          placeholder={t('cerere.campuri.raportorContactPlaceholder')}
                          className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
                        />
                      </div>
                    </div>
                    <div>
                      <label className="block text-xs font-semibold text-slate-700" htmlFor="beneficiarNume">
                        {t('cerere.campuri.beneficiarNume')}
                      </label>
                      <input
                        id="beneficiarNume"
                        type="text"
                        maxLength={100}
                        value={beneficiarNume}
                        onChange={(e) => setBeneficiarNume(e.target.value)}
                        placeholder={t('cerere.campuri.beneficiarNumePlaceholder')}
                        className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
                      />
                    </div>
                  </div>
                )}
              </div>
            </div>
          )}

          {arataResurse && (
            <div className={arataPersoaneSiRaportor ? 'mt-5' : ''}>
              <span className="block text-sm font-semibold text-slate-700">{t('cerere.campuri.resurseNecesare')}</span>
              <div className="mt-2 divide-y divide-slate-100 rounded-xl border border-slate-200">
                {resurseDisponibile.map((r) => {
                  const selectata = resurseSelectate[r.id] !== undefined;
                  return (
                    <div
                      key={r.id}
                      className={`flex flex-wrap items-center justify-between gap-3 px-4 ${
                        modUnDeget ? 'py-4' : 'py-3'
                      }`}
                    >
                      <label className="flex cursor-pointer items-center gap-3 text-sm">
                        <input
                          type="checkbox"
                          checked={selectata}
                          onChange={() => toggleResursa(r.id)}
                          className="h-5 w-5 accent-orange-700"
                        />
                        <div>
                          <div className="font-medium text-slate-900">{r.nume}</div>
                          <div className="text-xs text-slate-500">
                            {t('cerere.campuri.unitate')}: {r.unitateMasura}
                          </div>
                        </div>
                      </label>
                      {selectata && (
                        <div className="flex items-center gap-2">
                          <input
                            type="number"
                            min={1}
                            max={10000}
                            aria-label={`${r.nume} (${r.unitateMasura})`}
                            value={resurseSelectate[r.id]}
                            onChange={(e) => seteazaCantitate(r.id, Number(e.target.value))}
                            className="w-24 rounded-lg border border-slate-300 px-2.5 py-2 text-right text-sm"
                          />
                          <span className="text-xs text-slate-500">{r.unitateMasura}</span>
                        </div>
                      )}
                    </div>
                  );
                })}
              </div>
            </div>
          )}

          {arataRezumatSiFinal && (
            <div className="space-y-5">
              <div className="rounded-xl border border-slate-200 bg-slate-50 p-4 text-sm">
                <div className="font-bold text-slate-900">{t('cerere.campuri.rezumatTitlu')}</div>
                <dl className="mt-2 grid gap-1.5 text-xs sm:grid-cols-2">
                  <div>
                    <dt className="text-slate-500">{t('cerere.campuri.rezumatJudetUrgenta')}</dt>
                    <dd className="font-semibold text-slate-900">
                      {judetCod} — {t(`cerere.nivele.${nivelUrgenta}.nume`)}
                    </dd>
                  </div>
                  <div>
                    <dt className="text-slate-500">{t('cerere.campuri.rezumatPersoane')}</dt>
                    <dd className="font-semibold text-slate-900">
                      {nrPersoane}
                      {areVulnerabili ? ` • ${t('cerere.campuri.vulnerabili')}` : ''}
                      {areRaniti ? ` • ${t('cerere.campuri.raniti')}` : ''}
                    </dd>
                  </div>
                  <div className="sm:col-span-2">
                    <dt className="text-slate-500">{t('cerere.campuri.adresa')}</dt>
                    <dd className="font-semibold text-slate-900">{adresa}</dd>
                  </div>
                  {raportatPentruAltcineva && (
                    <>
                      <div>
                        <dt className="text-slate-500">{t('cerere.campuri.rezumatRaportor')}</dt>
                        <dd className="font-semibold text-slate-900">
                          {raportorNume} ({raportorContact})
                        </dd>
                      </div>
                      {beneficiarNume && (
                        <div>
                          <dt className="text-slate-500">{t('cerere.campuri.rezumatBeneficiar')}</dt>
                          <dd className="font-semibold text-slate-900">{beneficiarNume}</dd>
                        </div>
                      )}
                    </>
                  )}
                  <div className="sm:col-span-2">
                    <dt className="text-slate-500">{t('cerere.campuri.resurseNecesare')}</dt>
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

              {/* Consimțământ GDPR cu linkuri spre Confidențialitate și Termeni */}
              <div className="rounded-xl border border-slate-200 bg-white p-4">
                <label className="flex cursor-pointer items-start gap-3 text-xs leading-relaxed text-slate-700">
                  <input
                    id="consimtamantGdpr"
                    type="checkbox"
                    checked={consimtamantGdpr}
                    onChange={(e) => setConsimtamantGdpr(e.target.checked)}
                    className="mt-0.5 h-5 w-5 shrink-0 accent-orange-700"
                  />
                  <span>
                    {t('cerere.campuri.gdprText')}{' '}
                    <Link to="/confidentialitate" target="_blank" className="font-semibold text-orange-800 underline">
                      {t('nav.confidentialitate')}
                    </Link>{' '}
                    {t('cerere.campuri.gdprSi')}{' '}
                    <Link to="/termeni" target="_blank" className="font-semibold text-orange-800 underline">
                      {t('nav.termeni')}
                    </Link>
                    .
                  </span>
                </label>
              </div>

              {online && captcha && (
                <div className="rounded-xl border border-slate-200 p-4">
                  <div className="flex items-center justify-between">
                    <label className="text-sm font-semibold text-slate-800" htmlFor="captchaRaspuns">
                      {t('cerere.campuri.captchaEticheta')}{' '}
                      <span className="font-mono text-base text-orange-800">{captcha.intrebare}</span>
                    </label>
                    <button
                      type="button"
                      onClick={() => void reincarcaCaptcha()}
                      className="text-xs font-medium text-slate-600 underline hover:text-slate-900"
                    >
                      {t('cerere.campuri.captchaAlta')}
                    </button>
                  </div>
                  <input
                    id="captchaRaspuns"
                    type="number"
                    value={captchaRaspuns}
                    onChange={(e) => setCaptchaRaspuns(e.target.value)}
                    placeholder={t('cerere.campuri.captchaPlaceholder')}
                    className={`mt-2 w-44 rounded-lg border border-slate-300 px-3 ${
                      modUnDeget ? 'min-h-12 text-base' : 'py-2 text-sm'
                    }`}
                  />
                </div>
              )}
            </div>
          )}

          <div className="mt-6 flex items-center justify-between gap-3 border-t border-slate-100 pt-4">
            <button
              type="button"
              disabled={pas === 1}
              onClick={() => {
                setEroare(null);
                setPas((p) => Math.max(1, p - 1));
              }}
              className={`rounded-xl border border-slate-300 bg-white font-medium text-slate-700 hover:bg-slate-50 disabled:invisible ${
                modUnDeget ? 'min-h-14 px-5 text-base' : 'px-4 py-2 text-sm'
              }`}
            >
              {t('cerere.butoane.inapoi')}
            </button>

            {pas < totalPasi ? (
              <button
                type="button"
                onClick={pasUrmator}
                className={`rounded-xl bg-slate-900 font-semibold text-white hover:bg-slate-800 ${
                  modUnDeget ? 'min-h-14 flex-1 px-6 text-base' : 'px-5 py-2.5 text-sm'
                }`}
              >
                {t('cerere.butoane.urmator')}
              </button>
            ) : (
              <button
                type="submit"
                disabled={trimite}
                className={`rounded-xl bg-orange-700 font-semibold text-white hover:bg-orange-800 disabled:opacity-50 ${
                  modUnDeget ? 'min-h-14 flex-1 px-6 text-base' : 'px-6 py-2.5 text-sm'
                }`}
              >
                {trimite
                  ? t('cerere.butoane.seTrimite')
                  : online
                    ? t('cerere.butoane.trimite')
                    : t('cerere.butoane.salveazaOffline')}
              </button>
            )}
          </div>
        </form>
      )}
    </div>
  );
}
