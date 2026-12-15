import api from './client';
import type {
  ActiuneOfflineRequest,
  AdapostDto,
  AdapostRequest,
  AlertaDto,
  CaptchaDto,
  CerereCoadaDto,
  CerereCreataDto,
  CerereRequest,
  CorecturaUrgentaDto,
  GrupDuplicatDto,
  JudetDto,
  JurnalAuditDto,
  LoginDto,
  MetriciMlResponse,
  MiscareStocDto,
  MisiuneDto,
  MlHealthDto,
  NivelUrgenta,
  PaginaDto,
  PropunereAlocareDto,
  RaportDto,
  ReantrenareRezultatDto,
  ResursaDto,
  RezultatActiuneOfflineDto,
  StatusCerere,
  StatusCerereDto,
  StocDto,
  TipActiune,
  TipMiscare,
  UtilizatorDto,
  UtilizatorRequest,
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

export const propuneAlocare = (cerereId: number) =>
  api.post<PropunereAlocareDto>(`/cereri/${cerereId}/alocare`).then((r) => r.data);

export const confirmaAlocare = (cerereId: number, adapostId: number, voluntarId: number) =>
  api.put<MisiuneDto>(`/cereri/${cerereId}/alocare`, { adapostId, voluntarId }).then((r) => r.data);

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

export const inregistreazaMiscareStoc = (stocId: number, tip: TipMiscare, cantitate: number) =>
  api.post<MiscareStocDto>(`/stocuri/${stocId}/miscari`, { tip, cantitate }).then((r) => r.data);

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

// ---- Rapoarte ----

export const getRaport = (params: { judet?: string; de?: string; pana?: string }) => {
  const query: Record<string, string> = {};
  if (params.judet) query.judet = params.judet;
  if (params.de) query.de = params.de;
  if (params.pana) query.pana = params.pana;
  return api.get<RaportDto>('/rapoarte', { params: query }).then((r) => r.data);
};

export const descarcaRaportCsv = async (params: { judet?: string; de?: string; pana?: string }) => {
  const query: Record<string, string> = {};
  if (params.judet) query.judet = params.judet;
  if (params.de) query.de = params.de;
  if (params.pana) query.pana = params.pana;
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
