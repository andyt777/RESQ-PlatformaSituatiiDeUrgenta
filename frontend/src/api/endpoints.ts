import api from './client';
import type {
  ActiuneOfflineRequest,
  AdapostDto,
  AdapostRequest,
  AlertaDto,
  CaptchaDto,
  CartonasSfatDto,
  CategorieDocument,
  CautareRapidaDto,
  CerereCoadaDto,
  CerereCreataDto,
  CerereRequest,
  CheckInSigurantaDto,
  ConfigurareIncidentDto,
  CopilotRaspunsDto,
  CorecturaUrgentaDto,
  DocumentOficialDto,
  FragmentProceduraDto,
  GrupDuplicatDto,
  IncidentDto,
  IncidentRequest,
  InscriereVoluntarDto,
  InscriereVoluntarRequest,
  JudetDto,
  JurnalAuditDto,
  LectieIncidentDto,
  LoginDto,
  MetriciMlResponse,
  MiscareStocDto,
  MisiuneDto,
  MlHealthDto,
  NivelUrgenta,
  NotificareOutboxDto,
  NotitaDto,
  PaginaDto,
  PredareTuraDto,
  PrognozaZonaDto,
  PropunereAlocareDto,
  RaportDto,
  RaportPostIncidentDto,
  RaspunsIntrebareGriveiDto,
  ReantrenareRezultatDto,
  ResursaDto,
  RezultatActiuneOfflineDto,
  RezultatEvaluareRagDto,
  RezultatExtragereCerereDto,
  RezumatNaturalDto,
  StareEfortVoluntarDto,
  StareIncident,
  StareInscriere,
  StareVerificare,
  StatusAiDto,
  StatusCerere,
  StatusCerereDto,
  StocDto,
  SugestieTransferStocDto,
  SumarFeedbackDto,
  TipActiune,
  TipIncident,
  TipMiscare,
  TipSugestieFeedback,
  TuraVoluntarDto,
  UtilizatorDto,
  UtilizatorRequest,
  ZonaHartaDto,
  ZonaHartaRequest,
  ZonaTacutaDto,
} from '../types/api';

// ---- Public & Autentificare ----

export const loginApi = (email: string, parola: string) =>
  api.post<LoginDto>('/auth/login', { email, parola }).then((r) => r.data);

/** Invalidează pe server toate tokenurile utilizatorului (best effort; apelantul ignoră erorile). */
export const logoutApi = () =>
  api.post<void>('/auth/logout', undefined, { timeout: 5000 }).then(() => undefined);

export const getCaptcha = () =>
  api.get<CaptchaDto>('/captcha').then((r) => r.data);

export const getJudete = () =>
  api.get<JudetDto[]>('/judete').then((r) => r.data);

export const getResurse = () =>
  api.get<ResursaDto[]>('/resurse').then((r) => r.data);

export const creeazaCerere = (cerere: CerereRequest, idempotencyKey?: string) =>
  api
    .post<CerereCreataDto>('/cereri', cerere, {
      headers: idempotencyKey ? { 'Idempotency-Key': idempotencyKey } : undefined,
    })
    .then((r) => r.data);

export const urmaresteCerere = (cod: string) =>
  api.get<StatusCerereDto>(`/cereri/${encodeURIComponent(cod.trim().toUpperCase())}`).then((r) => r.data);

// ---- Coordonator: Coadă, Alocare, Duplicate ----

export const getCoadaCereri = (
  params?: {
    judet?: string;
    nivel?: NivelUrgenta | '';
    status?: StatusCerere | '';
  },
  semnal?: AbortSignal,
) => {
  const query: Record<string, string> = {};
  if (params?.judet) query.judet = params.judet;
  if (params?.nivel) query.nivel = params.nivel;
  if (params?.status) query.status = params.status;
  return api.get<CerereCoadaDto[]>('/cereri/coada', { params: query, signal: semnal }).then((r) => r.data);
};

export const schimbaNivelCerere = (id: number, nivelUrgenta: NivelUrgenta) =>
  api.put<CerereCoadaDto>(`/cereri/${id}/nivel`, { nivelUrgenta }).then((r) => r.data);

export const actualizeazaVerificareCerere = (id: number, stareVerificare: StareVerificare) =>
  api.put<CerereCoadaDto>(`/cereri/${id}/verificare`, { stareVerificare }).then((r) => r.data);

export const getHartaCereri = (
  params?: {
    judet?: string;
    status?: StatusCerere | '';
    nivel?: NivelUrgenta | '';
    stareVerificare?: StareVerificare | '';
    resursaId?: number | '';
    incidentId?: number | '';
    de?: string;
    pana?: string;
  },
  semnal?: AbortSignal,
) => {
  const query: Record<string, string | number> = {};
  if (params?.judet) query.judet = params.judet;
  if (params?.status) query.status = params.status;
  if (params?.nivel) query.nivel = params.nivel;
  if (params?.stareVerificare) query.stareVerificare = params.stareVerificare;
  if (params?.resursaId !== '' && params?.resursaId !== undefined) query.resursaId = params.resursaId;
  if (params?.incidentId !== '' && params?.incidentId !== undefined) query.incidentId = params.incidentId;
  if (params?.de) query.de = params.de;
  if (params?.pana) query.pana = params.pana;
  return api.get<CerereCoadaDto[]>('/cereri/harta', { params: query, signal: semnal }).then((r) => r.data);
};

// ---- Incidente, zone de hartă & Zone tăcute (Etapa 2) ----

export const getConfigurariIncidente = () =>
  api.get<ConfigurareIncidentDto[]>('/incidente/configurari').then((r) => r.data);

export const getIncidente = (params?: { stare?: StareIncident | ''; judet?: string }) => {
  const query: Record<string, string> = {};
  if (params?.stare) query.stare = params.stare;
  if (params?.judet) query.judet = params.judet;
  return api.get<IncidentDto[]>('/incidente', { params: query }).then((r) => r.data);
};

export const creeazaIncident = (req: IncidentRequest) =>
  api.post<IncidentDto>('/incidente', req).then((r) => r.data);

export const inchideIncident = (id: number) =>
  api.put<IncidentDto>(`/incidente/${id}/inchidere`).then((r) => r.data);

export const ataseazaCerereLaIncident = (incidentId: number, cerereId: number) =>
  api.put<void>(`/incidente/${incidentId}/cereri/${cerereId}`).then(() => undefined);

export const detaseazaCerereDeLaIncident = (incidentId: number, cerereId: number) =>
  api.delete<void>(`/incidente/${incidentId}/cereri/${cerereId}`).then(() => undefined);

export const getZoneIncident = (incidentId: number) =>
  api.get<ZonaHartaDto[]>(`/incidente/${incidentId}/zone`).then((r) => r.data);

export const adaugaZonaIncident = (incidentId: number, req: ZonaHartaRequest) =>
  api.post<ZonaHartaDto>(`/incidente/${incidentId}/zone`, req).then((r) => r.data);

export const stergeZonaIncident = (zonaId: number) =>
  api.delete<void>(`/incidente/zone/${zonaId}`).then(() => undefined);

export const getZoneTacute = (incidentId: number, ore?: number) =>
  api.get<ZonaTacutaDto[]>(`/incidente/${incidentId}/zone-tacute`, { params: ore ? { ore } : {} }).then((r) => r.data);

export const propuneAlocare = (cerereId: number) =>
  api.post<PropunereAlocareDto>(`/cereri/${cerereId}/alocare`).then((r) => r.data);

export const confirmaAlocare = (
  cerereId: number,
  adapostId: number,
  voluntarId: number,
  adapostSecundarId?: number | null,
  optiuni?: { forteazaPestePrag?: boolean; motivFortare?: string; livrareFaraContact?: boolean },
) =>
  api
    .put<MisiuneDto>(`/cereri/${cerereId}/alocare`, {
      adapostId,
      voluntarId,
      adapostSecundarId: adapostSecundarId ?? null,
      forteazaPestePrag: optiuni?.forteazaPestePrag ?? false,
      motivFortare: optiuni?.motivFortare || null,
      livrareFaraContact: optiuni?.livrareFaraContact ?? null,
    })
    .then((r) => r.data);

export const getGrupuriDuplicate = () =>
  api.get<GrupDuplicatDto[]>('/cereri/duplicate').then((r) => r.data);

export const rezolvaGrupDuplicat = (
  grupId: number,
  decizie: { cerereReprezentativaId?: number; respinge?: boolean },
) => api.put<void>(`/cereri/duplicate/${grupId}`, decizie).then((r) => r.data);

// ---- Adăposturi & Stocuri ----

export const getAdaposturi = (judet?: string, semnal?: AbortSignal) =>
  api.get<AdapostDto[]>('/adaposturi', { params: judet ? { judet } : {}, signal: semnal }).then((r) => r.data);

export const getAdapost = (id: number) =>
  api.get<AdapostDto>(`/adaposturi/${id}`).then((r) => r.data);

export const creeazaAdapost = (req: AdapostRequest) =>
  api.post<AdapostDto>('/adaposturi', req).then((r) => r.data);

export const editeazaAdapost = (id: number, req: AdapostRequest) =>
  api.put<AdapostDto>(`/adaposturi/${id}`, req).then((r) => r.data);

export const getStocuriAdapost = (adapostId: number, semnal?: AbortSignal) =>
  api.get<StocDto[]>(`/adaposturi/${adapostId}/stocuri`, { signal: semnal }).then((r) => r.data);

export const getMiscariStoc = (stocId: number) =>
  api.get<MiscareStocDto[]>(`/stocuri/${stocId}/miscari`).then((r) => r.data);

export const inregistreazaMiscareStoc = (
  stocId: number,
  tip: TipMiscare,
  cantitate: number,
  dataExpirare?: string,
) =>
  api
    .post<MiscareStocDto>(`/stocuri/${stocId}/miscari`, {
      tip,
      cantitate,
      dataExpirare: dataExpirare || undefined,
    })
    .then((r) => r.data);

// ---- Notițe, Predarea turei & Căutare rapidă (Etapa 3) ----

export const getNotiteCerere = (cerereId: number) =>
  api.get<NotitaDto[]>(`/cereri/${cerereId}/notite`).then((r) => r.data);

export const adaugaNotitaCerere = (cerereId: number, mesaj: string) =>
  api.post<NotitaDto>(`/cereri/${cerereId}/notite`, { mesaj }).then((r) => r.data);

export const getNotiteMisiune = (misiuneId: number) =>
  api.get<NotitaDto[]>(`/misiuni/${misiuneId}/notite`).then((r) => r.data);

export const adaugaNotitaMisiune = (misiuneId: number, mesaj: string) =>
  api.post<NotitaDto>(`/misiuni/${misiuneId}/notite`, { mesaj }).then((r) => r.data);

export const getPredareTura = (ore = 8) =>
  api.get<PredareTuraDto>('/predare-tura', { params: { ore } }).then((r) => r.data);

export const cautaRapid = (q: string) =>
  api.get<CautareRapidaDto>('/cautare', { params: { q } }).then((r) => r.data);

// ---- Alerte ----

export const getAlerte = (semnal?: AbortSignal) =>
  api.get<AlertaDto[]>('/alerte', { signal: semnal }).then((r) => r.data);

export const marcheazaAlertaCitita = (id: number) =>
  api.put<AlertaDto>(`/alerte/${id}/citita`).then((r) => r.data);

// ---- Voluntari & Misiuni ----

export const getVoluntari = (params?: { judet?: string; disponibil?: boolean }) =>
  api.get<UtilizatorDto[]>('/voluntari', { params }).then((r) => r.data);

export const getProfilVoluntar = () =>
  api.get<UtilizatorDto>('/voluntari/profil').then((r) => r.data);

export const getMisiunileMele = () =>
  api.get<MisiuneDto[]>('/voluntari/misiuni').then((r) => r.data);

export const schimbaDisponibilitate = (disponibil: boolean) =>
  api.put<UtilizatorDto>('/voluntari/disponibilitate', { disponibil }).then((r) => r.data);

export const pornesteMisiune = (id: number) =>
  api.put<MisiuneDto>(`/misiuni/${id}/pornire`).then((r) => r.data);

export const finalizeazaMisiune = (id: number, codConfirmare: string) =>
  api.put<MisiuneDto>(`/misiuni/${id}/finalizare`, { codConfirmare }).then((r) => r.data);

export const sincronizeazaOffline = (actiuni: ActiuneOfflineRequest[]) =>
  api.post<RezultatActiuneOfflineDto[]>('/voluntari/sincronizare', { actiuni }).then((r) => r.data);

export const deblocheazaMisiune = (id: number) =>
  api.put<MisiuneDto>(`/misiuni/${id}/deblocare`).then((r) => r.data);

export const finalizeazaManualMisiune = (id: number, motiv: string) =>
  api.put<MisiuneDto>(`/misiuni/${id}/finalizare-manuala`, { motiv }).then((r) => r.data);

// ---- Admin ----

export const getUtilizatoriAdmin = () =>
  api.get<UtilizatorDto[]>('/admin/utilizatori').then((r) => r.data);

export const creeazaUtilizatorAdmin = (req: UtilizatorRequest) =>
  api.post<UtilizatorDto>('/admin/utilizatori', req).then((r) => r.data);

export const editeazaUtilizatorAdmin = (id: number, req: UtilizatorRequest) =>
  api.put<UtilizatorDto>(`/admin/utilizatori/${id}`, req).then((r) => r.data);

export const getJudeteAdmin = () =>
  api.get<JudetDto[]>('/admin/judete').then((r) => r.data);

export const creeazaJudetAdmin = (cod: string, nume: string) =>
  api.post<JudetDto>('/admin/judete', { cod, nume }).then((r) => r.data);

export const editeazaJudetAdmin = (id: number, cod: string, nume: string) =>
  api.put<JudetDto>(`/admin/judete/${id}`, { cod, nume }).then((r) => r.data);

export const getAuditAdmin = (params: {
  utilizator?: number | '';
  actiune?: TipActiune | '';
  de?: string;
  pana?: string;
  pagina?: number;
  dimensiune?: number;
}) => {
  const query: Record<string, string | number> = {};
  if (params.utilizator !== '' && params.utilizator !== undefined) query.utilizator = params.utilizator;
  if (params.actiune) query.actiune = params.actiune;
  if (params.de) query.de = params.de;
  if (params.pana) query.pana = params.pana;
  if (params.pagina !== undefined) query.pagina = params.pagina;
  if (params.dimensiune !== undefined) query.dimensiune = params.dimensiune;
  return api.get<PaginaDto<JurnalAuditDto>>('/admin/audit', { params: query }).then((r) => r.data);
};

// ---- Machine Learning ----

export const getMlHealth = () =>
  api.get<MlHealthDto>('/ml/health').then((r) => r.data);

export const getMlMetrici = () =>
  api.get<MetriciMlResponse>('/ml/metrici').then((r) => r.data);

export const getMlCorecturi = (nefolosite = true) =>
  api.get<CorecturaUrgentaDto[]>('/ml/corecturi', { params: { nefolosite } }).then((r) => r.data);

export const reantreneazaUrgentaApi = () =>
  api.post<ReantrenareRezultatDto>('/ml/reantrenare/urgenta').then((r) => r.data);

// ---- Etapa 4: AI prin Grivei, RAG, Sfaturi oficiale, ML extins ----

export const extrageCerereDinText = (text: string) =>
  api.post<RezultatExtragereCerereDto>('/ai/extrage-cerere', { text }).then((r) => r.data);

export const getStatusAi = () =>
  api.get<StatusAiDto>('/ai/status').then((r) => r.data);

export const intreabaCopilot = (intrebare: string) =>
  api.post<CopilotRaspunsDto>('/ai/copilot', { intrebare }).then((r) => r.data);

export const getRezumatTuraAi = (ore = 8) =>
  api.get<RezumatNaturalDto>('/ai/rezumat-tura', { params: { ore } }).then((r) => r.data);

export const getRezumatIncidentAi = (incidentId: number) =>
  api.get<RezumatNaturalDto>(`/ai/rezumat-incident/${incidentId}`).then((r) => r.data);

export const getExplicatieCerereAi = (cerereId: number) =>
  api.get<RezumatNaturalDto>(`/ai/explica-cerere/${cerereId}`).then((r) => r.data);

export const getDocumenteRag = () =>
  api.get<DocumentOficialDto[]>('/rag/documente').then((r) => r.data);

export const cautaProceduriRag = (q: string) =>
  api.get<FragmentProceduraDto[]>('/rag/cauta', { params: { q } }).then((r) => r.data);

export const evalueazaRag = () =>
  api.get<RezultatEvaluareRagDto>('/rag/evaluare').then((r) => r.data);

export const incarcaDocumentRag = (req: {
  codDocument: string;
  titlu: string;
  sursa: string;
  categorie: CategorieDocument;
  versiune?: string;
  continut: string;
}) => api.post<DocumentOficialDto>('/rag/documente', req).then((r) => r.data);

export const dezactiveazaDocumentRag = (id: number) =>
  api.delete<void>(`/rag/documente/${id}`).then(() => undefined);

export const getRapoartePostIncident = () =>
  api.get<RaportPostIncidentDto[]>('/rapoarte-post-incident').then((r) => r.data);

export const salveazaRaportPostIncident = (
  incidentId: number,
  req: { ceAMers: string; ceNuAMers: string; ceSchimbam: string },
) => api.post<RaportPostIncidentDto>(`/rapoarte-post-incident/${incidentId}`, req).then((r) => r.data);

export const getLectiiPentruTip = (tip: TipIncident) =>
  api.get<LectieIncidentDto[]>('/rapoarte-post-incident/lectii', { params: { tip } }).then((r) => r.data);

export const getSfaturiGrivei = (tip?: string, limba = 'RO') =>
  api.get<CartonasSfatDto[]>('/grivei/sfaturi', { params: { tip: tip || undefined, limba } }).then((r) => r.data);

export const getSfaturiContextGrivei = (req: {
  descriere?: string;
  latitudine?: number;
  longitudine?: number;
  esteNoapte?: boolean;
  limba?: string;
}) => api.post<CartonasSfatDto[]>('/grivei/context', req).then((r) => r.data);

export const intreabaPeGrivei = (intrebare: string, limba = 'RO') =>
  api.post<RaspunsIntrebareGriveiDto>('/grivei/intreaba', { intrebare, limba }).then((r) => r.data);

export const getRucsacGrivei = (limba = 'RO') =>
  api.get<CartonasSfatDto[]>('/grivei/rucsac', { params: { limba } }).then((r) => r.data);

export const getSfaturiVoluntarMisiune = (misiuneId: number, limba = 'RO') =>
  api.get<CartonasSfatDto[]>(`/grivei/voluntar/misiune/${misiuneId}`, { params: { limba } }).then((r) => r.data);

export const trimiteFeedbackAi = (
  tipSugestie: TipSugestieFeedback,
  util: boolean,
  entitateId?: number,
  comentariu?: string,
) =>
  api.post('/ml/feedback', { tipSugestie, entitateId: entitateId ?? null, util, comentariu }).then((r) => r.data);

export const getSumarFeedbackAi = () =>
  api.get<SumarFeedbackDto[]>('/ml/feedback/sumar').then((r) => r.data);

export const getPrognozaZone = (judet?: string) =>
  api.get<PrognozaZonaDto[]>('/ml/prognoza-zone', { params: judet ? { judet } : {} }).then((r) => r.data);

export const getSugestiiTransferStoc = (judet?: string) =>
  api.get<SugestieTransferStocDto[]>('/ml/sugestii-transfer-stoc', { params: judet ? { judet } : {} }).then((r) => r.data);

export const executaTransferStoc = (stocSursaId: number, stocDestinatieId: number, cantitate: number) =>
  api.post<void>('/ml/transfer-stoc', { stocSursaId, stocDestinatieId, cantitate }).then(() => undefined);

// ---- Etapa 5: Înscrieri voluntari, ture/efort, check-in siguranță, notificări ----

export const trimiteInscriereVoluntar = (req: InscriereVoluntarRequest) =>
  api.post<InscriereVoluntarDto>('/inscrieri-voluntari', req).then((r) => r.data);

export const getInscrieriVoluntari = (stare?: StareInscriere) =>
  api.get<InscriereVoluntarDto[]>('/inscrieri-voluntari', { params: stare ? { stare } : {} }).then((r) => r.data);

export const aprobaInscriereVoluntar = (id: number) =>
  api.put<InscriereVoluntarDto>(`/inscrieri-voluntari/${id}/aproba`).then((r) => r.data);

export const respingeInscriereVoluntar = (id: number, motiv: string) =>
  api.put<InscriereVoluntarDto>(`/inscrieri-voluntari/${id}/respinge`, { motiv }).then((r) => r.data);

export const pornesteTuraVoluntar = (pragOre?: number, pragMisiuni?: number) =>
  api.post<TuraVoluntarDto>('/voluntari/ture/pornire', { pragOre, pragMisiuni }).then((r) => r.data);

export const inchideTuraVoluntar = () =>
  api.put<TuraVoluntarDto>('/voluntari/ture/inchidere').then((r) => r.data);

export const getTuraCurentaVoluntar = () =>
  api.get<StareEfortVoluntarDto>('/voluntari/ture/curenta').then((r) => r.data);

export const getEfortVoluntari = () =>
  api.get<StareEfortVoluntarDto[]>('/voluntari/efort').then((r) => r.data);

export const verificaLocatieCheckIn = (
  misiuneId: number,
  latitudine: number,
  longitudine: number,
  consimtamantLocatie: boolean,
) =>
  api
    .post<{ inZonaRisc: boolean; checkIn: CheckInSigurantaDto | null }>('/voluntari/checkin/verifica-locatie', {
      misiuneId,
      latitudine,
      longitudine,
      consimtamantLocatie,
    })
    .then((r) => r.data);

export const confirmaCheckInSiguranta = (id: number) =>
  api.post<CheckInSigurantaDto>(`/voluntari/checkin/${id}/confirma`).then((r) => r.data);

export const getCheckInuriActive = () =>
  api.get<CheckInSigurantaDto[]>('/voluntari/checkin/active').then((r) => r.data);

export const aboneazaWebPush = (endpoint: string, p256dh: string, auth: string) =>
  api.post('/notificari/push/abonament', { endpoint, p256dh, auth }).then((r) => r.data);

export const getStarePush = () =>
  api.get<{ abonat: boolean }>('/notificari/push/stare').then((r) => r.data);

export const getNotificarileMele = () =>
  api.get<NotificareOutboxDto[]>('/notificari/mele').then((r) => r.data);

// ---- Rapoarte ----

export const getRaport = (params: { judet?: string; de?: string; pana?: string; incidentId?: number | '' }) => {
  const query: Record<string, string | number> = {};
  if (params.judet) query.judet = params.judet;
  if (params.de) query.de = params.de;
  if (params.pana) query.pana = params.pana;
  if (params.incidentId !== '' && params.incidentId !== undefined) query.incidentId = params.incidentId;
  return api.get<RaportDto>('/rapoarte', { params: query }).then((r) => r.data);
};

export const descarcaRaportCsv = async (params: {
  judet?: string;
  de?: string;
  pana?: string;
  incidentId?: number | '';
}) => {
  const query: Record<string, string | number> = {};
  if (params.judet) query.judet = params.judet;
  if (params.de) query.de = params.de;
  if (params.pana) query.pana = params.pana;
  if (params.incidentId !== '' && params.incidentId !== undefined) query.incidentId = params.incidentId;
  const response = await api.get<Blob>('/rapoarte/csv', {
    params: query,
    responseType: 'blob',
  });
  const dispozitie = String(response.headers['content-disposition'] || '');
  const match = /filename="?([^"]+)"?/i.exec(dispozitie);
  const numeFisier = match?.[1] ?? `raport-resq-${params.judet || 'toate'}.csv`;
  const url = window.URL.createObjectURL(response.data);
  const link = document.createElement('a');
  link.href = url;
  link.download = numeFisier;
  document.body.appendChild(link);
  link.click();
  link.remove();
  window.URL.revokeObjectURL(url);
};
