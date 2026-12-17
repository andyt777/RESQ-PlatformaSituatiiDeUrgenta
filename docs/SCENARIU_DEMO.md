# ResQ — Scenariu de prezentare live & Storyboard Video Demo (2 minute)

## Pregătire rapidă înainte de prezentare (2 minute)
1. În `.env` setează `SPRING_PROFILES_ACTIVE=demo` (pentru rularea simulatorului fără captcha/rate-limit).
2. Pornește stack-ul complet:
   ```powershell
   docker compose up --build
   ```
3. Deschide două ferestre:
   - Fereastra 1 (public / telefon): `http://localhost:5173/cerere` (sau adresa HTTPS publică)
   - Fereastra 2 (dispecerat coordonator): `http://localhost:5173/login` (`coordonator@resq.ro` / `Coord123!`)

---

## Storyboard Demo Live / Video de rezervă (120 secunde)

### 0:00 – 0:20 · Pornirea crizei (Simulatorul de cutremur)
- Rulează în terminal:
  ```powershell
  python simulator/ruleaza.py --scenariu cutremur --judet GL --durata 2 --rata 6 --voluntari --seed 42
  ```
- Arată pe **Harta incidentelor** (`/coordonator/harta`) cum apar cererile în timp real (SSE), alături de zonele de risc și **facilitățile critice** (Spital, Punct Distribuție, Centru Termic, Punct Încărcare).

### 0:20 – 0:40 · Experiența cetățeanului ghidat de Grivei
- Pe `/cerere`, apasă **„Tur ghidat”** scurt, apoi folosește **Completare rapidă cu Grivei** (text liber sau dictare vocală) și alege tipul cererii (`EVACUARE` sau `PROVIZII`).
- Arată **biletul cu codul de urmărire `RQ-XXXXX`** și **codul secret de 6 cifre** (stocat doar BCrypt).
- Arată rapid `/informatii`: **„De ce avem nevoie”** (cu eticheta **STOP donații**), **„Sunt în siguranță”** și avertizările meteo.

### 0:40 – 1:05 · Coordonatorul inteligent (Plan B, Dijkstra & Copilot RAG)
- În `/coordonator/coada`, deschide explicația scorului (**„De ce e pe locul 1?”**) și intră pe `/coordonator/alocare/:id`: arată strategia pe tip de incident, ruta **Dijkstra** (ocolire drum blocat), **Plan B** și opțiunea de livrare fără contact / prag efort.
- În `/coordonator/copilot`, pune o întrebare despre procedurile ISU → Copilotul răspunde **cu citări exacte** din documentele oficiale RAG (și refuză politicos când informația nu există în surse).

### 1:05 – 1:30 · Voluntarul pe teren (PWA Offline)
- Autentifică-te ca `voluntar@resq.ro` / `Volunt123!` pe `/voluntar`.
- Pornește tura, arată butonul **„Navighează în hărți →”**, apoi **oprește rețeaua din DevTools (Offline)**.
- Pornește și finalizează o misiune cu codul **`123456`** offline:
  - În timpul `IN_LIVRARE`, Grivei dispare complet (doar adresa, navigarea, check-in „Sunt bine” și codul de 6 cifre).
  - La finalizare offline, Grivei apare cu mesajul calm local: *„Misiune încheiată — se confirmă când revine semnalul.”*
- Repornește rețeaua → coada criptată local (WebCrypto AES-GCM) se sincronizează idempotent automat!

### 1:30 – 1:50 · Replay-ul crizei & Securitate verificabilă
- Pe `/coordonator/replay`, apasă **„Pornește Replay ▶”** la viteză **5x** — se vede întreaga evoluție a intervenției pe hartă (cereri noi → alocate → voluntari în livrare → rezolvate).
- Ca `admin@resq.ro` / `Admin123!` pe `/admin/audit`, apasă **„Verifică integritatea lanțului SHA-256”** → confirmare verde că nicio intrare din audit nu a fost modificată.

### 1:50 – 2:00 · Tur de cod Java 21 (pentru baremul profesorului)
Deschide rapid în IDE fișierele-cheie din secțiunea 6 a `docs/IMPLEMENTARE.md`:
1. **Ierarhii `sealed` + pattern matching exhaustiv:** `Resursa.java` & `FacilitateCritica.java`
2. **State, Strategy & Factory:** `StatusCerere.java`, `StrategieAlocare.java`, `ConfigurareIncidentFactory.java`
3. **Algoritmi & structuri de date:** `PrioritateService` (`PriorityQueue`), `RuteService` (**Dijkstra**), `LotStocService` (**FEFO** `PriorityQueue`)
4. **Concurență, AOP & Arhitectură:** `@Auditat` + `AuditAspect`, `CompletableFuture` pe Virtual Threads + SSE, `ArhitecturaTest` (ArchUnit)
5. **Securitate & Interfețe duale:** `CriptareAesGcmService` + `CriptareCampConverter` (`AttributeConverter`), `JurnalAudit` (lanț SHA-256), `StocareRata` (`Memorie` vs `Redis`), `NotificareOutboxService` (Observer + Outbox).
