import { useState } from 'react';
import { trimiteFeedbackAi } from '../api/endpoints';
import type { TipSugestieFeedback } from '../types/api';

interface ButonFeedbackAiProps {
  tipSugestie: TipSugestieFeedback;
  entitateId?: number;
  eticheta?: string;
}

/** Feedback rapid 👍 / 👎 pe sugestiile AI/ML (Etapa 4), salvat pentru evaluare și reantrenare. */
export function ButonFeedbackAi({ tipSugestie, entitateId, eticheta = 'Utilă?' }: ButonFeedbackAiProps) {
  const [vot, setVot] = useState<'DA' | 'NU' | null>(null);
  const [trimite, setTrimite] = useState(false);

  const voteaza = async (util: boolean) => {
    if (trimite || vot !== null) return;
    setTrimite(true);
    try {
      await trimiteFeedbackAi(tipSugestie, util, entitateId);
      setVot(util ? 'DA' : 'NU');
    } catch {
      // Feedback-ul e non-critic; nu întrerupem fluxul operațional
    } finally {
      setTrimite(false);
    }
  };

  if (vot !== null) {
    return (
      <span className="inline-flex items-center gap-1 rounded-full bg-emerald-50 px-2 py-0.5 text-[10px] font-semibold text-emerald-800">
        Mulțumim ({vot === 'DA' ? '👍' : '👎'})
      </span>
    );
  }

  return (
    <span className="inline-flex items-center gap-1 text-[11px] text-slate-500">
      <span>{eticheta}</span>
      <button
        type="button"
        disabled={trimite}
        onClick={() => void voteaza(true)}
        aria-label="Sugestie utilă"
        title="Sugestie utilă (👍)"
        className="rounded border border-slate-200 bg-white px-1.5 py-0.5 hover:border-emerald-400 hover:bg-emerald-50"
      >
        👍
      </button>
      <button
        type="button"
        disabled={trimite}
        onClick={() => void voteaza(false)}
        aria-label="Sugestie nefolositoare"
        title="Sugestie incorectă / nefolositoare (👎)"
        className="rounded border border-slate-200 bg-white px-1.5 py-0.5 hover:border-red-400 hover:bg-red-50"
      >
        👎
      </button>
    </span>
  );
}
