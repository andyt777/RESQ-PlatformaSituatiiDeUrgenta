import type { CartonasSfatDto } from '../types/api';

/**
 * Copie statică, verificată de om, a cartonașelor oficiale DSU/IGSU (RO / EN / UA / HU).
 * Inclusă direct în bundle-ul precache-uit PWA (IMPLEMENTARE.md — Etapa 4) astfel încât
 * sfaturile pentru cutremur, inundație, incendiu, accident chimic și Rucsacul lui Grivei
 * să se deschidă 100% offline, fără server și fără AI, cu textul oficial neschimbat.
 */
interface IntrareOficialaOffline {
  cod: string;
  tipIncident: string;
  categorie: string;
  sursaOficiala: string;
  regulaContext?: string;
  ro: { titlu: string; continut: string };
  en?: { titlu: string; continut: string };
  ua?: { titlu: string; continut: string };
  hu?: { titlu: string; continut: string };
}

const INTRARI_OFICIALE: IntrareOficialaOffline[] = [
  {
    cod: 'CUTR-01',
    tipIncident: 'CUTREMUR',
    categorie: 'ACTIUNE_IMEDIATA',
    sursaOficiala: 'DSU / IGSU — Platforma fiipregatit.ro (Ghid Cutremur)',
    ro: {
      titlu: 'În timpul cutremurului: protejează capul și rămâi pe loc',
      continut:
        'Rămâi în interior până se oprește mișcarea. Adăpostește-te sub o masă solidă sau lângă un perete de rezistență, departe de ferestre și mobilier înalt. Nu folosi liftul și nu fugi pe scări în timpul seismului.',
    },
    en: {
      titlu: 'During an earthquake: protect your head and stay put',
      continut:
        'Stay indoors until shaking stops. Take cover under a sturdy table or next to a load-bearing wall, away from windows and tall furniture. Do not use elevators or run down stairs during the tremor.',
    },
    ua: {
      titlu: 'Під час землетрусу: захистіть голову та залишайтеся на місці',
      continut:
        'Залишайтеся всередині, поки поштовхи не припиняться. Сховайтеся під міцним столом або біля несучої стіни, подалі від вікон. Не користуйтеся ліфтом і не біжіть сходами під час землетрусу.',
    },
    hu: {
      titlu: 'Földrengés közben: védje a fejét és maradjon a helyén',
      continut:
        'Maradjon bent, amíg a rengés meg nem áll. Húzódjon erős asztal alá vagy teherhordó fal mellé, ablakoktól távol. Ne használja a liftet és ne fusson le a lépcsőn rengés közben.',
    },
  },
  {
    cod: 'CUTR-02',
    tipIncident: 'CUTREMUR',
    categorie: 'ACTIUNE_IMEDIATA',
    sursaOficiala: 'DSU / IGSU — Platforma fiipregatit.ro (După cutremur)',
    ro: {
      titlu: 'După cutremur: verifică gazul și ieși în spațiu deschis',
      continut:
        'Dacă simți miros de gaz, închide robinetul principal, deschide ferestrele și părăsește clădirea fără a aprinde lumina sau chibrituri. Odată ieșit, mergi într-un spațiu deschis, departe de clădiri și cabluri electrice.',
    },
    en: {
      titlu: 'After an earthquake: check gas and move to open space',
      continut:
        'If you smell gas, shut off the main valve, open windows and leave the building without switching lights or lighting matches. Move to an open area away from buildings and power lines.',
    },
    ua: {
      titlu: 'Після землетрусу: перевірте газ і вийдіть на відкритий простір',
      continut:
        'Якщо відчуваєте запах газу, перекрийте вентиль, відчиніть вікна та залиште будівлю, не вмикаючи світло і не запалюючи сірники. Відійдіть на відкриту місцевість подалі від будівель.',
    },
    hu: {
      titlu: 'Földrengés után: ellenőrizze a gázt és menjen nyílt területre',
      continut:
        'Ha gázszagot érez, zárja el a főcsapot, nyisson ablakot és hagyja el az épületet villanykapcsolás vagy gyufa nélkül. Menjen nyílt területre, távol az épületektől és vezetékektől.',
    },
  },
  {
    cod: 'INUND-01',
    tipIncident: 'INUNDATIE',
    categorie: 'ACTIUNE_IMEDIATA',
    sursaOficiala: 'DSU / IGSU — Platforma fiipregatit.ro (Ghid Inundații)',
    regulaContext: 'APA_INUNDATIE',
    ro: {
      titlu: 'Inundație: urcă la etaj superior și oprește curentul',
      continut:
        'Deconectează energia electrică și gazul doar dacă poți ajunge la panou în siguranță, fără a sta în apă. Mută-te la un etaj superior sau pe un teren înalt și nu traversa cursuri de apă cu curent rapid.',
    },
    en: {
      titlu: 'Flood: move to higher ground and shut off power safely',
      continut:
        'Disconnect electricity and gas only if you can reach the panel safely without standing in water. Move to an upper floor or high ground and never walk or drive through moving floodwater.',
    },
    ua: {
      titlu: 'Повінь: підніміться вище та безпечно вимкніть електрику',
      continut:
        'Вимкніть електрику та газ лише якщо можете безпечно дістатися щитка, не стоячи у воді. Підніміться на верхній поверх або височину і не переходьте швидку воду.',
    },
    hu: {
      titlu: 'Árvíz: menjen magasabb szintre és biztonságosan áramtalanítson',
      continut:
        'Csak akkor kapcsolja le az áramot és a gázt, ha szárazon eléri a kapcsolót. Menjen emeletre vagy magasabb területre, és ne keljen át gyors folyású vízen.',
    },
  },
  {
    cod: 'CTX-FUM',
    tipIncident: 'INCENDIU',
    categorie: 'CONTEXT',
    sursaOficiala: 'DSU / IGSU — Ghid Incendiu în locuință',
    regulaContext: 'FUM',
    ro: {
      titlu: 'Fum dens: deplasează-te aplecat și acoperă gura cu un material umed',
      continut:
        'Aerul respirabil rămâne aproape de podea. Acoperă nasul și gura cu o cârpă umedă, deplasează-te cât mai jos spre ieșire și verifică temperatura ușilor cu dosul palmei înainte de a le deschide.',
    },
    en: {
      titlu: 'Dense smoke: stay low and cover mouth with a damp cloth',
      continut:
        'Breathable air stays close to the floor. Cover your nose and mouth with a damp cloth, crawl low toward the exit and test doors with the back of your hand before opening.',
    },
  },
  {
    cod: 'CTX-EXCLUDERE',
    tipIncident: 'ACCIDENT_CHIMIC',
    categorie: 'CONTEXT',
    sursaOficiala: 'DSU / IGSU — Adăpostire pe loc (Accident chimic)',
    regulaContext: 'ZONA_EXCLUDERE',
    ro: {
      titlu: 'Zonă de excludere: rămâi în casă și etanșează ferestrele',
      continut:
        'Rămâi în interior, închide toate ușile și ferestrele, oprește ventilația și aerul condiționat. Așază prosoape umede la crăpăturile ușilor și așteaptă semnalul oficial al autorităților înainte de a ieși.',
    },
    en: {
      titlu: 'Exclusion zone: shelter in place and seal windows',
      continut:
        'Stay indoors, close all doors and windows, and turn off ventilation and air conditioning. Place wet towels at door gaps and wait for official clearance before going outside.',
    },
  },
  {
    cod: 'CTX-NOAPTE-CURENT',
    tipIncident: 'GENERAL',
    categorie: 'CONTEXT',
    sursaOficiala: 'DSU — Recomandări pană de curent',
    regulaContext: 'NOAPTE_CURENT',
    ro: {
      titlu: 'Pană de curent pe timp de noapte: folosește lanterna, nu lumânări',
      continut:
        'Folosește o lanternă cu baterii sau lumina telefonului în mod economic. Evită lumânările și flacăra deschisă din cauza riscului de incendiu și de posibile scurgeri de gaze. Păstrează bateria telefonului pentru urgențe.',
    },
    en: {
      titlu: 'Nighttime power outage: use a flashlight, not candles',
      continut:
        'Use a battery flashlight or phone light in power-saving mode. Avoid candles and open flames due to fire and gas-leak risks. Conserve phone battery for emergency calls.',
    },
  },
  {
    cod: 'RUC-01',
    tipIncident: 'GENERAL',
    categorie: 'RUCSAC',
    sursaOficiala: 'DSU — Kitul de supraviețuire (fiipregatit.ro)',
    ro: {
      titlu: 'Apă potabilă pentru 3 zile',
      continut: 'Minimum 2–3 litri de apă potabilă pe zi de persoană (pentru 3 zile), în sticle sigilate.',
    },
    en: {
      titlu: 'Drinking water for 3 days',
      continut: 'At least 2–3 liters of sealed drinking water per person per day for 3 days.',
    },
  },
  {
    cod: 'RUC-02',
    tipIncident: 'GENERAL',
    categorie: 'RUCSAC',
    sursaOficiala: 'DSU — Kitul de supraviețuire (fiipregatit.ro)',
    ro: {
      titlu: 'Alimente neperisabile pentru 3 zile',
      continut:
        'Conserve cu cheiță, biscuiți, fructe uscate, batoane energizante și hrană specifică pentru sugari sau regimuri medicale.',
    },
    en: {
      titlu: 'Non-perishable food for 3 days',
      continut: 'Easy-open canned food, biscuits, dried fruit, energy bars and baby/medical food.',
    },
  },
  {
    cod: 'RUC-03',
    tipIncident: 'GENERAL',
    categorie: 'RUCSAC',
    sursaOficiala: 'DSU — Kitul de supraviețuire (fiipregatit.ro)',
    ro: {
      titlu: 'Lanternă, baterii de rezervă și baterie externă',
      continut: 'Lanternă LED, baterii de rezervă, powerbank încărcat pentru telefon și un radio portabil cu baterii.',
    },
    en: {
      titlu: 'Flashlight, spare batteries and power bank',
      continut: 'LED flashlight, spare batteries, charged power bank and portable battery radio.',
    },
  },
  {
    cod: 'RUC-04',
    tipIncident: 'GENERAL',
    categorie: 'RUCSAC',
    sursaOficiala: 'DSU — Kitul de supraviețuire (fiipregatit.ro)',
    ro: {
      titlu: 'Medicamente esențiale și trusă de prim ajutor',
      continut:
        'Rezervă de 3–5 zile din medicamentele cronice (cu rețetă/listă), plasturi, comprese sterile, dezinfectant și analgezice.',
    },
    en: {
      titlu: 'Essential medicines and first aid kit',
      continut: '3–5 days of chronic medications, bandages, sterile gauze, antiseptic and pain relievers.',
    },
  },
  {
    cod: 'RUC-05',
    tipIncident: 'GENERAL',
    categorie: 'RUCSAC',
    sursaOficiala: 'DSU — Kitul de supraviețuire (fiipregatit.ro)',
    ro: {
      titlu: 'Documente importante în folie impermeabilă + numerar',
      continut:
        'Copii după actele de identitate, acte medicale, polițe, numere de telefon scrise pe hârtie și o sumă mică de numerar.',
    },
    en: {
      titlu: 'Important documents in waterproof pouch + cash',
      continut: 'Copies of IDs, medical records, emergency phone numbers on paper and small cash.',
    },
  },
];

function mapeazaLimba(intrare: IntrareOficialaOffline, limba: string): CartonasSfatDto {
  const codLimba = limba.toLowerCase();
  const trad =
    codLimba === 'en'
      ? intrare.en
      : codLimba === 'ua'
        ? intrare.ua
        : codLimba === 'hu'
          ? intrare.hu
          : undefined;
  if (trad) {
    return {
      cod: intrare.cod,
      tipIncident: intrare.tipIncident,
      categorie: intrare.categorie,
      titlu: trad.titlu,
      continut: trad.continut,
      sursaOficiala: intrare.sursaOficiala,
      limbaAfisata: codLimba.toUpperCase(),
      verificatDeOm: true,
      verificatDe: 'Traducere verificată offline',
      motivContext: null,
    };
  }
  return {
    cod: intrare.cod,
    tipIncident: intrare.tipIncident,
    categorie: intrare.categorie,
    titlu: intrare.ro.titlu,
    continut: intrare.ro.continut,
    sursaOficiala: intrare.sursaOficiala,
    limbaAfisata: 'RO',
    verificatDeOm: true,
    verificatDe: 'Sursă oficială RO (offline)',
    motivContext: null,
  };
}

export function obtineSfaturiOffline(tipIncident: string | undefined, limba = 'ro'): CartonasSfatDto[] {
  const tip = tipIncident?.toUpperCase();
  return INTRARI_OFICIALE.filter(
    (i) => i.categorie !== 'RUCSAC' && (!tip || i.tipIncident === tip || i.tipIncident === 'GENERAL'),
  ).map((i) => mapeazaLimba(i, limba));
}

export function obtineRucsacOffline(limba = 'ro'): CartonasSfatDto[] {
  return INTRARI_OFICIALE.filter((i) => i.categorie === 'RUCSAC').map((i) => mapeazaLimba(i, limba));
}

export function evalueazaContextOffline(descriere: string, limba = 'ro'): CartonasSfatDto[] {
  const norm = descriere
    .normalize('NFD')
    .replace(/\p{M}+/gu, '')
    .toLowerCase();
  const rezultate: CartonasSfatDto[] = [];
  if (norm.includes('fum') || norm.includes('incend') || norm.includes('smoke')) {
    const f = INTRARI_OFICIALE.find((i) => i.cod === 'CTX-FUM');
    if (f) rezultate.push({ ...mapeazaLimba(f, limba), motivContext: 'Context detectat local: fum / incendiu' });
  }
  if (norm.includes('inund') || norm.includes('apa crest') || norm.includes('flood')) {
    const f = INTRARI_OFICIALE.find((i) => i.cod === 'INUND-01');
    if (f) rezultate.push({ ...mapeazaLimba(f, limba), motivContext: 'Context detectat local: inundație' });
  }
  if (norm.includes('curent') || norm.includes('bezna') || norm.includes('fara lumina')) {
    const f = INTRARI_OFICIALE.find((i) => i.cod === 'CTX-NOAPTE-CURENT');
    if (f) rezultate.push({ ...mapeazaLimba(f, limba), motivContext: 'Context detectat local: pană de curent' });
  }
  return rezultate;
}
