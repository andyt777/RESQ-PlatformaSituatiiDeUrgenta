import { Navigate, Route, Routes } from 'react-router-dom';
import { AlerteProvider } from './alerte/AlerteContext';
import { AuthProvider, RutaProtejata, rutaAcasaPentruRol, useAuth } from './auth/AuthContext';
import { ActualizareAplicatie } from './components/ActualizareAplicatie';
import { Layout } from './components/Layout';
import { TemaProvider } from './tema/TemaContext';
import { AdaposturiPage } from './pages/AdaposturiPage';
import { AdminPage } from './pages/AdminPage';
import { AlocarePage } from './pages/AlocarePage';
import { AuditPage } from './pages/AuditPage';
import { CererePublicaPage } from './pages/CererePublicaPage';
import { CoadaCereriPage } from './pages/CoadaCereriPage';
import { CopilotPage } from './pages/CopilotPage';
import { DashboardCoordonatorPage } from './pages/DashboardCoordonatorPage';
import { DuplicatePage } from './pages/DuplicatePage';
import { GhidGriveiPage } from './pages/GhidGriveiPage';
import { HartaIncidentePage } from './pages/HartaIncidentePage';
import { InscrieriVoluntariPage } from './pages/InscrieriVoluntariPage';
import { InscriereVoluntarPage } from './pages/InscriereVoluntarPage';
import { LoginPage } from './pages/LoginPage';
import { ModeleMlPage } from './pages/ModeleMlPage';
import { ConfidentialitatePage, TermeniPage } from './pages/PaginiLegale';
import { PortalPublicEtapa6Page } from './pages/PortalPublicEtapa6Page';
import { RapoartePage } from './pages/RapoartePage';
import { RoluriSpecialePage } from './pages/RoluriSpecialePage';
import { StocuriPage } from './pages/StocuriPage';
import { UrgentaMuntePage } from './pages/UrgentaMuntePage';
import { UrmarireCererePage } from './pages/UrmarireCererePage';
import { VoluntarPage } from './pages/VoluntarPage';

function RedirectAcasa() {
  const { utilizator } = useAuth();
  if (!utilizator) return <Navigate to="/cerere" replace />;
  return <Navigate to={rutaAcasaPentruRol(utilizator.rol)} replace />;
}

export function App() {
  return (
    <AuthProvider>
      <TemaProvider>
        <AlerteProvider>
          <Layout>
          <Routes>
            <Route path="/" element={<RedirectAcasa />} />
            <Route path="/cerere" element={<CererePublicaPage />} />
            <Route path="/urmarire" element={<UrmarireCererePage />} />
            <Route path="/ghid-grivei" element={<GhidGriveiPage />} />
            <Route path="/informatii" element={<PortalPublicEtapa6Page />} />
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
          </Layout>
          <ActualizareAplicatie />
        </AlerteProvider>
      </TemaProvider>
    </AuthProvider>
  );
}

export default App;
