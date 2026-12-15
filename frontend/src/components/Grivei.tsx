import type { ReactNode } from 'react';

/**
 * Cele 6 ipostaze oficiale ale lui Grivei — câinele de căutare și salvare al ResQ
 * (IMPLEMENTARE.md §3 & §5):
 * - atent: urechi ciulite, vestă portocalie reflectorizantă (sugestie AI / explicație / gata de acțiune)
 * - adulmeca: nasul în jos după urme (căutare cerere / detectare duplicate)
 * - alearga: în mișcare înainte (încărcare date / sincronizare offline)
 * - doarme: colăcit liniștit (serviciul ML este oprit — regulile deterministe funcționează normal)
 * - multumit: expresie senină cu bifă (misiune finalizată / nicio alertă / niciun duplicat)
 * - calm: așezat protector, fără mișcare (formularul de criză al cetățeanului și stări de eroare)
 */
export type IpostazaGrivei = 'atent' | 'adulmeca' | 'alearga' | 'doarme' | 'multumit' | 'calm';

export type TonGrivei = 'calm' | 'jucaus';

export interface GriveiProps {
  ipostaza: IpostazaGrivei;
  mesaj: string;
  titlu?: string;
  ton?: TonGrivei;
  dimensiune?: 'mic' | 'mediu' | 'mare';
  actiune?: ReactNode;
  compact?: boolean;
}

const ETICHETA_IPOSTAZA: Record<IpostazaGrivei, string> = {
  atent: 'Grivei atent, cu vestă reflectorizantă',
  adulmeca: 'Grivei adulmecă urmele',
  alearga: 'Grivei în alergare',
  doarme: 'Grivei doarme liniștit',
  multumit: 'Grivei mulțumit',
  calm: 'Grivei calm și protector',
};

/** Logo-ul ResQ: capul lui Grivei într-un pin de locație portocaliu reflectorizant pe fundal bleumarin. */
export function LogoResq({ className = 'h-9 w-9' }: { className?: string }) {
  return (
    <svg
      xmlns="http://www.w3.org/2000/svg"
      viewBox="0 0 128 128"
      className={className}
      aria-hidden="true"
      focusable="false"
    >
      <rect width="128" height="128" rx="28" fill="#0f172a" />
      <path
        d="M64 16c-21 0-38 16.8-38 37.6 0 24.4 31.2 52.8 35.8 56.9a3.3 3.3 0 0 0 4.4 0C70.8 106.4 102 78 102 53.6 102 32.8 85 16 64 16Z"
        fill="#ea580c"
      />
      <path d="M47 84.5h34l-5.2 6H52.2l-5.2-6Z" fill="#fde68a" opacity="0.92" />
      <circle cx="64" cy="53" r="26" fill="#fff7ed" />
      <polygon points="43,43 47,23 58,36" fill="#0f172a" />
      <polygon points="46.5,40.5 48.8,28 55.5,36.2" fill="#fdba74" />
      <polygon points="85,43 81,23 70,36" fill="#0f172a" />
      <polygon points="81.5,40.5 79.2,28 72.5,36.2" fill="#fdba74" />
      <ellipse cx="64" cy="55" rx="19" ry="17" fill="#f8fafc" stroke="#0f172a" strokeWidth="2.5" />
      <path d="M51 44c4-5 22-5 26 0-3 4-7 5-13 5s-10-1-13-5Z" fill="#fb923c" />
      <circle cx="56.5" cy="53" r="2.7" fill="#0f172a" />
      <circle cx="71.5" cy="53" r="2.7" fill="#0f172a" />
      <circle cx="57.3" cy="52.2" r="0.9" fill="#ffffff" />
      <circle cx="72.3" cy="52.2" r="0.9" fill="#ffffff" />
      <ellipse cx="64" cy="61.5" rx="8.5" ry="6.2" fill="#fed7aa" />
      <ellipse cx="64" cy="59.2" rx="3.8" ry="2.6" fill="#0f172a" />
      <path
        d="M64 61.8v2.6M60.2 64.2c1.4 1.6 6.2 1.6 7.6 0"
        stroke="#0f172a"
        strokeWidth="1.8"
        strokeLinecap="round"
        fill="none"
      />
    </svg>
  );
}

/** Ilustrația vectorială SVG a lui Grivei în fiecare dintre cele 6 ipostaze. */
export function GriveiIlustratie({
  ipostaza,
  className = 'h-16 w-16',
  etichetaAccesibila,
}: {
  ipostaza: IpostazaGrivei;
  className?: string;
  etichetaAccesibila?: string;
}) {
  const decorativa = !etichetaAccesibila;
  return (
    <svg
      xmlns="http://www.w3.org/2000/svg"
      viewBox="0 0 96 96"
      className={className}
      data-ipostaza={ipostaza}
      role={decorativa ? undefined : 'img'}
      aria-label={etichetaAccesibila}
      aria-hidden={decorativa ? 'true' : undefined}
      focusable="false"
    >
      {/* Umbră discretă pe sol */}
      <ellipse cx="48" cy="84" rx="28" ry="4.5" fill="#cbd5e1" opacity="0.55" />

      {ipostaza === 'doarme' && (
        <g>
          {/* Corp colăcit cu vestă reflectorizantă */}
          <ellipse cx="48" cy="66" rx="26" ry="15" fill="#ea580c" stroke="#0f172a" strokeWidth="2.2" />
          <path d="M27 65h42" stroke="#fde68a" strokeWidth="3.5" strokeLinecap="round" />
          {/* Coada petrecută în față */}
          <path
            d="M23 68c-5 4-3 12 6 12h16"
            fill="#f8fafc"
            stroke="#0f172a"
            strokeWidth="2.2"
            strokeLinecap="round"
          />
          {/* Capul sprijinit pe lăbuțe */}
          <polygon points="55,51 59,38 66,48" fill="#0f172a" />
          <polygon points="73,52 77,40 69,48" fill="#0f172a" />
          <ellipse cx="64" cy="58" rx="14" ry="11.5" fill="#f8fafc" stroke="#0f172a" strokeWidth="2.2" />
          {/* Ochi închiși liniștiți */}
          <path d="M58 57c1.6 1.8 3.6 1.8 5.2 0" stroke="#0f172a" strokeWidth="2" strokeLinecap="round" fill="none" />
          <path d="M66.5 57c1.6 1.8 3.6 1.8 5.2 0" stroke="#0f172a" strokeWidth="2" strokeLinecap="round" fill="none" />
          <ellipse cx="65" cy="63" rx="3" ry="2" fill="#0f172a" />
          {/* Simboluri discrete de somn */}
          <text x="72" y="34" fill="#64748b" fontSize="10" fontWeight="700">
            z
          </text>
          <text x="80" y="25" fill="#475569" fontSize="12" fontWeight="700">
            Z
          </text>
        </g>
      )}

      {ipostaza === 'adulmeca' && (
        <g>
          {/* Coadă ridicată atent */}
          <path d="M20 54c-7-4-9-13-4-17" stroke="#0f172a" strokeWidth="4.5" strokeLinecap="round" fill="none" />
          {/* Corp înclinat spre sol + vestă portocalie */}
          <path
            d="M22 52c8-8 26-8 36-2l4 16H24l-2-14Z"
            fill="#ea580c"
            stroke="#0f172a"
            strokeWidth="2.2"
            strokeLinejoin="round"
          />
          <path d="M37 48l3 18" stroke="#fde68a" strokeWidth="3.5" strokeLinecap="round" />
          {/* Picioare */}
          <rect x="25" y="65" width="6.5" height="16" rx="3" fill="#f8fafc" stroke="#0f172a" strokeWidth="2" />
          <rect x="51" y="66" width="6.5" height="15" rx="3" fill="#f8fafc" stroke="#0f172a" strokeWidth="2" />
          {/* Cap aplecat cu trufa aproape de pământ */}
          <polygon points="58,48 60,34 68,45" fill="#0f172a" />
          <ellipse
            cx="68"
            cy="59"
            rx="13"
            ry="10"
            transform="rotate(22 68 59)"
            fill="#f8fafc"
            stroke="#0f172a"
            strokeWidth="2.2"
          />
          <circle cx="69" cy="56" r="2.2" fill="#0f172a" />
          <ellipse cx="79.5" cy="65.5" rx="3.2" ry="2.3" fill="#0f172a" />
          {/* Linii de adulmecare / pistă */}
          <path
            d="M82 73c3-1 5 1 8 0M76 78c4-1 7 1 11 0"
            stroke="#ea580c"
            strokeWidth="2"
            strokeLinecap="round"
            strokeDasharray="2 3"
            fill="none"
          />
        </g>
      )}

      {ipostaza === 'alearga' && (
        <g>
          {/* Linii discrete de viteză */}
          <path d="M10 46h9M7 55h11" stroke="#fb923c" strokeWidth="2.2" strokeLinecap="round" />
          {/* Coadă în vânt */}
          <path d="M23 50c-8-2-12-7-13-11" stroke="#0f172a" strokeWidth="4" strokeLinecap="round" fill="none" />
          {/* Picioare în salt */}
          <path d="M27 61l-9 13" stroke="#0f172a" strokeWidth="5" strokeLinecap="round" />
          <path d="M58 61l14 12" stroke="#0f172a" strokeWidth="5" strokeLinecap="round" />
          {/* Vestă de salvare portocalie */}
          <rect x="24" y="44" width="36" height="18" rx="9" fill="#ea580c" stroke="#0f172a" strokeWidth="2.2" />
          <path d="M40 44v18" stroke="#fde68a" strokeWidth="3.8" />
          {/* Cap hotărât înainte */}
          <polygon points="58,39 59,24 68,35" fill="#0f172a" />
          <polygon points="69,39 74,25 76,37" fill="#0f172a" />
          <ellipse cx="67" cy="44" rx="13" ry="11" fill="#f8fafc" stroke="#0f172a" strokeWidth="2.2" />
          <circle cx="70" cy="42" r="2.3" fill="#0f172a" />
          <ellipse cx="79" cy="45" rx="3" ry="2.2" fill="#0f172a" />
        </g>
      )}

      {(ipostaza === 'atent' || ipostaza === 'multumit' || ipostaza === 'calm') && (
        <g>
          {/* Coadă */}
          <path
            d={ipostaza === 'calm' ? 'M26 70c-6 0-9-4-9-9' : 'M26 65c-7-4-9-11-6-16'}
            stroke="#0f172a"
            strokeWidth="4.2"
            strokeLinecap="round"
            fill="none"
          />
          {/* Corp așezat stabil + vestă portocalie reflectorizantă */}
          <path
            d="M31 47h30l5 31H26l5-31Z"
            fill="#ea580c"
            stroke="#0f172a"
            strokeWidth="2.2"
            strokeLinejoin="round"
          />
          {/* Dunga argintie/galben-reflectorizantă pe vestă */}
          <path d="M29 61h34" stroke="#fde68a" strokeWidth="4" />
          {/* Lăbuțele din față */}
          <rect x="35" y="68" width="7" height="13" rx="3.5" fill="#f8fafc" stroke="#0f172a" strokeWidth="2" />
          <rect x="50" y="68" width="7" height="13" rx="3.5" fill="#f8fafc" stroke="#0f172a" strokeWidth="2" />

          {/* Urechi ciulite */}
          <polygon points="33,31 36,14 45,25" fill="#0f172a" />
          <polygon points="35.8,29 37.5,18.5 43.2,25" fill="#fdba74" />
          <polygon points="63,31 60,14 51,25" fill="#0f172a" />
          <polygon points="60.2,29 58.5,18.5 52.8,25" fill="#fdba74" />

          {/* Cap */}
          <ellipse cx="48" cy="34" rx="16.5" ry="14.5" fill="#f8fafc" stroke="#0f172a" strokeWidth="2.3" />
          <path d="M37 24.5c4-4 18-4 22 0-2.5 3.2-6 4-11 4s-8.5-.8-11-4Z" fill="#fb923c" />

          {/* Ochi în funcție de expresie */}
          {ipostaza === 'multumit' ? (
            <>
              <path d="M40 32.5c1.5-2.2 3.8-2.2 5.3 0" stroke="#0f172a" strokeWidth="2.1" strokeLinecap="round" fill="none" />
              <path d="M50.7 32.5c1.5-2.2 3.8-2.2 5.3 0" stroke="#0f172a" strokeWidth="2.1" strokeLinecap="round" fill="none" />
            </>
          ) : (
            <>
              <circle cx="42" cy="32.5" r="2.4" fill="#0f172a" />
              <circle cx="54" cy="32.5" r="2.4" fill="#0f172a" />
              <circle cx="42.7" cy="31.8" r="0.8" fill="#ffffff" />
              <circle cx="54.7" cy="31.8" r="0.8" fill="#ffffff" />
            </>
          )}

          {/* Bot și expresie */}
          <ellipse cx="48" cy="39.5" rx="7.2" ry="5.2" fill="#fed7aa" />
          <ellipse cx="48" cy="37.5" rx="3.2" ry="2.2" fill="#0f172a" />
          <path
            d={
              ipostaza === 'multumit'
                ? 'M44.2 41.2c1.8 2.2 5.8 2.2 7.6 0'
                : 'M48 39.8v2M45 42c1.2 1.1 4.8 1.1 6 0'
            }
            stroke="#0f172a"
            strokeWidth="1.7"
            strokeLinecap="round"
            fill="none"
          />

          {/* Insignă discretă de confirmare pentru ipostaza „multumit” */}
          {ipostaza === 'multumit' && (
            <g>
              <circle cx="74" cy="24" r="9" fill="#059669" />
              <path
                d="M70 24.2l2.7 2.8 5.5-5.6"
                stroke="#ffffff"
                strokeWidth="2.2"
                strokeLinecap="round"
                strokeLinejoin="round"
                fill="none"
              />
            </g>
          )}
        </g>
      )}
    </svg>
  );
}

const CLASE_DIMENSIUNE: Record<NonNullable<GriveiProps['dimensiune']>, string> = {
  mic: 'h-11 w-11 shrink-0',
  mediu: 'h-16 w-16 shrink-0',
  mare: 'h-20 w-20 shrink-0',
};

/**
 * Componenta reutilizabilă `<Grivei ipostaza mesaj ton />` (IMPLEMENTARE.md §3 & §5).
 * Pe formularul cetățeanului și în stările de eroare folosește `ton="calm"` (fără animații).
 */
export function Grivei({
  ipostaza,
  mesaj,
  titlu,
  ton = 'calm',
  dimensiune = 'mediu',
  actiune,
  compact = false,
}: GriveiProps) {
  const animat = ton === 'jucaus' && (ipostaza === 'alearga' || ipostaza === 'adulmeca' || ipostaza === 'atent');

  return (
    <div
      data-testid={`grivei-${ipostaza}`}
      data-ton={ton}
      data-animat={animat ? 'true' : 'false'}
      className={`flex items-center gap-3.5 rounded-2xl border border-slate-200 bg-white ${
        compact ? 'px-3.5 py-2.5' : 'p-4 sm:p-5'
      }`}
    >
      <div className={animat ? 'grivei-animat' : undefined}>
        <GriveiIlustratie
          ipostaza={ipostaza}
          className={CLASE_DIMENSIUNE[dimensiune]}
          etichetaAccesibila={ETICHETA_IPOSTAZA[ipostaza]}
        />
      </div>
      <div className="min-w-0 flex-1 text-left">
        {titlu && <div className="text-sm font-bold text-slate-900">{titlu}</div>}
        <p className={`${titlu ? 'mt-0.5' : ''} text-sm text-slate-700`}>{mesaj}</p>
        {actiune && <div className="mt-2.5">{actiune}</div>}
      </div>
    </div>
  );
}
