import { Component, type ErrorInfo, type ReactNode } from 'react';
import api from '../api/client';
import { Grivei } from './Grivei';

interface Props {
  children: ReactNode;
}

interface State {
  eroare: Error | null;
}

/**
 * Captează erorile neașteptate de randare din React și le raportează anonimizat către
 * POST /api/telemetrie/erori-client (corelat cu X-Correlation-Id — Etapa 7).
 */
export class ErrorBoundary extends Component<Props, State> {
  state: State = { eroare: null };

  static getDerivedStateFromError(eroare: Error): State {
    return { eroare };
  }

  componentDidCatch(eroare: Error, info: ErrorInfo): void {
    void api
      .post('/telemetrie/erori-client', {
        mesaj: eroare.message || 'Eroare neașteptată în interfață',
        ruta: window.location.pathname,
        componenta: info.componentStack?.split('\n')[1]?.trim() ?? 'ReactTree',
        versiuneApp: '0.7.0',
      })
      .catch(() => undefined);
  }

  render() {
    if (this.state.eroare) {
      return (
        <div className="mx-auto max-w-lg py-12 px-4 space-y-4">
          <Grivei
            ipostaza="calm"
            ton="calm"
            titlu="A apărut o eroare neașteptată"
            mesaj="Eroarea a fost înregistrată automat pentru remediere. Reîncarcă pagina sau revino la ecranul principal."
          />
          <div className="flex justify-center gap-3">
            <button
              type="button"
              onClick={() => window.location.reload()}
              className="rounded-xl bg-slate-900 px-4 py-2 text-sm font-semibold text-white hover:bg-slate-800"
            >
              Reîncarcă pagina
            </button>
          </div>
        </div>
      );
    }
    return this.props.children;
  }
}
