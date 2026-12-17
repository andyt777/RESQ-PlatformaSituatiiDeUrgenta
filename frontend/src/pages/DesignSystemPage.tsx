import { Grivei, LogoResq, type IpostazaGrivei } from '../components/Grivei';
import { BadgeUrgenta } from '../components/Badge';
import type { NivelUrgenta } from '../types/api';
import { PALETA_BRAND, TOKENI_URGENTA } from '../utils/format';

const IPOSTAZE: { id: IpostazaGrivei; descriere: string }[] = [
  { id: 'atent', descriere: 'Ghidare, dispecerat, claritate operațională' },
  { id: 'alearga', descriere: 'Încărcare, sincronizare, calcul alocare' },
  { id: 'calm', descriere: 'Situații critice, erori, liniștire cetățean (fără glumă)' },
  { id: 'multumit', descriere: 'Confirmare, misiune încheiată (online & offline)' },
  { id: 'adulmeca', descriere: 'Căutare, stare goală, detectare duplicate' },
];

const NIVELE: NivelUrgenta[] = ['CRITIC', 'RIDICAT', 'MEDIU', 'SCAZUT'];

/** Catalog interactiv de Design Tokens & toate ipostazele lui Grivei (Etapa 7). */
export function DesignSystemPage() {
  return (
    <div className="mx-auto max-w-5xl space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">ResQ Design System &amp; Catalog Grivei</h1>
          <p className="text-sm text-slate-600">
            Design tokens WCAG AA (contrast ≥ 4.5:1), font Atkinson Hyperlegible și toate cele 5 ipostaze ale mascotei Grivei.
          </p>
        </div>
        <LogoResq />
      </div>

      <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm space-y-3">
        <h2 className="text-base font-bold text-slate-900">Paletă de brand</h2>
        <div className="grid gap-3 sm:grid-cols-5">
          {Object.entries(PALETA_BRAND).map(([nume, hex]) => (
            <div key={nume} className="rounded-xl border border-slate-200 p-2.5 text-xs">
              <div className="h-12 rounded-lg border border-slate-200" style={{ backgroundColor: hex }} />
              <div className="mt-2 font-bold text-slate-900">{nume}</div>
              <div className="font-mono text-slate-500">{hex}</div>
            </div>
          ))}
        </div>
      </section>

      <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm space-y-3">
        <h2 className="text-base font-bold text-slate-900">Tokeni de urgență (roșul e rezervat exclusiv nivelului CRITIC &amp; 112)</h2>
        <div className="grid gap-3 sm:grid-cols-4">
          {NIVELE.map((nivel) => {
            const tok = TOKENI_URGENTA[nivel];
            return (
              <div key={nivel} className="rounded-xl border border-slate-200 p-3 text-xs space-y-2">
                <BadgeUrgenta nivel={nivel} />
                <div className="font-mono text-[11px] text-slate-600">
                  marker: {tok.markerHex}
                  <br />
                  fundal: {tok.fundalHex}
                  <br />
                  text: {tok.textHex}
                </div>
              </div>
            );
          })}
        </div>
      </section>

      <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm space-y-4">
        <h2 className="text-base font-bold text-slate-900">Toate ipostazele lui Grivei (ton calm &amp; jucăuș)</h2>
        <div className="grid gap-4 md:grid-cols-2">
          {IPOSTAZE.map((ip) => (
            <Grivei
              key={ip.id}
              ipostaza={ip.id}
              ton={ip.id === 'calm' ? 'calm' : 'jucaus'}
              titlu={`Ipostaza „${ip.id}”`}
              mesaj={ip.descriere}
            />
          ))}
        </div>
      </section>
    </div>
  );
}
