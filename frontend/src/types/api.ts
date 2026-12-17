export type Rol = 'ADMIN' | 'COORDONATOR' | 'VOLUNTAR' | 'SPITAL' | 'PARTENER' | 'INGINER';

export type TipCerere = 'PROVIZII' | 'EVACUARE' | 'SPRIJIN_PSIHOLOGIC' | 'ANIMALE' | 'INSTITUTIONALA';

export type StareFacilitate = 'NORMAL' | 'AGLOMERAT' | 'PLIN' | 'INCHIS';

export type StareCladire = 'SIGURA' | 'VERIFICARE' | 'PERICULOASA';

export type CategorieAnunt = 'GENERAL' | 'ADAPOSTIRE_PE_LOC' | 'REFUGIATI' | 'METEO' | 'EVACUARE';

export type StareRevendicare = 'ACTIVA' | 'IN_DESFASURARE' | 'FINALIZATA' | 'ANULATA' | 'EXPIRATA';

export type NivelUrgenta = 'CRITIC' | 'RIDICAT' | 'MEDIU' | 'SCAZUT';

export type StatusCerere = 'NOUA' | 'ALOCATA' | 'IN_LIVRARE' | 'REZOLVATA' | 'DUPLICAT';

export type StatusMisiune = 'ACTIVA' | 'IN_LIVRARE' | 'FINALIZATA' | 'ANULATA';

export type TipMiscare = 'INTRARE' | 'IESIRE';

export type Abilitate =
  | 'SOFER'
  | 'PRIM_AJUTOR'
  | 'LOGISTICA'
  | 'MEDIC'
  | 'BARCA'
  | 'MASINA_4X4'
  | 'PSIHOLOG'
  | 'INGINER_STRUCTURIST';

export type TipAlerta =
  | 'STOC_SUB_PRAG'
  | 'PROGNOZA_EPUIZARE'
  | 'MISIUNE_BLOCATA'
  | 'LOT_EXPIRA_CURAND'
  | 'VOLUNTAR_FARA_CONFIRMARE';

export type TipActiuneOffline = 'PORNIRE' | 'FINALIZARE' | 'CHECKIN_SIGURANTA';

export type TipIncident = 'INUNDATIE' | 'CUTREMUR' | 'INCENDIU' | 'EPIDEMIE' | 'ACCIDENT_CHIMIC' | 'REFUGIATI';

export type StareIncident = 'ACTIV' | 'INCHIS';

export type TipZonaHarta = 'INUNDATA' | 'EVACUARE' | 'EXCLUDERE' | 'DRUM_BLOCAT';

export type StareVerificare = 'NEVERIFICATA' | 'CONFIRMATA_TEREN' | 'CONFIRMATA_OFICIAL';

export type TipActiune =
  | 'CONFIRMARE_ALOCARE'
  | 'MODIFICARE_ALOCARE'
  | 'MISCARE_STOC'
  | 'SCHIMBARE_NIVEL'
  | 'UNIRE_DUPLICATE'
  | 'PORNIRE_MISIUNE'
  | 'FINALIZARE_MISIUNE'
  | 'COD_CONFIRMARE_GRESIT'
  | 'DEBLOCARE_MISIUNE'
  | 'CREARE_ADAPOST'
  | 'EDITARE_ADAPOST'
  | 'ADMINISTRARE_UTILIZATOR'
  | 'DECONECTARE'
  | 'REANTRENARE_ML'
  | 'CREARE_INCIDENT'
  | 'INCHIDERE_INCIDENT'
  | 'GESTIONARE_ZONA_HARTA'
  | 'VERIFICARE_CERERE';

export interface EroareDto {
  eroare: string;
  mesaj: string;
  timestamp: string;
}

export interface LoginDto {
  token: string;
  tip: string;
  expiraLa: string;
  id: number;
  nume: string;
  email: string;
  rol: Rol;
}

export interface CaptchaDto {
  id: string;
  intrebare: string;
}

export interface JudetDto {
  id: number;
  cod: string;
  nume: string;
}

export interface ResursaDto {
  id: number;
  nume: string;
  tip: string;
  unitateMasura: string;
  perisabila: boolean;
}

export interface ResursaCerutaRequest {
  resursaId: number;
  cantitate: number;
}

export interface ResursaCerutaDto {
  resursaId: number;
  nume: string;
  cantitate: number;
  unitateMasura: string;
}

export interface CerereRequest {
  descriere: string;
  adresa: string;
  latitudine: number;
  longitudine: number;
  nrPersoane: number;
  areVulnerabili: boolean;
  areRaniti: boolean;
  nivelUrgenta: NivelUrgenta;
  judetCod: string;
  resurse: ResursaCerutaRequest[];
  captchaId: string;
  captchaRaspuns: number | null;
  website: string;
  consimtamantGdpr?: boolean;
  raportatPentruAltcineva?: boolean;
  raportorNume?: string;
  raportorContact?: string;
  beneficiarNume?: string;
  extragereAiFolosita?: boolean;
  tipCerere?: TipCerere;
}

export interface CerereCreataDto {
  codUrmarire: string;
  codConfirmare: string;
  explicatieUrmarire: string;
  explicatieConfirmare: string;
  timpEstimatMinute: number | null;
}

export interface StatusCerereDto {
  codUrmarire: string;
  status: StatusCerere;
  nivelUrgenta: NivelUrgenta;
  dataCreare: string;
  dataRezolvare: string | null;
  timpEstimatMinute: number | null;
  evaluata?: boolean;
}

export interface DescompunereScorDto {
  puncteUrgenta: number;
  punctePersoane: number;
  puncteVulnerabili: number;
  puncteAsteptare: number;
  ajustareStrategie: number;
  strategie: string;
  motivStrategie: string | null;
  total: number;
  explicatieGrivei: string;
}

export interface RidicareMisiuneDto {
  ordine: number;
  adapostId: number;
  adapostNume: string;
  adapostAdresa: string;
  judetCod: string | null;
  distantaKm: number;
  resurse: ResursaCerutaDto[];
}

export interface LotStocDto {
  id: number;
  codLot: string;
  cantitate: number;
  dataExpirare: string;
  expiraInCurand: boolean;
}

export interface NotitaDto {
  id: number;
  cerereId: number;
  misiuneId: number | null;
  autorNume: string;
  autorRol: Rol;
  mesaj: string;
  creataLa: string;
}

export interface PredareTuraDto {
  oreAnalizate: number;
  generatLa: string;
  cereriPrimite: number;
  cereriRezolvate: number;
  cereriCriticeActive: number;
  misiuniBlocate: number;
  incidenteActive: number;
  stocuriInScadere: {
    stocId: number;
    adapostId: number;
    adapostNume: string;
    judetCod: string;
    resursaNume: string;
    cantitate: number;
    unitateMasura: string;
    oreRamaseEstimat: number | null;
  }[];
  loturiExpiraCurand: string[];
  puncteAtentie: string[];
}

export interface CautareRapidaDto {
  interogare: string;
  rezultate: {
    tip: 'CERERE' | 'ADAPOST' | 'VOLUNTAR' | 'INCIDENT' | string;
    id: number;
    titlu: string;
    subtitlu: string;
    ruta: string;
  }[];
}

export interface CerereCoadaDto {
  id: number;
  codUrmarire: string;
  descriere: string;
  adresa: string;
  latitudine: number;
  longitudine: number;
  nrPersoane: number;
  areVulnerabili: boolean;
  areRaniti: boolean;
  nivelUrgenta: NivelUrgenta;
  status: StatusCerere;
  dataCreare: string;
  minuteAsteptare: number;
  scor: number;
  judetCod: string;
  grupDuplicatId: number | null;
  resurse: ResursaCerutaDto[];
  nivelSugeratMl: NivelUrgenta | null;
  increderePrognozaMl: number | null;
  cuvinteCheieMl: string | null;
  timpEstimatMinute: number | null;
  raportatPentruAltcineva?: boolean;
  raportorNume?: string | null;
  raportorContact?: string | null;
  beneficiarNume?: string | null;
  incidentId?: number | null;
  incidentNume?: string | null;
  stareVerificare?: StareVerificare;
  descompunereScor?: DescompunereScorDto | null;
  limbaDetectata?: string | null;
  traducereRo?: string | null;
  extragereAiFolosita?: boolean;
  tipCerere?: TipCerere;
  institutieNume?: string | null;
}

export interface PropunereAlocareDto {
  cerereId: number;
  adapostId: number;
  adapostNume: string;
  adapostAdresa: string;
  distantaKm: number;
  voluntarId: number;
  voluntarNume: string;
  voluntarTelefon: string;
  voluntarAbilitati: Abilitate[];
  strategie?: string | null;
  planB?: 'NICIUNUL' | 'JUDET_VECIN' | 'IMPARTIT_DOUA_ADAPOSTURI' | string;
  ocolireDrumBlocat?: boolean;
  traseuDrum?: string[];
  motive?: string[];
  ridicari?: RidicareMisiuneDto[];
}

export interface GrupDuplicatDto {
  id: number;
  dataCreare: string;
  cereri: CerereCoadaDto[];
  distantaMaximaMetri?: number | null;
  diferentaMinute?: number | null;
  cuvinteComune?: string[];
  explicatie?: string | null;
}

export interface AdapostDto {
  id: number;
  nume: string;
  adresa: string;
  latitudine: number;
  longitudine: number;
  capacitate: number;
  ocupare: number;
  gradOcupare: number;
  judetCod: string;
  judetNume: string;
  acceptaAnimale?: boolean;
  codQrCheckin?: string | null;
  stareCladire?: StareCladire;
}

export interface AdapostRequest {
  nume: string;
  adresa: string;
  latitudine: number;
  longitudine: number;
  capacitate: number;
  ocupare: number;
  judetCod: string;
  acceptaAnimale?: boolean;
}

export interface StocDto {
  id: number;
  adapostId: number;
  resursaId: number;
  resursaNume: string;
  tipResursa: string;
  unitateMasura: string;
  cantitate: number;
  pragAlerta: number;
  subPrag: boolean;
  perisabila: boolean;
  dataExpirare: string | null;
  dataActualizare: string;
  zileRamase: number | null;
  oreRamaseEstimat?: number | null;
  loturi?: LotStocDto[];
}

export interface MiscareStocDto {
  id: number;
  stocId: number;
  tip: TipMiscare;
  cantitate: number;
  data: string;
  responsabil: string;
}

export interface AlertaDto {
  id: number;
  tip: TipAlerta;
  mesaj: string;
  data: string;
  citita: boolean;
  zileRamase: number | null;
  stocId: number | null;
  adapostId: number | null;
  adapostNume: string | null;
  resursaNume: string | null;
  misiuneId: number | null;
}

export interface MisiuneDto {
  id: number;
  status: StatusMisiune;
  blocata: boolean;
  incercariRamase: number;
  dataStart: string;
  dataFinalizare: string | null;
  cerereId: number;
  codUrmarire: string;
  descriere: string;
  adresa: string;
  latitudine: number;
  longitudine: number;
  nrPersoane: number;
  areVulnerabili: boolean;
  areRaniti: boolean;
  nivelUrgenta: NivelUrgenta;
  resurse: ResursaCerutaDto[];
  adapostId: number;
  adapostNume: string;
  adapostAdresa: string;
  voluntarId: number;
  voluntarNume: string;
  raportatPentruAltcineva?: boolean;
  raportorNume?: string | null;
  raportorContact?: string | null;
  beneficiarNume?: string | null;
  stareVerificare?: StareVerificare;
  ridicari?: RidicareMisiuneDto[];
  livrareFaraContact?: boolean;
}

export interface IncidentDto {
  id: number;
  tip: TipIncident;
  nume: string;
  descriere: string | null;
  judetCod: string;
  judetNume: string;
  poligonGeojson: string;
  inceput: string;
  sfarsit: string | null;
  stare: StareIncident;
  creatDeNume: string | null;
  numarCereri: number;
}

export interface IncidentRequest {
  tip: TipIncident;
  nume: string;
  descriere?: string;
  judetCod: string;
  poligonGeojson: string;
}

export interface ConfigurareIncidentDto {
  tip: TipIncident;
  denumire: string;
  descriere: string;
  intrebariSuplimentare: string[];
  tipuriCereri: string[];
  resurseRecomandate: string[];
  abilitatiRecomandate: Abilitate[];
  straturiHarta: TipZonaHarta[];
  pragOreZonaTacuta: number;
}

export interface ZonaHartaDto {
  id: number;
  tip: TipZonaHarta;
  nume: string;
  descriere: string | null;
  geometrieGeojson: string;
  incidentId: number;
  creataLa: string;
}

export interface ZonaHartaRequest {
  tip: TipZonaHarta;
  nume: string;
  descriere?: string;
  geometrieGeojson: string;
}

export interface ZonaTacutaDto {
  localitateId: number;
  localitate: string;
  judetCod: string;
  latitudine: number;
  longitudine: number;
  populatie: number;
  oreFaraSemnal: number;
  mesajGrivei: string;
}

export interface UtilizatorDto {
  id: number;
  nume: string;
  email: string;
  rol: Rol;
  voluntarId: number | null;
  telefon: string | null;
  judetCod: string | null;
  abilitati: Abilitate[] | null;
  disponibil: boolean | null;
  judeteCoduri?: string[];
}

export interface UtilizatorRequest {
  nume: string;
  email: string;
  parola?: string | null;
  rol: Rol;
  telefon?: string | null;
  judetCod?: string | null;
  abilitati?: Abilitate[] | null;
  judeteCoduri?: string[] | null;
}

export interface JurnalAuditDto {
  id: number;
  actiune: TipActiune;
  entitate: string;
  entitateId: number | null;
  detalii: string | null;
  data: string;
  utilizatorId: number | null;
  utilizatorNume: string | null;
}

export interface PaginaDto<T> {
  continut: T[];
  pagina: number;
  dimensiune: number;
  totalElemente: number;
  totalPagini: number;
}

export interface ActiuneOfflineRequest {
  id: string;
  tip: TipActiuneOffline;
  misiuneId: number;
  codConfirmare?: string;
  moment: string;
}

export interface RezultatActiuneOfflineDto {
  id: string;
  misiuneId: number;
  tip: TipActiuneOffline;
  succes: boolean;
  duplicat: boolean;
  mesaj: string;
  misiune: MisiuneDto | null;
}

export interface MlHealthDto {
  disponibil: boolean;
  status: string;
  modeleIncarcate: boolean;
  versiuneUrgenta: number;
}

export interface CorecturaUrgentaDto {
  id: number;
  cerereId: number;
  descriere: string;
  nivelSugerat: NivelUrgenta | null;
  nivelCorectat: NivelUrgenta;
  data: string;
  folositaLaAntrenare: boolean;
  utilizatorNume: string;
}

export interface ReantrenareRezultatDto {
  acceptat: boolean;
  versiuneActiva: number;
  f1Vechi: number;
  f1Nou: number;
  corecturiPrimite: number;
  motiv: string;
}

export interface MetriciRegresie {
  mae: number;
  rmse: number;
  r2: number;
  descriere?: string;
}

export interface MetriciMlResponse {
  disponibil: boolean;
  mesaj?: string;
  generatLa?: string;
  dateSimulate?: boolean;
  stoc?: {
    versiune: number;
    dataAntrenare: string;
    algoritm: string;
    model: MetriciRegresie;
    baseline: MetriciRegresie;
  };
  urgenta?: {
    versiune: number;
    dataAntrenare: string;
    algoritm: string;
    corecturiIncluse: number;
    model: {
      acuratete: number;
      f1Macro: number;
      f1PeClase: Record<NivelUrgenta, number>;
      etichete: NivelUrgenta[];
      matriceConfuzie: number[][];
    };
    baseline: {
      descriere: string;
      acuratete: number;
      f1Macro: number;
    };
  };
  timpRezolvare?: {
    versiune: number;
    dataAntrenare: string;
    algoritm: string;
    model: MetriciRegresie;
    baseline: MetriciRegresie;
  };
  duplicate?: {
    versiune: number;
    dataAntrenare: string;
    algoritm: string;
    model: { precizie: number; recall: number; f1: number };
    baseline: { descriere: string; precizie: number; recall: number; f1: number };
  };
}

export interface ResursaDistribuitaDto {
  resursaId: number;
  resursaNume: string;
  tipResursa: string;
  unitateMasura: string;
  /** Întreg (backend). */
  cantitateDistribuita: number;
}

export interface OcupareAdapostDto {
  id: number;
  nume: string;
  judetCod: string;
  ocupare: number;
  capacitate: number;
  gradOcupare: number;
  /** Etichetă unică de afișare (backend nou); opțională pentru compatibilitate. */
  eticheta?: string;
}

export interface RaportDto {
  judetCod: string;
  judetNume: string;
  incidentId?: number | null;
  incidentNume?: string | null;
  de: string;
  pana: string;
  cereriPrimite: number;
  cereriRezolvate: number;
  timpMediuRezolvareMinute: number | null;
  gradMediuOcupare: number;
  cereriPeNivel: Record<NivelUrgenta, number>;
  resurseDistribuite: ResursaDistribuitaDto[];
  adaposturi: OcupareAdapostDto[];
  stocuriPeJudete: Record<string, number>;
  /** Total distribuit pe tip de resursă (câmp aditiv al backendului nou). */
  resurseDistribuitePeTip?: Record<string, number>;
  totalElementeRaportate: number;
}

// ---- Etapa 4: AI-ul prin Grivei, RAG, Sfaturi oficiale, ML extins ----

export type CategorieDocument = 'PROCEDURA_ISU' | 'PLAN_LOCAL' | 'PROCEDURA_ONG' | 'NORMATIV';
export type TipSugestieFeedback = 'URGENTA' | 'ALOCARE' | 'DUPLICAT' | 'COPILOT' | 'STOC_TRANSFER';

export interface RezultatExtragereCerereDto {
  nrPersoane: number | null;
  areRaniti: boolean;
  areVulnerabili: boolean;
  nivelSugerat: NivelUrgenta | null;
  resurse: { numeResursa: string; cantitate: number }[];
  limbaDetectata: string;
  promptInjectionDetectat: boolean;
  furnizor: string;
  notaGrivei: string;
}

export interface StatusAiDto {
  llmExternActiv: boolean;
  furnizor: string;
  model: string;
  apeluriAzi: number;
  bugetZilnic: number;
}

export interface CitareCopilotDto {
  tip: string;
  cod: string;
  titlu: string;
  sectiune: string;
  sursa: string;
  scor: number;
}

export interface CopilotRaspunsDto {
  raspuns: string;
  areSurse: boolean;
  promptInjectionDetectat: boolean;
  furnizor: string;
  citari: CitareCopilotDto[];
  linkuri: { eticheta: string; ruta: string }[];
  instrumenteFolosite: string[];
}

export interface RezumatNaturalDto {
  tip: string;
  text: string;
  furnizor: string;
  generatLa: string;
}

export interface DocumentOficialDto {
  id: number;
  codDocument: string;
  titlu: string;
  sursa: string;
  categorie: CategorieDocument | string;
  versiune: string;
  activ: boolean;
  numarFragmente: number;
  incarcatDe: string;
  incarcatLa: string;
}

export interface FragmentProceduraDto {
  codDocument: string;
  titluDocument: string;
  sursa: string;
  sectiune: string;
  continut: string;
  scor: number;
}

export interface RezultatEvaluareRagDto {
  totalIntrebari: number;
  corecte: number;
  acurateteProcent: number;
  detalii: { intrebare: string; codAsteptat: string | null; codGasit: string | null; corect: boolean }[];
}

export interface RaportPostIncidentDto {
  id: number;
  incidentId: number;
  incidentNume: string;
  tipIncident: string;
  judetCod: string;
  ceAMers: string;
  ceNuAMers: string;
  ceSchimbam: string;
  autorNume: string;
  creatLa: string;
  expiraLa: string;
}

export interface LectieIncidentDto {
  incidentId: number;
  incidentNume: string;
  tipIncident: string;
  judetCod: string;
  ceNuAMers: string;
  ceSchimbam: string;
  creatLa: string;
  scor: number;
}

export interface CartonasSfatDto {
  cod: string;
  tipIncident: string;
  categorie: string;
  titlu: string;
  continut: string;
  sursaOficiala: string;
  limbaAfisata: string;
  verificatDeOm: boolean;
  verificatDe: string;
  motivContext: string | null;
}

export interface RaspunsIntrebareGriveiDto {
  gasit: boolean;
  mesaj: string;
  cartonas: CartonasSfatDto | null;
}

export interface SumarFeedbackDto {
  tipSugestie: TipSugestieFeedback | string;
  pozitive: number;
  negative: number;
  total: number;
  rataAprobareProcent: number;
}

export interface PrognozaZonaDto {
  localitateId: number;
  localitate: string;
  judetCod: string;
  latitudine: number;
  longitudine: number;
  cereriUltimele24h: number;
  cereriActive: number;
  cereriEstimate6h: number;
  voluntariDisponibiliJudet: number;
  recomandare: string;
}

export interface SugestieTransferStocDto {
  stocSursaId: number;
  adapostSursaId: number;
  adapostSursaNume: string;
  judetSursa: string;
  cantitateSursa: number;
  stocDestinatieId: number;
  adapostDestinatieId: number;
  adapostDestinatieNume: string;
  judetDestinatie: string;
  cantitateDestinatie: number;
  resursaNume: string;
  unitateMasura: string;
  cantitateSugerata: number;
  distantaKm: number;
  motiv: string;
}

// ---- Etapa 5: Voluntarii pe teren ----

export type StareInscriere = 'IN_ASTEPTARE' | 'APROBATA' | 'RESPINSA';

export interface InscriereVoluntarDto {
  id: number;
  nume: string;
  email: string;
  telefon: string;
  judetCod: string;
  judetNume: string;
  zona: string;
  disponibilitateText: string;
  motivatie: string | null;
  abilitati: Abilitate[];
  stare: StareInscriere | string;
  motivRespingere: string | null;
  decisaDe: string | null;
  creataLa: string;
  decisaLa: string | null;
  parolaTemporara?: string | null;
}

export interface InscriereVoluntarRequest {
  nume: string;
  email: string;
  telefon: string;
  judetCod: string;
  zona: string;
  disponibilitateText: string;
  motivatie?: string;
  abilitati: Abilitate[];
  consimtamantGdpr: boolean;
  website?: string;
}

export interface TuraVoluntarDto {
  id: number;
  voluntarId: number;
  dataStart: string;
  dataSfarsit: string | null;
  oreLucrate: number;
  pragOre: number;
  misiuniFinalizate: number;
  pragMisiuni: number;
  activa: boolean;
  aproapeDePrag: boolean;
  pestePrag: boolean;
}

export interface StareEfortVoluntarDto {
  voluntarId: number;
  voluntarNume: string;
  judetCod: string;
  turaActiva: boolean;
  turaId: number | null;
  oreLucrate: number;
  pragOre: number;
  misiuniFinalizate: number;
  pragMisiuni: number;
  aproapeDePrag: boolean;
  pestePrag: boolean;
  sfatPauza: string | null;
}

export interface CheckInSigurantaDto {
  id: number;
  misiuneId: number;
  zonaNume: string;
  tipZona: string;
  pornitLa: string;
  termenLimita: string;
  confirmatLa: string | null;
  stare: 'ACTIV' | 'CONFIRMAT' | 'EXPIRAT' | string;
}

export interface NotificareOutboxDto {
  id: number;
  destinatarNume: string;
  canal: 'PUSH' | 'EMAIL' | 'SMS' | string;
  titlu: string;
  mesaj: string;
  stare: 'IN_ASTEPTARE' | 'TRIMISA' | 'ESUATA' | string;
  incercari: number;
  creataLa: string;
  trimisaLa: string | null;
}

// ---- Etapa 6: Toate tipurile de situații de urgență ----

export interface FacilitateDto {
  id: number;
  tip: 'SPITAL' | 'PUNCT_DISTRIBUTIE' | 'CENTRU_TERMIC' | 'PUNCT_INCARCARE' | string;
  nume: string;
  adresa: string;
  latitudine: number;
  longitudine: number;
  judetCod: string;
  judetNume: string;
  capacitate: number;
  ocupare: number;
  program: string;
  stare: StareFacilitate;
  contact: string | null;
  rezumatSpecific: string;
  descriereHarta: string;
  paturiTotale: number | null;
  paturiLibere: number | null;
  paturiAtiTotale: number | null;
  paturiAtiLibere: number | null;
  modTermic: string | null;
  prizeDisponibile: number | null;
  generatorActiv: boolean | null;
  resurseDisponibile: string | null;
  actualizatLa: string;
}

export interface MarcajSigurantaDto {
  id: number;
  nume: string;
  localitate: string;
  judetCod: string;
  mesaj: string;
  creatLa: string;
}

export interface DisparutDto {
  id: number;
  numeComplet: string;
  varsta: number | null;
  ultimaLocatie: string;
  semnalmente: string | null;
  contactApartinator: string;
  stare: 'CAUTATA' | 'GASITA' | string;
  judetCod: string;
  raportataLa: string;
  gasitaLa: string | null;
}

export interface EvaluareCladireDto {
  id: number;
  adresa: string;
  latitudine: number;
  longitudine: number;
  judetCod: string;
  adapostId: number | null;
  adapostNume: string | null;
  stare: StareCladire;
  observatii: string;
  inginerNume: string;
  evaluataLa: string;
}

export interface VulnerabilDto {
  id: number;
  nume: string;
  adresa: string;
  telefon: string;
  nevoiSpeciale: string;
  latitudine: number;
  longitudine: number;
  judetCod: string;
  contactata: boolean;
  contactataLa: string | null;
}

export interface VehiculDto {
  id: number;
  indicativ: string;
  tipVehicul: string;
  soferNume: string;
  soferTelefon: string;
  locuriTotale: number;
  locuriOcupate: number;
  locuriLibere: number;
  accesibilDizabilitati: boolean;
  acceptaAnimale: boolean;
  disponibil: boolean;
  judetCod: string;
  actualizatLa: string;
}

export interface PotrivireEvacuareDto {
  cerereId: number;
  codUrmarire: string;
  adresa: string;
  nrPersoane: number;
  areVulnerabili: boolean;
  vehiculId: number | null;
  vehiculIndicativ: string;
  locuriLibere: number;
}

export interface AnuntOficialDto {
  id: number;
  titlu: string;
  continut: string;
  categorie: CategorieAnunt;
  limba: string;
  judetCod: string | null;
  incidentId: number | null;
  autorNume: string;
  publicatLa: string;
}

export interface NevoieVerificataDto {
  resursaId: number;
  resursaNume: string;
  unitateMasura: string;
  stocActual: number;
  tintaRecomandata: number;
  cerutActiv: number;
  procentAcoperire: number;
  statusDonatie: 'STOP_DONATII' | 'URGENT' | 'NEVOIE_MODERATA' | 'SUFICIENT' | string;
  mesajPublic: string;
}

export interface OfertaDonatieDto {
  id: number;
  donatorNume: string;
  donatorContact: string;
  resursaId: number;
  resursaNume: string;
  cantitate: number;
  judetCod: string;
  observatii: string | null;
  stare: string;
  creataLa: string;
}

export interface PromisiuneDonatieDto {
  id: number;
  donatorNume: string;
  donatorContact: string;
  adapostId: number;
  adapostNume: string;
  resursaId: number;
  resursaNume: string;
  cantitate: number;
  intervalStart: string;
  intervalSfarsit: string;
  stare: string;
  creataLa: string;
}

export interface PagubaRefacereDto {
  id: number;
  incidentId: number;
  incidentNume: string;
  judetCod: string;
  locatie: string;
  categorie: string;
  severitate: string;
  descriere: string;
  nevoieTermenLung: string;
  estimareCostRon: number | null;
  stare: string;
  raportatDe: string;
  creatLa: string;
}

export interface LocalitateScurtDto {
  id: number;
  nume: string;
  judetCod: string;
  latitudine: number;
  longitudine: number;
}

export interface Acoperire3WDto {
  id: number;
  organizatieId: number;
  organizatieNume: string;
  organizatieTip: string;
  localitateId: number;
  localitateNume: string;
  judetCod: string;
  latitudine: number;
  longitudine: number;
  resursaId: number;
  resursaNume: string;
  dataStart: string;
  dataSfarsit: string;
  detalii: string | null;
}

export interface Avertizare3WDto {
  tip: 'SUPRAPUNERE' | 'NEACOPERIT' | string;
  mesaj: string;
  judetCod: string;
  localitateNume: string;
}

export interface CererePartenerDto {
  cerereId: number;
  codUrmarire: string;
  tipCerere: TipCerere;
  nivelUrgenta: NivelUrgenta;
  nrPersoane: number;
  judetCod: string;
  zonaAproximativa: string;
  latitudine: number;
  longitudine: number;
  revendicata: boolean;
  revendicataDeMine: boolean;
  revendicareId: number | null;
  revendicataDeOrganizatie: string | null;
  expiraLa: string | null;
  adresaExacta: string | null;
  contactRaportor: string | null;
  descriere: string;
}

export interface RevendicareDto {
  id: number;
  cerereId: number;
  codUrmarire: string;
  judetCod: string;
  organizatieId: number;
  organizatieNume: string;
  utilizatorNume: string;
  stare: StareRevendicare;
  revendicataLa: string;
  expiraLa: string;
  motivAnulare: string | null;
}

export interface AvertizareMeteoDto {
  id: number;
  judetCod: string;
  judetNume: string;
  codCuloare: 'GALBEN' | 'PORTOCALIU' | 'ROSU' | string;
  fenomen: string;
  mesaj: string;
  sursa: string;
  recomandareStoc: string;
  valabilaDe: string;
  valabilaPana: string;
  preluataLa: string;
}
