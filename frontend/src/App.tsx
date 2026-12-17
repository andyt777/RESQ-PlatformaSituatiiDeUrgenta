import { lazy, Suspense } from 'react';
import { Navigate, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { AlerteProvider } from './alerte/AlerteContext';
import { AuthProvider, RutaProtejata, rutaAcasaPentruRol, useAuth } from './auth/AuthContext';
import { ActualizareAplicatie } from './components/ActualizareAplicatie';
import { ErrorBoundary } from './components/ErrorBoundary';
import { Layout } from './components/Layout';
import { TemaProvider } from './tema/TemaContext';
import { CererePublicaPage } from './pages/CererePublicaPage';
import { LoginPage } from './pages/LoginPage';
import { UrmarireCererePage } from './pages/UrmarireCererePage';
import { VoluntarPage } from './pages/VoluntarPage';

// Încărcare la cerere (code-splitting React.lazy — Etapa 7) pentru paginile grele / de nișă.
const AdaposturiPage = lazy(() => import('./pages/AdaposturiPage').then((m) => ({ default: m.AdaposturiPage })));
const AdminPage = lazy(() => import('./pages/AdminPage').then((m) => ({ default: m.AdminPage })));
const AlocarePage = lazy(() => import('./pages/AlocarePage').then((m) => ({ default: m.AlocarePage })));
const AuditPage = lazy(() => import('./pages/AuditPage').then((m) => ({ default: m.AuditPage })));
const CoadaCereriPage = lazy(() => import('./pages/CoadaCereriPage').then((m) => ({ default: m.CoadaCereriPage })));
const CopilotPage = lazy(() => import('./pages/CopilotPage').then((m) => ({ default: m.CopilotPage })));
const DashboardCoordonatorPage = lazy(() =>
  import('./pages/DashboardCoordonatorPage').then((m) => ({ default: m.DashboardCoordonatorPage })),
);
const DesignSystemPage = lazy(() => import('./pages/DesignSystemPage').then((m) => ({ default: m.DesignSystemPage })));
const DuplicatePage = lazy(() => import('./pages/DuplicatePage').then((m) => ({ default: m.DuplicatePage })));
const GhidGriveiPage = lazy(() => import('./pages/GhidGriveiPage').then((m) => ({ default: m.GhidGriveiPage })));
const HartaIncidentePage = lazy(() =>
  import('./pages/HartaIncidentePage').then((m) => ({ default: m.HartaIncidentePage })),
);
const InscrieriVoluntariPage = lazy(() =>
  import('./pages/InscrieriVoluntariPage').then((m) => ({ default: m.InscrieriVoluntariPage })),
);
const InscriereVoluntarPage = lazy(() =>
  import('./pages/InscriereVoluntarPage').then((m) => ({ default: m.InscriereVoluntarPage })),
);
const ModeleMlPage = lazy(() => import('./pages/ModeleMlPage').then((m) => ({ default: m.ModeleMlPage })));
const ConfidentialitatePage = lazy(() =>
  import('./pages/PaginiLegale').then((m) => ({ default: m.ConfidentialitatePage })),
);
const TermeniPage = lazy(() => import('./pages/PaginiLegale').then((m) => ({ default: m.TermeniPage })));
const PortalPublicEtapa6Page = lazy(() =>
  import('./pages/PortalPublicEtapa6Page').then((m) => ({ default: m.PortalPublicEtapa6Page })),
);
const RapoartePage = lazy(() => import('./pages/RapoartePage').then((m) => ({ default: m.RapoartePage })));
const ReplayCrizaPage = lazy(() =>
  import('./pages/ReplayCrizaPage').then((m) => ({ default: m.ReplayCrizaPage })),
);
const RoluriSpecialePage = lazy(() =>
  import('./pages/RoluriSpecialePage').then((m) => ({ default: m.RoluriSpecialePage })),
);
const StocuriPage = lazy(() => import('./pages/StocuriPage').then((m) => ({ default: m.StocuriPage })));
const UrgentaMuntePage = lazy(() =>
  import('./pages/UrgentaMuntePage').then((m) => ({ default: m.UrgentaMuntePage })),
);

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      retry: 1,
      refetchOnWindowFocus: false,
    },
  },
});

function RedirectAcasa() {
  const { utilizator } = useAuth();
  if (!utilizator) return <Navigate to="/cerere" replace />;
  return <Navigate to={rutaAcasaPentruRol(utilizator.rol)} replace />;
}

export function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <ErrorBoundary>
        <AuthProvider>
          <TemaProvider>
            <AlerteProvider>
              <Layout>
                <Suspense fallback={<div className="py-12 text-center text-sm text-slate-500">Se încarcă pagina...</div>}>
                  <Routes>
                    <Route path="/" element={<RedirectAcasa />} />
                    <Route path="/cerere" element={<CererePublicaPage />} />
                    <Route path="/urmarire" element={<UrmarireCererePage />} />
                    <Route path="/ghid-grivei" element={<GhidGriveiPage />} />
                    <Route path="/informatii" element={<PortalPublicEtapa6Page />} />
                    <Route path="/design-system" element={<DesignSystemPage />} />
                    <Route path="/inscriere-voluntar" element={<InscriereVoluntarPage />} />
            <Route path="/urgenta-munte" element={<UrgentaMuntePage />} />
            <Route path="/confidentialitate" element={<ConfidentialitatePage />} />
            <Route path="/termeni" element={<TermeniPage />} />
            <Route path="/login" element={<LoginPage />} />

            <Route
              path="/coordonator"
              element={
                <RutaProtejata roluri={['COORDONATOR']}>
                  <DashboardCoordonatorPage />
                </RutaProtejata>
              }
            />
            <Route
              path="/coordonator/harta"
              element={
                <RutaProtejata roluri={['COORDONATOR']}>
                  <HartaIncidentePage />
                </RutaProtejata>
              }
            />
            <Route
              path="/coordonator/coada"
              element={
                <RutaProtejata roluri={['COORDONATOR']}>
                  <CoadaCereriPage />
                </RutaProtejata>
              }
            />
            <Route
              path="/coordonator/alocare/:id"
              element={
                <RutaProtejata roluri={['COORDONATOR']}>
                  <AlocarePage />
                </RutaProtejata>
              }
            />
            <Route
              path="/coordonator/duplicate"
              element={
                <RutaProtejata roluri={['COORDONATOR']}>
                  <DuplicatePage />
                </RutaProtejata>
              }
            />
            <Route
              path="/coordonator/copilot"
              element={
                <RutaProtejata roluri={['COORDONATOR', 'ADMIN']}>
                  <CopilotPage />
                </RutaProtejata>
              }
            />
            <Route
              path="/coordonator/voluntari"
              element={
                <RutaProtejata roluri={['COORDONATOR', 'ADMIN']}>
                  <InscrieriVoluntariPage />
                </RutaProtejata>
              }
            />
            <Route
              path="/coordonator/operatiuni"
              element={
                <RutaProtejata roluri={['COORDONATOR', 'ADMIN']}>
                  <RoluriSpecialePage />
                </RutaProtejata>
              }
            />
            <Route
              path="/coordonator/replay"
              element={
                <RutaProtejata roluri={['COORDONATOR', 'ADMIN', 'PARTENER']}>
                  <ReplayCrizaPage />
                </RutaProtejata>
              }
            />
            <Route
              path="/spital"
              element={
                <RutaProtejata roluri={['SPITAL', 'COORDONATOR', 'ADMIN']}>
                  <RoluriSpecialePage sectiuneInitiala="spital" />
                </RutaProtejata>
              }
            />
            <Route
              path="/partener"
              element={
                <RutaProtejata roluri={['PARTENER', 'COORDONATOR', 'ADMIN']}>
                  <RoluriSpecialePage sectiuneInitiala="partener" />
                </RutaProtejata>
              }
            />
            <Route
              path="/inginer"
              element={
                <RutaProtejata roluri={['INGINER', 'COORDONATOR', 'ADMIN']}>
                  <RoluriSpecialePage sectiuneInitiala="inginer" />
                </RutaProtejata>
              }
            />
            <Route
              path="/adaposturi"
              element={
                <RutaProtejata roluri={['COORDONATOR', 'ADMIN']}>
                  <AdaposturiPage />
                </RutaProtejata>
              }
            />
            <Route
              path="/stocuri/:id"
              element={
                <RutaProtejata roluri={['COORDONATOR']}>
                  <StocuriPage />
                </RutaProtejata>
              }
            />
            <Route
              path="/rapoarte"
              element={
                <RutaProtejata roluri={['COORDONATOR']}>
                  <RapoartePage />
                </RutaProtejata>
              }
            />
            <Route
              path="/voluntar"
              element={
                <RutaProtejata roluri={['VOLUNTAR']}>
                  <VoluntarPage />
                </RutaProtejata>
              }
            />
            <Route
              path="/admin"
              element={
                <RutaProtejata roluri={['ADMIN']}>
                  <AdminPage />
                </RutaProtejata>
              }
            />
            <Route
              path="/admin/audit"
              element={
                <RutaProtejata roluri={['ADMIN']}>
                  <AuditPage />
                </RutaProtejata>
              }
            />
            <Route
              path="/ml"
              element={
                <RutaProtejata roluri={['ADMIN', 'COORDONATOR']}>
                  <ModeleMlPage />
                </RutaProtejata>
              }
            />
            <Route path="*" element={<Navigate to="/" replace />} />
                  </Routes>
                </Suspense>
              </Layout>
              <ActualizareAplicatie />
            </AlerteProvider>
          </TemaProvider>
        </AuthProvider>
      </ErrorBoundary>
    </QueryClientProvider>
  );
}

export default App;
