import type { IpostazaGrivei } from './Grivei';

export const CHEIE_TUR_GHIDAT = 'resq_tur_ghidat_vazut_v1';

export interface PasTurGrivei {
  titlu: string;
  mesaj: string;
  ipostaza: IpostazaGrivei;
  ton: 'calm' | 'jucaus';
  ruta?: string;
  etichetaActiune?: string;
}

export const PASI_TUR_GRIVEI: PasTurGrivei[] = [
  {
    titlu: 'Bine ai venit pe ResQ! Sunt Grivei.',
    mesaj:
      'ResQ coordonează resurse, voluntari, spitale și organizații partenere în situații de urgență (inundații, cutremure, incendii, epidemii). Îți arăt în 6 pași scurți unde găsești totul.',
    ipostaza: 'atent',
    ton: 'jucaus',
  },
  {
    titlu: '1. Cere ajutor rapid (fără cont)',
    mesaj:
      'Cetățenii pot trimite o cerere în 4 pași (sau în modul „Un deget” și în 4 limbi: RO, EN, UA, HU), cu dictare vocală / completare AI și cod unic de confirmare din 6 cifre.',
    ipostaza: 'calm',
    ton: 'calm',
    ruta: '/cerere',
    etichetaActiune: 'Deschide „Cere ajutor”',
  },
  {
    titlu: '2. Ghid oficial offline & Informații publice',
    mesaj:
      'Ghidul Grivei oferă instrucțiuni oficiale DSU/IGSU (inclusiv offline), lista publică „De ce avem nevoie” (cu eticheta STOP donații), marcajele „Sunt în siguranță” și harta facilităților critice.',
    ipostaza: 'adulmeca',
    ton: 'jucaus',
    ruta: '/informatii',
    etichetaActiune: 'Vezi Info & Nevoi',
  },
  {
    titlu: '3. Coordonatorul inteligent (Hartă, Plan B & Copilot)',
    mesaj:
      'Coordonatorii văd coada prioritizată dinamic cu explicație („De ce e pe locul 1?”), rutare Dijkstra care ocolește drumurile blocate, Plan B din județe vecine, loturi FEFO și Copilot RAG pe proceduri oficiale.',
    ipostaza: 'alearga',
    ton: 'jucaus',
    ruta: '/login',
    etichetaActiune: 'Autentificare personal',
  },
  {
    titlu: '4. Voluntarii pe teren (PWA Offline & Siguranță)',
    mesaj:
      'Voluntarii lucrează și fără internet (coada din IndexedDB e criptată local WebCrypto AES-GCM), au buton „Navighează”, check-in „Sunt bine” în zone de risc și protecție împotriva epuizării.',
    ipostaza: 'multumit',
    ton: 'jucaus',
    ruta: '/inscriere-voluntar',
    etichetaActiune: 'Formular „Devino voluntar”',
  },
  {
    titlu: '5. Replay al crizei & Protecția datelor',
    mesaj:
      'La final, Replay-ul redă time-lapse întreaga intervenție pe hartă. Datele personale sunt criptate AES-256-GCM, jurnalul de audit are lanț SHA-256 verificabil, iar după 90 de zile cererile se anonimizează automat.',
    ipostaza: 'multumit',
    ton: 'jucaus',
    ruta: '/design-system',
    etichetaActiune: 'Vezi Design System & Grivei',
  },
];
