import axios from 'axios';
import { extrageMesajEroare } from '../api/client';
import type { ActiuneOfflineRequest, RezultatActiuneOfflineDto } from '../types/api';
import {
  actualizeazaMisiuniInCache,
  adaugaRezultateSync,
  citesteCoadaOffline,
  stergeActiuniOffline,
  type ActiuneInCoada,
  type RezultatSincronizareLocal,
} from './db';

/** Backendul acceptă cel mult 100 de acțiuni per cerere; trimitem loturi mai mici. */
export const DIMENSIUNE_LOT = 50;

export type TrimiteActiuni = (actiuni: ActiuneOfflineRequest[]) => Promise<RezultatActiuneOfflineDto[]>;

/**
 * - `retea`: fără conexiune; păstrăm coada și reîncercăm la reconectare.
 * - `neautorizat`: 401 sau sesiune expirată; păstrăm coada până la reautentificare.
 * - `tranzitorie`: 5xx/408/429 sau răspuns invalid; păstrăm coada și reîncercăm mai târziu.
 * - `nereincercabila`: alt 4xx; cererea nu va reuși niciodată așa cum este.
 */
export type TipEroareSincronizare = 'retea' | 'neautorizat' | 'tranzitorie' | 'nereincercabila';

export interface RaportSincronizare {
  /** Rezultatele primite în această rulare, în ordinea cozii. */
  rezultate: RezultatSincronizareLocal[];
  /** Motivul pentru care sincronizarea s-a oprit înainte de golirea cozii (dacă e cazul). */
  oprit?: TipEroareSincronizare;
  eroare?: unknown;
}

export function clasificaEroare(err: unknown): TipEroareSincronizare {
  if (axios.isAxiosError(err)) {
    const status = err.response?.status;
    if (status === undefined) return 'retea';
    if (status === 401) return 'neautorizat';
    if (status === 408 || status === 425 || status === 429 || status >= 500) return 'tranzitorie';
    if (status >= 400) return 'nereincercabila';
    return 'tranzitorie';
  }
  return 'tranzitorie';
}

function catreCerere(a: ActiuneInCoada): ActiuneOfflineRequest {
  return {
    id: a.id,
    tip: a.tip,
    misiuneId: a.misiuneId,
    ...(a.codConfirmare !== undefined ? { codConfirmare: a.codConfirmare } : {}),
    moment: a.moment,
  };
}

function esteRaspunsValid(raspuns: unknown): raspuns is RezultatActiuneOfflineDto[] {
  return (
    Array.isArray(raspuns) &&
    raspuns.every(
      (r) =>
        typeof r === 'object' &&
        r !== null &&
        typeof (r as RezultatActiuneOfflineDto).id === 'string' &&
        typeof (r as RezultatActiuneOfflineDto).succes === 'boolean',
    )
  );
}

const PREFIX_CONFLICT_TEMPORAR = 'conflict temporar';

/** Rezultat `succes=false` reîncercabil (contract backend): acțiunea rămâne în coadă. */
export function esteConflictTemporar(r: RezultatActiuneOfflineDto): boolean {
  return !r.succes && typeof r.mesaj === 'string' && r.mesaj.trim().toLowerCase().startsWith(PREFIX_CONFLICT_TEMPORAR);
}

/** Lotul a fost procesat, dar cel puțin o acțiune a primit un conflict temporar. */
class ConflictTemporarError extends Error {
  constructor(
    readonly rezultate: RezultatSincronizareLocal[],
    mesaj: string,
  ) {
    super(mesaj || 'Conflict temporar. Acțiunea se retrimite automat.');
    this.name = 'ConflictTemporarError';
  }
}

class RaspunsInvalidError extends Error {
  constructor() {
    super('Răspuns neașteptat de la server la sincronizare.');
    this.name = 'RaspunsInvalidError';
  }
}

/**
 * Trimite coada locală la `POST /voluntari/sincronizare`, în ordine, cu garanții:
 * - o singură rulare activă per utilizator (garda se setează sincron, înainte de orice await);
 * - o cerere nouă venită în timpul unei rulări declanșează încă o tură în aceeași rulare;
 * - o acțiune se șterge din coadă doar după ce serverul a dat un rezultat pentru ea
 *   (sau după ce serverul a respins-o definitiv, cu o eroare nereîncercabilă).
 */
export class SincronizatorOffline {
  private inCurs: Promise<RaportSincronizare> | null = null;
  private reluare = false;

  constructor(
    private readonly utilizatorId: number,
    private readonly trimite: TrimiteActiuni,
    private readonly poateTrimite: () => boolean = () => true,
  ) {}

  get ruleaza(): boolean {
    return this.inCurs !== null;
  }

  sincronizeaza(): Promise<RaportSincronizare> {
    if (this.inCurs) {
      this.reluare = true;
      return this.inCurs;
    }
    const rulare = (async (): Promise<RaportSincronizare> => {
      const raport: RaportSincronizare = { rezultate: [] };
      try {
        do {
          this.reluare = false;
          const tura = await this.oTura();
          raport.rezultate.push(...tura.rezultate);
          if (tura.oprit) {
            raport.oprit = tura.oprit;
            raport.eroare = tura.eroare;
            break;
          }
        } while (this.reluare);
      } finally {
        // Rulează sincron după ultima verificare a lui `reluare`, deci nu rămâne o fereastră
        // în care un apel nou să primească o promisiune deja terminată.
        this.inCurs = null;
        this.reluare = false;
      }
      return raport;
    })();
    this.inCurs = rulare;
    return rulare;
  }

  private async oTura(): Promise<RaportSincronizare> {
    const rezultate: RezultatSincronizareLocal[] = [];
    if (!this.poateTrimite()) {
      return { rezultate, oprit: 'neautorizat' };
    }
    const coada = await citesteCoadaOffline(this.utilizatorId);
    for (let i = 0; i < coada.length; i += DIMENSIUNE_LOT) {
      const lot = coada.slice(i, i + DIMENSIUNE_LOT);
      try {
        rezultate.push(...(await this.trimiteLot(lot)));
      } catch (err) {
        if (err instanceof ConflictTemporarError) {
          // Oprim tura ca acțiunile următoare să nu treacă înaintea celei aflate în conflict.
          rezultate.push(...err.rezultate);
          return { rezultate, oprit: 'tranzitorie', eroare: err };
        }
        const tip = err instanceof RaspunsInvalidError ? 'tranzitorie' : clasificaEroare(err);
        if (tip !== 'nereincercabila') {
          return { rezultate, oprit: tip, eroare: err };
        }
        // Lotul întreg a fost respins (ex. 400 de validare). Izolăm acțiunea problematică
        // trimițându-le pe rând, ca o singură acțiune invalidă să nu blocheze coada pentru totdeauna.
        const individuale = await this.trimiteIndividual(lot, err);
        rezultate.push(...individuale.rezultate);
        if (individuale.oprit) {
          return { rezultate, oprit: individuale.oprit, eroare: individuale.eroare };
        }
      }
    }
    return { rezultate };
  }

  private async trimiteIndividual(lot: ActiuneInCoada[], eroareLot: unknown): Promise<RaportSincronizare> {
    const rezultate: RezultatSincronizareLocal[] = [];
    for (const actiune of lot) {
      let eroare: unknown = eroareLot;
      if (lot.length > 1) {
        try {
          rezultate.push(...(await this.trimiteLot([actiune])));
          continue;
        } catch (err) {
          if (err instanceof ConflictTemporarError) {
            rezultate.push(...err.rezultate);
            return { rezultate, oprit: 'tranzitorie', eroare: err };
          }
          eroare = err;
          const tip = err instanceof RaspunsInvalidError ? 'tranzitorie' : clasificaEroare(err);
          if (tip !== 'nereincercabila') {
            return { rezultate, oprit: tip, eroare: err };
          }
        }
      }
      rezultate.push(await this.respingeLocal(actiune, eroare));
    }
    return { rezultate };
  }

  private async trimiteLot(lot: ActiuneInCoada[]): Promise<RezultatSincronizareLocal[]> {
    const raspuns: unknown = await this.trimite(lot.map(catreCerere));
    if (!esteRaspunsValid(raspuns)) {
      throw new RaspunsInvalidError();
    }
    const dinLot = new Set(lot.map((a) => a.id));
    const primitLa = new Date().toISOString();
    const dinLotRaspuns = raspuns.filter((r) => dinLot.has(r.id));
    // Un conflict temporar (ex. altă tranzacție pe aceeași misiune) nu e un rezultat final:
    // acțiunea rămâne în coadă și se retrimite mai târziu.
    const temporare = dinLotRaspuns.filter(esteConflictTemporar);
    const rezultate: RezultatSincronizareLocal[] = dinLotRaspuns
      .filter((r) => !esteConflictTemporar(r))
      .map((r) => ({ ...r, primitLa }));

    // Ordinea scrierilor: întâi rezultatele și cache-ul, abia apoi ștergerea din coadă.
    // Dacă pagina se închide între pași, acțiunea se retrimite, iar backendul o recunoaște după id.
    await adaugaRezultateSync(this.utilizatorId, rezultate);
    const misiuniActualizate = rezultate.flatMap((r) => (r.misiune ? [r.misiune] : []));
    await actualizeazaMisiuniInCache(this.utilizatorId, misiuniActualizate);
    await stergeActiuniOffline(rezultate.map((r) => r.id));
    if (temporare.length > 0) {
      throw new ConflictTemporarError(rezultate, temporare[0].mesaj);
    }
    return rezultate;
  }

  private async respingeLocal(actiune: ActiuneInCoada, eroare: unknown): Promise<RezultatSincronizareLocal> {
    const rezultat: RezultatSincronizareLocal = {
      id: actiune.id,
      misiuneId: actiune.misiuneId,
      tip: actiune.tip,
      succes: false,
      duplicat: false,
      mesaj: `Acțiune respinsă de server și scoasă din coadă: ${extrageMesajEroare(eroare)}`,
      misiune: null,
      primitLa: new Date().toISOString(),
      respinsaLocal: true,
    };
    await adaugaRezultateSync(this.utilizatorId, [rezultat]);
    await stergeActiuniOffline([actiune.id]);
    return rezultat;
  }
}
