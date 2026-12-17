# ResQ — Specificație de implementare

Acest fișier este sursa de adevăr pentru implementarea ResQ. Citește-l integral înainte de a scrie cod și respectă-l. Dacă ceva lipsește sau pare contradictoriu, întreabă înainte să decizi.

## 1. Ce construim

ResQ este o aplicație web pentru coordonarea resurselor în situații de urgență (inundații, incendii, cutremure). Centralizează pe județe adăposturile, stocurile, voluntarii și cererile de ajutor. Cererile intră într-o coadă ordonată după un scor de urgență, iar sistemul propune pentru fiecare cerere cel mai apropiat adăpost cu stoc suficient și un voluntar potrivit. Coordonatorul confirmă sau modifică propunerea.

Peste logica de bază, un serviciu ML separat oferă patru funcții: prognoza consumului de stoc, clasificarea urgenței din text, estimarea timpului de rezolvare și detectarea cererilor duplicate. Modelul de urgență învață din corecturile coordonatorilor, iar performanța modelelor e raportată în aplicație.

Aplicația este gândită pentru condiții reale de urgență: voluntarii pot lucra offline, livrările se confirmă cu un cod dat de persoana ajutată, formularul public e protejat împotriva abuzului, iar acțiunile importante sunt înregistrate într-un jurnal de audit. Un simulator de scenarii generează cereri în timp real pentru demonstrații.

## 2. Context și constrângeri importante

- Este proiectul semestrial de la materia **Java** (UPB, FIIR), făcut în echipă de 2. Proiectul se evaluează la Java, deci conceptele OOP trebuie să fie **vizibile în cod** (vezi secțiunea 12).
- **Nu folosi Lombok.** Getterii, setterii și constructorii se scriu explicit, pentru că încapsularea și supraîncărcarea sunt evaluate.
- Numele claselor, câmpurilor și endpoint-urilor rămân **în română, fără diacritice** (`Adapost`, `CerereAjutor`, `/api/adaposturi`). Comentariile și mesajele de eroare pot fi în română, cu diacritice.
- Backendul trebuie să funcționeze complet **și fără serviciul ML** (vezi 8.8).
- Toate datele de antrenare ML sunt **simulate**. Spune asta explicit în README.

## 3. Structura repository-ului

Monorepo, pornit integral cu `docker compose up`:

```
resq/
├── backend/          # Java 21, Spring Boot 3, Maven
├── frontend/         # React + TypeScript, Vite
├── ml-service/       # Python 3.11+, FastAPI, scikit-learn
├── simulator/        # Python, scriptul de scenarii pentru demonstrații
├── .github/workflows/ci.yml
├── docker-compose.yml
├── SPEC.md
└── README.md
```

Containere: `db` (PostgreSQL 16), `backend` (port 8080), `ml` (port 8000), `frontend` (port 5173 în dev, servit static în producție).

## 4. Stack tehnic

| Zonă | Tehnologie |
|---|---|
| Backend | Java 21 (Virtual Threads activate), Spring Boot 3, Spring Web + SSE (`SseEmitter`), Spring AOP, Spring Data JPA + Hibernate, Spring Security + JWT, ShedLock (`shedlock-spring` + `JdbcTemplateLockProvider`), Jakarta Bean Validation, Maven, springdoc-openapi (Swagger) |
| Bază de date | PostgreSQL 16 + PostGIS + `pgvector` (`db/Dockerfile`, `V10__postgis_geometrie.sql`, `V13__pgvector_rag.sql`), H2 (teste rapide cu fallback geometric și vectorial portabil în Java), Flyway (migrări) |
| Frontend | React + TypeScript, Vite, React Router, Axios, Tailwind CSS, font local Atkinson Hyperlegible, `i18next` + `react-i18next` (RO/EN/UA/HU), `qrcode` (bilet PNG), Leaflet + OpenStreetMap + `leaflet.markercluster` + `leaflet.heat`, Recharts, vite-plugin-pwa, idb (IndexedDB) |
| ML | Python, FastAPI, scikit-learn, pandas, numpy, joblib |
| Simulator | Python, requests |
| Testare | JUnit 5 (inclusiv teste parametrizate), Mockito, MockMvc, Testcontainers (PostgreSQL 16), ArchUnit (backend); Vitest + fake-indexeddb (frontend); pytest (ML); Postman (manual) |
| Unelte | Git + GitHub, GitHub Actions (CI, CodeQL, Dependabot), Docker + Docker Compose |

## 5. Roluri

| Rol | Cont | Ce poate face |
|---|---|---|
| ADMIN | da | gestionează conturile, județele și adăposturile |
| COORDONATOR | da | vede cererile și stocurile, aprobă alocări, generează rapoarte, gestionează duplicatele |
| VOLUNTAR | da | își setează disponibilitatea, primește și închide misiuni |
| Cetățean | **nu** | trimite o cerere și o urmărește după codul de urmărire |

Cetățeanul nu este un rol în enum-ul `Rol`, pentru că nu are cont. Accesează doar endpoint-urile publice.

## 6. Backend

### 6.1 Pachete

`ro.upb.resq` cu subpachetele:

- `controller`: primește cererile HTTP, validează intrarea, returnează JSON. Fără logică.
- `service`: toate regulile (scor, alocare, stocuri, alerte, rapoarte, apeluri ML).
- `repository`: interfețe Spring Data JPA.
- `model.entity`, `model.enums`, `model.dto`: entitățile, enumerările și DTO-urile.
- `exception`: excepțiile proprii și handler-ul global.
- `security`: configurarea Spring Security, filtrul JWT, utilitarul JWT.
- `ml`: clientul HTTP către serviciul ML și DTO-urile lui.
- `audit`: adnotarea proprie `@Auditat` și aspectul AOP `AuditAspect` pentru înregistrarea declarativă în `JurnalAudit`.
- `config`: constante, încărcarea datelor inițiale.

Controllerele nu expun niciodată entități direct, doar DTO-uri.

### 6.2 Enumerări

- `NivelUrgenta`: CRITIC(4), RIDICAT(3), MEDIU(2), SCAZUT(1). Fiecare valoare are câmpul `pondere` folosit în scor.
- `StatusCerere`: NOUA, ALOCATA, IN_LIVRARE, REZOLVATA, DUPLICAT.
- `StatusMisiune`: ACTIVA, IN_LIVRARE, FINALIZATA, ANULATA.
- `TipMiscare`: INTRARE, IESIRE.
- `Rol`: ADMIN, COORDONATOR, VOLUNTAR, SPITAL, PARTENER, INGINER.
- `Abilitate`: SOFER, PRIM_AJUTOR, LOGISTICA, MEDIC, BARCA, MASINA_4X4, PSIHOLOG, INGINER_STRUCTURIST.
- `TipAlerta`: STOC_SUB_PRAG, PROGNOZA_EPUIZARE, MISIUNE_BLOCATA, LOT_EXPIRA_CURAND, VOLUNTAR_FARA_CONFIRMARE.
- `TipActiune` (pentru audit): CONFIRMARE_ALOCARE, MODIFICARE_ALOCARE, MISCARE_STOC, SCHIMBARE_NIVEL, UNIRE_DUPLICATE, PORNIRE_MISIUNE, FINALIZARE_MISIUNE, COD_CONFIRMARE_GRESIT, DEBLOCARE_MISIUNE, CREARE_ADAPOST, EDITARE_ADAPOST, ADMINISTRARE_UTILIZATOR, REANTRENARE_ML, DECONECTARE, CREARE_INCIDENT, INCHIDERE_INCIDENT, GESTIONARE_ZONA_HARTA, VERIFICARE_CERERE, INCARCARE_DOCUMENT_RAG, RAPORT_POST_INCIDENT, TRANSFER_STOC_SUGESTIE, INSCRIERE_VOLUNTAR, FORTARE_PRAG_EFORT, EVALUARE_CLADIRE, REVENDICARE_CERERE, ANULARE_REVENDICARE, CHECKIN_QR_ADAPOST, ACTUALIZARE_FACILITATE, PUBLICARE_ANUNT, CONTACTARE_VULNERABIL.
- `TipCerere`: PROVIZII, EVACUARE, SPRIJIN_PSIHOLOGIC, ANIMALE, INSTITUTIONALA.
- `StareFacilitate`: NORMAL, AGLOMERAT, PLIN, INCHIS.
- `StareCladire`: SIGURA, VERIFICARE, PERICULOASA.
- `CategorieAnunt`: GENERAL, ADAPOSTIRE_PE_LOC, REFUGIATI, METEO, EVACUARE.
- `StareRevendicare`: ACTIVA, IN_DESFASURARE, FINALIZATA, ANULATA, EXPIRATA.
- `CategorieDocument`: PROCEDURA_ISU, PLAN_LOCAL, PROCEDURA_ONG, NORMATIV.
- `CategorieInstructiune`: ACTIUNE_IMEDIATA, CONTEXT, SIGURANTA_VOLUNTAR, RUCSAC.
- `TipSugestieFeedback`: URGENTA, ALOCARE, DUPLICAT, COPILOT, STOC_TRANSFER.
- `TipActiuneOffline`: PORNIRE, FINALIZARE, CHECKIN_SIGURANTA (acțiunile din coada offline a voluntarului, 7.3).
- `StareInscriere`: IN_ASTEPTARE, APROBATA, RESPINSA.
- `StareCheckIn`: ACTIV, CONFIRMAT, EXPIRAT.
- `CanalNotificareTip`: PUSH, EMAIL, SMS.
- `StareNotificare`: IN_ASTEPTARE, TRIMISA, ESUATA.
- `TipIncident`: INUNDATIE, CUTREMUR, INCENDIU, EPIDEMIE, ACCIDENT_CHIMIC, REFUGIATI (configurări JSON validate la pornire prin Factory `ConfigurareIncidentFactory`).
- `StareIncident`: ACTIV, INCHIS.
- `TipZonaHarta`: INUNDATA, EVACUARE, EXCLUDERE, DRUM_BLOCAT.
- `StareVerificare`: NEVERIFICATA, CONFIRMATA_TEREN, CONFIRMATA_OFICIAL (nu scade niciodată automat scorul de prioritate).

### 6.3 Modelul de date

| Entitate | Atribute | Relații |
|---|---|---|
| `Utilizator` | id, nume, email (unic), parolaCriptata, rol, versiuneToken | 1–1 opțional cu `Voluntar`; M–N cu `Judet` (`utilizator_judet`, izolare „implicit închis” pentru `COORDONATOR`) |
| `Judet` | id, cod (ex. „B”, „CJ”), nume | 1–N `Adapost`, `Voluntar`, `CerereAjutor`, `Incident`, `Localitate` |
| `Incident` | id, tip (`TipIncident`), nume, descriere, poligonGeojson, inceput, sfarsit, stare (`StareIncident`) | N–1 `Judet`; N–1 `Utilizator` (`creatDe`); 1–N `CerereAjutor`, `ZonaHarta` |
| `ZonaHarta` | id, tip (`TipZonaHarta`), nume, descriere, geometrieGeojson, creataLa | N–1 `Incident` |
| `Localitate` | id, nume, latitudine, longitudine, populatie | N–1 `Judet` (folosită la detecția „Zonelor tăcute”) |
| `Adapost` | id, nume, adresa, latitudine, longitudine, capacitate, ocupare | N–1 `Judet`; 1–N `Stoc` |
| `Resursa` (abstractă) | id, nume, unitateMasura, pragAlerta | subclase `Apa`, `Aliment`, `Medicament`, `ArticolIgiena` |
| `Stoc` | id, cantitate, dataActualizare | N–1 `Adapost`, N–1 `Resursa`; 1–N `MiscareStoc`; unic pe (adapost, resursa) |
| `MiscareStoc` | id, tip, cantitate, data, responsabil | N–1 `Stoc` |
| `CerereAjutor` | id, codUrmarire (unic), codConfirmare, incercariConfirmare, descriere, adresa, latitudine, longitudine, nrPersoane, areVulnerabili, areRaniti, nivelUrgenta, status, stareVerificare, dataCreare, dataRezolvare, consimtamantGdpr, dataConsimtamant, raportatPentruAltcineva, raportorNume, raportorContact, beneficiarNume, nivelSugeratMl, increderePrognozaMl, cuvinteCheieMl, timpEstimatMinute | N–1 `Judet`; N–1 opțional `Incident`; 1–N `ResursaCeruta`; 1–1 opțional `Misiune`; N–1 opțional `GrupDuplicat` |
| `CerereIdempotenta` | id, cheieIdempotenta (unică), raspunsJson, creataLa, expiraLa (24h) | N–1 `CerereAjutor` |
| `ResursaCeruta` | id, cantitate | N–1 `CerereAjutor`, N–1 `Resursa` |
| `Voluntar` | id, telefon, disponibil, pragOreTura, pragMisiuniTura, abilitati (`Set<Abilitate>`) | 1–1 `Utilizator`; N–1 `Judet`; 1–N `Misiune`, `TuraVoluntar` |
| `Misiune` | id, dataStart, dataFinalizare, status, blocata, livrareFaraContact | N–1 `Voluntar`, 1–1 `CerereAjutor`, N–1 `Adapost`; 1–N `RidicareMisiune` (1 sau 2 ridicări ordonate pentru Plan B) |
| `InscriereVoluntar` | id, nume, email, telefon, zona, disponibilitateText, motivatie, consimtamantGdpr, abilitati, stare (`StareInscriere`), motivRespingere, creataLa, decisaLa | N–1 `Judet`, N–1 opțional `Utilizator` (`decisaDe`) |
| `TuraVoluntar` | id, dataStart, dataSfarsit, pragOre, pragMisiuni, misiuniFinalizate, activa | N–1 `Voluntar` (monitorizare efort / protecție epuizare) |
| `CheckInSiguranta` | id, zonaNume, tipZona, pornitLa, termenLimita (15 min), confirmatLa, stare (`StareCheckIn`) | N–1 `Voluntar`, N–1 `Misiune` (coordonatele GPS NU se stochează) |
| `AbonamentPush` | id, endpoint, p256dh, auth, creatLa, activ | N–1 `Utilizator` (Web Push PWA) |
| `NotificareOutbox` | id, canal (`CanalNotificareTip`), destinatie, titlu, mesaj, stare (`StareNotificare`), incercari, ultimaEroare, creataLa, trimisaLa | N–1 `Utilizator` (Transactional Outbox + Observer + `CanalNotificare`) |
| `FacilitateCritica` (abstractă `sealed`) | id, tip, nume, adresa, latitudine, longitudine, capacitate, ocupare, program, stare (`StareFacilitate`), contact, actualizatLa | subclase JPA `SINGLE_TABLE`: `Spital` (paturi, ATI, responsabil), `PunctDistributie`, `CentruTermic`, `PunctIncarcare`; N–1 `Judet` |
| `MarcajSiguranta` | id, nume, localitate, mesaj, creatLa | N–1 `Judet`, N–1 opțional `Incident` (marcaj public minimal „Sunt în siguranță”) |
| `PersoanaDisparuta` | id, numeComplet, varsta, ultimaLocatie, semnalmente, contactApartinator, stare, raportataLa, gasitaLa | N–1 `Judet`, N–1 opțional `Incident` (acces controlat `COORDONATOR`/`ADMIN`/`PARTENER`) |
| `EvaluareCladire` | id, adresa, latitudine, longitudine, stare (`StareCladire`), observatii, evaluataLa | N–1 `Judet`, N–1 `Utilizator` (`INGINER`), N–1 opțional `Adapost` (actualizează `adapost.stareCladire`) |
| `PersoanaVulnerabila` | id, nume, adresa, telefon, nevoiSpeciale, latitudine, longitudine, consimtamantGdpr, dataConsimtamant, contactata, contactataLa | N–1 `Judet` (contact prioritar la incidente) |
| `Vehicul` | id, indicativ, tipVehicul, soferNume, soferTelefon, locuriTotale, locuriOcupate, accesibilDizabilitati, acceptaAnimale, disponibil | N–1 `Judet` (transport evacuare + potrivire cu `TipCerere.EVACUARE`) |
| `AnuntOficial` | id, titlu, continut, categorie (`CategorieAnunt`), limba, publicatLa, activ | N–1 opțional `Judet`/`Incident`, N–1 `Utilizator` (`autor`) |
| `OfertaDonatie` / `PromisiuneDonatie` | donator, resursa, cantitate, observatii / intervalStart, intervalSfarsit, stare | separate strict de nevoile verificate; `PromisiuneDonatie` respectă „STOP donații” (≥120%) și plafonul de transporturi per interval |
| `OrganizatiePartener` / `AcoperireZona` / `RevendicareCerere` | 3W (organizație → localitate → resursă → perioadă) + revendicări cu expirare automată (2h) | confidențialitate progresivă pentru `PARTENER` (adresă exactă deblocată doar după revendicarea auditată) |
| `PagubaRefacere` / `AvertizareMeteo` | pagube & nevoi pe termen lung post-incident; avertizări meteo publice (Open-Meteo + fallback local) | N–1 `Incident`/`Judet` |
| `RefreshToken` | id, tokenHash (SHA-256 unic), creatLa, expiraLa (7 zile), revocat | N–1 `Utilizator` (tokenul brut circulă exclusiv în cookie `HttpOnly; SameSite=Strict`) |
| `JurnalAudit` (Etapa 7) | + `hashAnterior`, `hashCurent` (lanț SHA-256 tamper-evident); coloane sensibile PII criptate AES-256-GCM prin `CriptareCampConverter` (`CerereAjutor.descriere`/`adresa`, `CorecturaUrgenta.descriere`, `Voluntar.telefon`, `PersoanaDisparuta`, `PersoanaVulnerabila`) + `cerere_ajutor.anonimizataLa` (retenție 90 zile) | verificabil prin `GET /api/admin/audit/verificare` |
| `RidicareMisiune` | id, ordine (1 sau 2), distantaKm | N–1 `Misiune`, N–1 `Adapost`; 1–N `RidicareResursa` |
| `RidicareResursa` | id, cantitate | N–1 `RidicareMisiune`, N–1 `Resursa` |
| `LotStoc` | id, codLot, cantitate, dataExpirare, creatLa | N–1 `Stoc` (consum FEFO — *First Expired, First Out*, ordonat cu `PriorityQueue`) |
| `NotitaMisiune` | id, mesaj, creataLa | N–1 `CerereAjutor`, N–1 opțional `Misiune`, N–1 `Utilizator` (`autor`) |
| `shedlock` | name (PK), lock_until, locked_at, locked_by | tabelă tehnică ShedLock pentru execuție unică a joburilor `@Scheduled` (migrarea `V11`) |
| `DocumentOficial` | id, codDocument (unic), titlu, sursa, categorie, versiune, activ, incarcatLa | N–1 `Utilizator` (`incarcatDe`, doar `ADMIN`); 1–N `FragmentDocument` |
| `FragmentDocument` | id, sectiune, ordine, continut, vectorJson, tokeniCuvinte (+ `embedding vector(128)` pgvector în `V13`) | N–1 `DocumentOficial` |
| `InstructiuneCetatean` | id, cod (unic), tipIncident, categorie, titluRo, continutRo, sursaOficiala, regulaContext, ordine, activ | 1–N `TraducereVerificata` (afișare cuvânt cu cuvânt prin Grivei, fără LLM) |
| `TraducereVerificata` | id, limba (`EN`/`UA`/`HU`), titlu, continut, verificataDe, verificataLa | N–1 `InstructiuneCetatean`; unic pe (`instructiune`, `limba`) |
| `RaportPostIncident` | id, ceAMers, ceNuAMers, ceSchimbam, textAnonimizat, vectorJson, creatLa, expiraLa (90 zile) | 1–1 `Incident`, N–1 `Judet`, N–1 `Utilizator` |
| `FeedbackSugestie` | id, tipSugestie, entitateId, util (👍/👎), comentariu, creatLa | N–1 `Utilizator` |
| `JurnalLlm` | id, operatie, furnizor, model, tokeniIntrare, tokeniIesire, durataMs, succes, eroareScurta, creatLa | jurnal tehnic fără date personale pentru bugetul zilnic de cost |
| `Alerta` | id, tip, mesaj, data, citita, zileRamase (doar la prognoză) | N–1 opțional `Stoc`, N–1 opțional `Misiune` (cel puțin una dintre ele) |
| `GrupDuplicat` | id, dataCreare, cerereReprezentativa | 1–N `CerereAjutor` |
| `JurnalAudit` | id, actiune (`TipActiune`), entitate, entitateId, detalii (JSON text), data | N–1 `Utilizator` |
| `CorecturaUrgenta` | id, descriere, nivelSugerat, nivelCorectat, data, folositaLaAntrenare | N–1 `CerereAjutor`, N–1 `Utilizator` |
| `DuplicatRespins` | id, cerereA, cerereB (pereche ordonată, A < B, unică), data | N–1 `CerereAjutor` (de două ori) |
| `ActiuneOffline` | id, codActiune (generat pe telefon), tip (`TipActiuneOffline`), succes, mesaj, procesataLa | N–1 `Voluntar`, N–1 `Misiune`; unic pe (voluntar, codActiune) |

Detalii:

- `Resursa` folosește `@Inheritance(strategy = InheritanceType.SINGLE_TABLE)` cu coloană discriminator `tip`.
- `Resursa` are metoda abstractă `boolean estePerisabila()`. `Aliment` și `Medicament` au în plus `dataExpirare`.
- `ResursaCeruta` este entitatea care leagă o cerere de resursele de care are nevoie. Alocarea compară cantitățile din `ResursaCeruta` cu stocurile.
- `abilitati` se mapează cu `@ElementCollection` și `@Enumerated(EnumType.STRING)`.
- Toate enum-urile se salvează ca `STRING`, nu ca număr.
- Câmpurile `*Ml` din `CerereAjutor` pot fi `null` (serviciul ML poate lipsi).
- `codUrmarire` (ex. `RQ-7K3P9`) servește la urmărire. `codConfirmare` este separat: 6 cifre, generat cu `SecureRandom`, salvat criptat (BCrypt), arătat cetățeanului o singură dată la trimiterea cererii (vezi 6.13).
- `JurnalAudit` nu se modifică și nu se șterge după creare. O `CorecturaUrgenta` nefolosită la antrenare se actualizează dacă coordonatorul schimbă din nou nivelul aceleiași cereri (nu se adaugă o a doua) și se șterge dacă nivelul revine la sugestia ML; după folosirea la antrenare nu se mai modifică.
- `ActiuneOffline` ține evidența acțiunilor sincronizate (idempotență, 7.3); înregistrările mai vechi de 30 de zile se șterg de un job zilnic.
- `CerereAjutor`, `Voluntar` și `Stoc` au un câmp `versiune` cu `@Version` (blocare optimistă): o actualizare făcută pe date citite înainte de o modificare concurentă eșuează cu 409, în loc să o suprascrie. Peste el, operațiile critice (alocare, mișcări de stoc, finalizare) folosesc și blocare pesimistă.
- `Utilizator.versiuneToken` crește la schimbarea rolului sau a parolei; tokenurile JWT emise înainte devin invalide (6.11).

### 6.3.1 Migrări cu Flyway

- Schema bazei de date se creează **doar** prin migrări Flyway în `backend/src/main/resources/db/migration` (`V1__schema_initiala.sql`, `V2__...`).
- `spring.jpa.hibernate.ddl-auto=validate`: Hibernate verifică doar că entitățile se potrivesc cu schema, nu o modifică.
- Orice schimbare de model înseamnă o migrare nouă. Migrările deja aplicate nu se editează.
- Datele de bază care nu depind de mediu (județele, tipurile de resurse) intră tot într-o migrare. Datele de test rămân în `CommandLineRunner` (6.12).
- Testele pe H2 rulează aceleași migrări (H2 în modul de compatibilitate PostgreSQL).

### 6.4 Scorul de prioritate

Recalculat la fiecare citire a cozii, în `PrioritateService`:

```
scor = 100·N + 5·min(P, 20) + 30·V + T/10
```

- N = `nivelUrgenta.pondere` (4 pentru CRITIC ... 1 pentru SCAZUT)
- P = `nrPersoane`
- V = 1 dacă `areVulnerabili` sau `areRaniti`, altfel 0
- T = minute de la `dataCreare` până acum

Ponderile sunt constante `static final` într-o clasă `PondereScor`. Coada folosește o `PriorityQueue<CerereAjutor>` cu un `Comparator` descrescător după scor. Intră în coadă doar cererile cu status NOUA.

Pentru transparență („De ce e pe locul 1?”), `PrioritateService.descompune(...)` returnează un `DescompunereScorDto` cu contribuția fiecărui termen (urgență, persoane, vulnerabili/răniți, așteptare, ajustarea strategiei `StrategieAlocare` după tipul de incident) și o explicație scurtă în vocea lui Grivei.

Alegere asumată: o cerere SCAZUT are nevoie de aproximativ 3.000 de minute (circa 50 de ore) de așteptare ca să depășească o cerere CRITIC nouă. Ponderea mare a nivelului este intenționată.

Nivelul sugerat de ML **nu schimbă automat scorul**. Coordonatorul vede sugestia și poate modifica nivelul cererii (vezi `PUT /api/cereri/{id}/nivel`).

### 6.5 Algoritmul de alocare

În `AlocareService.propune(cerereId)`:

1. Se citește cererea (trebuie să fie NOUA) și se selectează strategia activă din `RegistruStrategiiAlocare` (pattern **Strategy**, câte o implementare per `TipIncident`, ex. `MEDIC` pentru cutremur cu răniți, `BARCA` pentru inundații / evacuare pe apă).
2. Distanța și traseul se calculează prin `RuteService` (**Dijkstra** cu `PriorityQueue` pe graful rutier demo `graf/drumuri_demo.json`, excluzând muchiile intersectate de zone `DRUM_BLOCAT` ale incidentului activ; în afara grafului se face fallback la distanța Haversine din `GeoUtil`).
3. **Plan A (standard):** se caută cel mai apropiat adăpost din același județ cu stoc complet pentru fiecare `ResursaCeruta`.
4. **Plan B — județ vecin (`JUDET_VECIN`):** dacă niciun adăpost din județ nu are stoc complet, se caută în județele vecine din tabela `judet_vecin`.
5. **Plan B — împărțire greedy pe 2 adăposturi (`IMPARTIT_DOUA_ADAPOSTURI`):** dacă niciun adăpost individual nu poate acoperi integral cererea, se alege perechea (principal + secundar) care acoperă împreună toate resursele, minimizând distanța totală.
6. Se caută un voluntar disponibil din județul cererii (sau al adăpostului Plan B), prioritizând abilitatea recomandată de `StrategieAlocare` (sau `PRIM_AJUTOR` / `MEDIC` dacă `areRaniti`), apoi voluntarul cu cele mai puține misiuni active.
7. Se returnează o propunere cu lista explicită de `motive` („De ce adăpostul X și voluntarul Y?”), strategia folosită, tipul Plan B, traseul Dijkstra și lista de `ridicari` (1 sau 2 opriri). Nimic nu se salvează încă.

Cazuri în care nu se poate aloca:

- Niciun adăpost (nici singur în județ/vecini, nici în pereche de 2 adăposturi) cu stoc suficient → `StocInsuficientException` (409).
- Niciun voluntar potrivit → `VoluntarIndisponibilException` (409).
- Județul (și vecinii săi) nu au niciun adăpost → `StocInsuficientException` cu mesaj separat.

În toate cazurile cererea rămâne NOUA, în coadă, și apare marcată la coordonator cu motivul.

În `AlocareService.confirma(cerereId, adapostId, voluntarId, adapostSecundarId)`, totul într-o singură tranzacție (`@Transactional`), cu blocare pesimistă în ordinea crescătoare a ID-urilor de adăpost (fără deadlock):

1. Se scade stocul pentru fiecare `ResursaCeruta` din adăpostul principal (și, dacă există Plan B împărțit, restul din adăpostul secundar), consumând **FEFO** loturile perisabile (`LotStocService`), și se creează câte o `MiscareStoc` de tip IESIRE.
2. Se creează `Misiune` cu status ACTIVA și 1–2 înregistrări `RidicareMisiune` / `RidicareResursa` în ordine.
3. Voluntarul devine indisponibil, cererea devine ALOCATA și se emite eveniment SSE `ALOCARE_CONFIRMATA`.
4. Se verifică pragurile de stoc și se generează alerte dacă e cazul.

Coordonatorul poate trimite alt adăpost sau alt voluntar decât cei propuși. Se validează la fel.

### 6.6 Ciclul de viață al cererii și al misiunii

- NOUA → ALOCATA (confirmare alocare) → IN_LIVRARE (voluntarul pornește) → REZOLVATA (voluntarul finalizează cu codul de confirmare, vezi 6.13).
- NOUA → DUPLICAT (coordonatorul unește cererea cu alta).
- La finalizare: `Misiune.status = FINALIZATA`, `dataFinalizare` se completează, `CerereAjutor.dataRezolvare` se completează, voluntarul redevine disponibil.
- Orice tranziție invalidă aruncă `TranzitieInvalidaException` (409).

### 6.7 Stocuri și alerte

- Un adăpost nou primește automat câte un stoc cu cantitatea 0 pentru fiecare resursă.
- O intrare (donație) crește stocul, o ieșire (distribuire) îl scade. Fiecare mișcare are dată și responsabil (utilizatorul logat).
- O ieșire mai mare decât stocul aruncă `StocInsuficientException`.
- Cazarea peste capacitate aruncă `AdapostPlinException`.
- După fiecare mișcare se verifică `cantitate < resursa.pragAlerta` și se creează `Alerta` STOC_SUB_PRAG, dacă nu există deja una necitită pentru același stoc.
- Pentru resursele perisabile, `LotStocService` gestionează loturi cu dată de expirare și consum **FEFO** (*First Expired, First Out*, `PriorityQueue<LotStoc>` ordonat după `dataExpirare`), iar jobul periodic `@Scheduled @SchedulerLock` emite alerte `LOT_EXPIRA_CURAND` pentru loturile care expiră curând.
- `LotStocService.estimeazaOreRamase` calculează și o estimare deterministă în ore („~X ore la ritmul actual”) din ieșirile recente, disponibilă chiar și când serviciul ML este oprit.
- Un job programat (`@Scheduled @SchedulerLock`, o dată pe oră) cere prognoza ML și creează `Alerta` PROGNOZA_EPUIZARE când `zileRamase < 2`. Toate joburile `@Scheduled` sunt protejate cu ShedLock (`shedlock`).

### 6.8 Endpoint-uri REST

Toate sub `/api`. JSON peste tot, cu excepția exportului CSV.

| Metodă | Endpoint | Ce face | Acces |
|---|---|---|---|
| POST | `/auth/login` | autentificare, returnează JWT | public |
| POST | `/auth/logout` | invalidează toate tokenurile utilizatorului (crește `versiuneToken`), 204 | orice utilizator autentificat |
| GET | `/captcha` | generează o întrebare captcha | public, cu limită de rată |
| GET | `/judete` | lista județelor (pentru formularul public) | public |
| GET | `/resurse` | lista resurselor (pentru formularul public) | public |
| POST | `/cereri` | trimite o cerere (cu captcha, consimțământ GDPR, opțional raportor/beneficiar separat și header opțional `Idempotency-Key`), returnează codul de urmărire și codul de confirmare | public, cu limită de rată |
| GET | `/cereri/{cod}` | statusul cererii, flagul `evaluata` („Pe urme”) și timpul estimat | public, cu limită de rată |
| GET | `/cereri/coada?judet=&nivel=&status=` | cererile active, ordonate după scor (izolate pe județele coordonatorului) | COORDONATOR |
| GET | `/cereri/harta?judet=&status=&nivel=&stareVerificare=&resursaId=&incidentId=&de=&pana=` | toate cererile (inclusiv `REZOLVATA`) pentru Harta incidentelor | COORDONATOR |
| PUT | `/cereri/{id}/nivel` | coordonatorul schimbă nivelul de urgență | COORDONATOR |
| PUT | `/cereri/{id}/verificare` | coordonatorul actualizează `StareVerificare` (fără a scădea scorul) | COORDONATOR |
| GET, POST | `/incidente`, `/incidente/configurari` | listare/declarare incidente și configurări Factory per tip | COORDONATOR, ADMIN |
| PUT | `/incidente/{id}/inchidere` | închide un incident activ | COORDONATOR, ADMIN |
| PUT, DELETE | `/incidente/{id}/cereri/{cerereId}` | atașare / detașare manuală cerere la incident | COORDONATOR, ADMIN |
| GET, POST, DELETE | `/incidente/{id}/zone`, `/incidente/zone/{zonaId}` | zone de hartă (inundată, evacuare, excludere, drum blocat) | COORDONATOR, ADMIN |
| GET | `/incidente/{id}/zone-tacute?ore=` | localități din aria incidentului fără semnal în ultimele X ore („Zone tăcute”) | COORDONATOR, ADMIN |
| POST | `/cereri/{id}/alocare` | propune alocarea | COORDONATOR |
| PUT | `/cereri/{id}/alocare` | confirmă sau modifică alocarea | COORDONATOR |
| GET | `/cereri/duplicate` | grupurile de posibile duplicate | COORDONATOR |
| PUT | `/cereri/duplicate/{grupId}` | corp `{cerereReprezentativaId}`: confirmă unirea (celelalte devin DUPLICAT); corp `{respinge: true}`: grupul se desface | COORDONATOR |
| GET, POST, PUT | `/adaposturi` | listare, adăugare, editare | ADMIN, COORDONATOR |
| GET | `/adaposturi/{id}/stocuri` | stocurile adăpostului, cu prognoza în zile | ADMIN, COORDONATOR |
| POST | `/stocuri/{id}/miscari` | înregistrează o intrare sau o ieșire | COORDONATOR |
| GET | `/stocuri/{id}/miscari` | istoricul mișcărilor | COORDONATOR |
| GET | `/alerte` | alertele necitite | COORDONATOR |
| PUT | `/alerte/{id}/citita` | marchează alerta ca citită | COORDONATOR |
| GET | `/evenimente/stream` | stream Server-Sent Events (SSE) în timp real pe Virtual Threads pentru coadă, hartă și alerte (respectă izolarea pe județe; acceptă și `?token=` pentru `EventSource`) | COORDONATOR, ADMIN, VOLUNTAR |
| GET, POST | `/cereri/{id}/notite`, `/misiuni/{id}/notite` | fir de notițe operaționale între coordonator și voluntar | COORDONATOR, ADMIN, VOLUNTAR (propria misiune) |
| GET | `/predare-tura?ore=8` | sumar determinist de predare a turei (fără LLM): cereri primite/rezolvate/critice, misiuni blocate, stocuri în scădere, loturi FEFO | COORDONATOR, ADMIN |
| GET | `/cautare?q=` | căutare rapidă globală (`Ctrl+K`) în cereri, adăposturi, voluntari și incidente | COORDONATOR, ADMIN |
| GET | `/voluntari` | lista voluntarilor (filtrabilă după județ și disponibilitate, pentru modificarea alocării) | COORDONATOR, ADMIN |
| GET | `/voluntari/profil` | profilul și disponibilitatea voluntarului logat | VOLUNTAR |
| GET | `/voluntari/misiuni` | misiunile voluntarului logat | VOLUNTAR |
| PUT | `/misiuni/{id}/pornire` | misiunea trece în livrare | VOLUNTAR |
| PUT | `/misiuni/{id}/finalizare` | închide misiunea; corpul conține `codConfirmare` | VOLUNTAR |
| PUT | `/misiuni/{id}/deblocare` | deblochează o misiune blocată după 5 coduri greșite | COORDONATOR |
| PUT | `/misiuni/{id}/finalizare-manuala` | finalizează fără cod; corpul conține `motiv` (obligatoriu) | COORDONATOR |
| POST | `/voluntari/sincronizare` | primește acțiunile făcute offline, în ordine (limită: 30 de cereri / 10 minute pe utilizator) | VOLUNTAR |
| PUT | `/voluntari/disponibilitate` | schimbă disponibilitatea | VOLUNTAR |
| GET | `/rapoarte?judet=&de=&pana=&incidentId=` | raport pe județ, incident (opțional) și perioadă | COORDONATOR |
| GET | `/rapoarte/csv?judet=&de=&pana=&incidentId=` | același raport, ca fișier CSV | COORDONATOR |
| GET, POST, PUT | `/admin/utilizatori`, `/admin/judete` | administrare | ADMIN |
| GET | `/admin/audit?utilizator=&actiune=&de=&pana=` | jurnalul de audit, paginat | ADMIN |
| GET | `/ml/health` | verifică dacă serviciul ML este activ (pentru indicatorul din dashboard) | ADMIN, COORDONATOR |
| GET | `/ml/metrici` | performanța modelelor (preluată de la serviciul ML) | ADMIN, COORDONATOR |
| GET | `/ml/corecturi?nefolosite=true` | corecturile de urgență, pentru reantrenare (cel mult cele mai recente 500) | ADMIN |
| POST | `/ml/reantrenare/urgenta` | pornește reantrenarea modelului de urgență | ADMIN |
| POST | `/ai/extrage-cerere` | completare automată structurată din text/voce (anonimizat, protecție prompt injection, fără salvare) | public |
| GET, POST | `/grivei/sfaturi`, `/grivei/rucsac`, `/grivei/context`, `/grivei/intreaba` | cartonașe oficiale verificate cuvânt cu cuvânt (RO/EN/UA/HU), reguli de context fără AI și „Întreabă-l pe Grivei” (fallback 112) | public |
| GET | `/grivei/voluntar/misiune/{id}` | sfaturi oficiale de siguranță pe teren înainte de pornirea misiunii | VOLUNTAR, COORDONATOR, ADMIN |
| GET, POST | `/ai/status`, `/ai/copilot`, `/ai/rezumat-tura`, `/ai/rezumat-incident/{id}`, `/ai/explica-cerere/{id}` | Copilot agentic read-only cu citări (`AsistentLlm`: Claude + rezervă locală) și rezumate în limbaj natural | COORDONATOR, ADMIN |
| GET, POST, DELETE | `/rag/documente`, `/rag/cauta`, `/rag/evaluare`, `/rag/documente/{id}` | proceduri oficiale RAG hibrid + benchmark automat de calitate (încărcare/dezactivare doar `ADMIN`) | COORDONATOR (citire), ADMIN (scriere) |
| GET, POST | `/rapoarte-post-incident`, `/rapoarte-post-incident/{incidentId}`, `/rapoarte-post-incident/lectii` | lecții post-incident anonimizate, izolate pe județ, retenție 90 zile | COORDONATOR, ADMIN |
| GET, POST | `/ml/feedback`, `/ml/feedback/sumar`, `/ml/prognoza-zone`, `/ml/sugestii-transfer-stoc`, `/ml/transfer-stoc` | feedback 👍/👎, prognoză cereri pe zone și transfer stocuri între adăposturi (doar cu confirmare umană) | COORDONATOR, ADMIN |
| POST | `/inscrieri-voluntari` | formular public de înscriere ca voluntar (abilități, disponibilitate, GDPR, honeypot) | public |
| GET, PUT | `/inscrieri-voluntari`, `/inscrieri-voluntari/{id}/aproba`, `/inscrieri-voluntari/{id}/respinge` | listare și aprobare/respingere înscrieri voluntari (aprobarea creează cont `VOLUNTAR` + audit `INSCRIERE_VOLUNTAR`) | COORDONATOR, ADMIN |
| POST, PUT, GET | `/voluntari/ture/pornire`, `/voluntari/ture/inchidere`, `/voluntari/ture/curenta` | pornire/închidere tură de teren și stare efort/praguri | VOLUNTAR |
| GET | `/voluntari/efort` | monitorizare efort și depășiri prag per voluntar (pentru alocare și forțare auditată `FORTARE_PRAG_EFORT`) | COORDONATOR, ADMIN |
| POST, GET | `/voluntari/checkin/verifica-locatie`, `/voluntari/checkin/{id}/confirma`, `/voluntari/checkin/active` | check-in de siguranță („Sunt bine”, 15 min) în zone inundate/excludere, fără stocare de coordonate; expirarea creează alerta `VOLUNTAR_FARA_CONFIRMARE` | VOLUNTAR |
| POST, GET | `/notificari/push/abonament`, `/notificari/push/stare`, `/notificari/mele` | abonare Web Push (PWA) și istoric notificări din Transactional Outbox (`PUSH`/`EMAIL`/`SMS`) | orice utilizator autentificat |
| GET, POST, PUT | `/facilitati`, `/facilitati/{id}/stare`, `/spitale/mele`, `/spitale/{id}/capacitate`, `/spitale/cereri-institutionale` | facilități critice pe hartă (public GET), capacitate spitale și cereri instituționale cu prioritate separată (fără date despre pacienți) | public (GET `/facilitati`), SPITAL / COORDONATOR / ADMIN |
| GET, POST | `/adaposturi/{id}/qr`, `/adaposturi/{id}/checkin-qr` | cod QR și check-in/out la intrarea în adăpost (blochează intrările dacă `stareCladire != SIGURA`) | COORDONATOR, ADMIN, VOLUNTAR |
| GET, POST, PUT | `/siguranta`, `/disparuti`, `/disparuti/{id}/gasit`, `/cladiri/evaluari`, `/vulnerabili`, `/vulnerabili/{id}/contactat` | marcaj public „Sunt în siguranță”, persoane dispărute (acces controlat), evaluare structurală (`INGINER`) și registrul vulnerabililor (GDPR) | public (`siguranta`, POST `vulnerabili`), roluri dedicate |
| GET, POST, PUT | `/evacuare/vehicule`, `/evacuare/vehicule/{id}/ocupare`, `/evacuare/potriviri` | vehicule de evacuare și potrivire automată cu cererile `EVACUARE` | COORDONATOR, ADMIN, PARTENER |
| GET, POST | `/anunturi`, `/nevoi-publice`, `/donatii/oferte`, `/donatii/promisiuni`, `/refacere/pagube`, `/meteo/avertizari`, `/meteo/sincronizeaza` | anunțuri oficiale, lista publică „De ce avem nevoie” + „STOP donații”, oferte/promisiuni pe interval orar, faza de refacere și meteo public | public (citire + oferte/promisiuni), COORDONATOR / ADMIN / INGINER / PARTENER |
| GET, POST, PUT | `/parteneri/3w`, `/parteneri/3w/avertizari`, `/parteneri/cereri`, `/parteneri/cereri/{id}/revendica`, `/parteneri/revendicari`, `/parteneri/revendicari/{id}/anuleaza` | registru 3W + detector suprapuneri/lacune și revendicări ONG cu confidențialitate progresivă și expirare automată | PARTENER, COORDONATOR, ADMIN |
| POST | `/auth/refresh` | reînnoiește JWT scurt din cookie `HttpOnly` (`resq_refresh`, rotire token + verificare CSRF `X-Resq-Csrf`) | public (cu cookie) |
| GET | `/admin/audit/verificare` | verifică integritatea întregului lanț de hash-uri SHA-256 din `jurnal_audit` | ADMIN |
| POST | `/telemetrie/erori-client` | primește erori necaptate din frontend (`ErrorBoundary`) corelate cu `X-Correlation-Id` | public |
| GET | `/actuator/health`, `/actuator/info`, `/actuator/metrics` | observabilitate Spring Boot Actuator (`health`/`info` publice, `metrics` doar `ADMIN`) | public / ADMIN |
| GET | `/replay?incidentId=&judet=` | cronologia ordonată de evenimente (cereri, alocări, porniri voluntari, rezolvări) pentru **Replay time-lapse** pe hartă | COORDONATOR, ADMIN, PARTENER |

La `POST /cereri`, backendul apelează serviciul ML pentru urgență și timp estimat **în paralel** cu `CompletableFuture` pe Virtual Threads (`executorVirtual`) și salvează rezultatele în câmpurile `*Ml`. Dacă ML nu răspunde, cererea se salvează oricum. Apelurile ML se fac înainte de tranzacția de salvare, ca să nu țină o conexiune la bază. Detectarea duplicatelor rulează după commit (`@TransactionalEventListener(AFTER_COMMIT)`, în tranzacții proprii), așa că o eroare acolo nu poate anula cererea cetățeanului.

La `PUT /cereri/{id}/nivel`, dacă nivelul nou diferă de `nivelSugeratMl`, se salvează o `CorecturaUrgenta` (sau se actualizează cea nefolosită existentă; vezi 6.3). Dacă nivelul nou e egal cu cel curent, nu se schimbă nimic.

### 6.9 Rapoarte

Pentru un județ și o perioadă: cereri primite, cereri rezolvate, timp mediu de rezolvare, resurse distribuite pe tip (din mișcările IESIRE), grad de ocupare al adăposturilor. Exportul CSV se scrie manual cu `BufferedWriter` (fără bibliotecă), cu datele formatate prin `DateTimeFormatter`.

- Perioada are cel mult 366 de zile (altfel 400).
- „Cereri rezolvate” = cererile cu status REZOLVATA și `dataRezolvare` în perioadă (indiferent când au fost create); timpul mediu de rezolvare se calculează pe aceleași cereri.
- Resursele distribuite apar pe resursă și totalizate pe tip (`resurseDistribuitePeTip`).
- Indicatorii se calculează cu interogări agregate, nu prin încărcarea entităților.
- CSV-ul începe cu BOM UTF-8, folosește `\r\n` și neutralizează formulele: o valoare care începe cu `= + - @`, tab sau CR primește prefixul `'` și se pune între ghilimele.

### 6.10 Excepții și validare

- Excepții proprii, toate `extends RuntimeException`: `StocInsuficientException`, `AdapostPlinException`, `VoluntarIndisponibilException`, `ResursaInexistentaException`, `TranzitieInvalidaException`, `CodConfirmareInvalidException`, `CaptchaInvalidException`, `PreaMulteCereriException`.
- Un `@RestControllerAdvice` le transformă în răspunsuri cu codul potrivit (400, 404, 409, 429) și corpul `{ "eroare": "...", "mesaj": "...", "timestamp": "..." }`. Tratează și erorile de validare.
- Validare cu `@NotBlank`, `@Min`, `@Email`, `@Valid`. Telefonul se validează cu regex pentru numere românești: `^(\+40|0)7\d{8}$`.

### 6.11 Securitate

- Spring Security stateless, JWT în headerul `Authorization: Bearer <token>`.
- La fiecare cerere, filtrul JWT verifică în bază că utilizatorul există, are același rol și aceeași `versiuneToken` ca în token. Un cont retrogradat sau cu parola schimbată pierde imediat accesul cu tokenurile vechi.
- Parolele cu `BCryptPasswordEncoder`. Câmpul `parolaCriptata` nu are getter public și nu apare în niciun DTO.
- Autorizare pe rol cu `@PreAuthorize`.
- CORS permis pentru originea frontendului.
- Secretul JWT vine din variabilă de mediu, nu din cod.
- `POST /auth/logout` invalidează imediat tokenurile utilizatorului (prin `versiuneToken`).
- În spatele proxy-ului nginx, adresa clientului vine din `X-Forwarded-For` (`server.forward-headers-strategy: native`, cu proxy-uri de încredere doar din rețele private); nginx suprascrie antetul cu `$remote_addr`, deci clientul nu îl poate falsifica.
- Profilul `prod`: fără date de test, cu limită de rată și captcha active, fără Swagger.

#### Protecția formularului public

- **Limită de rată** pentru `POST /cereri`: implicit 5 cereri pe IP în 10 minute. Același mecanism, cu limite proprii, protejează `GET /cereri/{cod}` (enumerarea codurilor), `GET /captcha` și `POST /auth/login` (ghicirea parolelor). Se implementează fără bibliotecă, într-un `RateLimiter` propriu: un filtru care ține un `ConcurrentHashMap<String, Deque<Instant>>` și elimină marcajele expirate. Depășirea aruncă `PreaMulteCereriException` (429).
- **Captcha simplu propriu:** `GET /captcha` returnează un id și o întrebare aritmetică (ex. „7 + 4 = ?”). Răspunsul se păstrează pe server 5 minute. `POST /cereri` trimite id-ul și răspunsul. Un răspuns greșit sau expirat aruncă `CaptchaInvalidException` (400). Fiecare captcha se poate folosi o singură dată.
- **Câmp capcană (honeypot):** formularul are un câmp ascuns. Dacă vine completat, cererea se respinge fără mesaj explicit.
- Limita, pragul și captcha-ul se configurează în `application.yml`. În profilul `demo` sunt dezactivate, ca simulatorul (secțiunea 11) să poată trimite multe cereri.

### 6.12 Date inițiale

La pornire (profilurile `dev` și `demo`, niciodată în `prod`), un `CommandLineRunner` încarcă datele dacă baza e goală:

- toate cele 41 de județe plus București, cu codurile auto;
- 3 utilizatori de test (admin, coordonator, voluntar) cu parole cunoscute, trecute în README;
- 8–10 adăposturi în 3 județe (unul dintre ele Galați, pentru scenariul de demonstrație), cu coordonate reale aproximative;
- resursele de bază din fiecare tip, cu praguri, și stocuri inițiale;
- 6–8 voluntari cu abilități diferite;
- 15–20 de cereri în diverse statusuri.

### 6.13 Confirmarea livrării cu cod

- La trimiterea cererii, cetățeanul primește două coduri: codul de urmărire și codul de confirmare din 6 cifre. Ecranul îi spune clar să păstreze codul de confirmare și să-l dea voluntarului doar când primește ajutorul.
- Codul de confirmare se salvează doar criptat, deci nu se mai poate afișa ulterior. Dacă cetățeanul îl pierde, coordonatorul finalizează misiunea manual, cu motiv (vezi mai jos).
- Voluntarul finalizează misiunea doar trimițând codul corect. Codul greșit aruncă `CodConfirmareInvalidException` și crește `incercariConfirmare`.
- După 5 încercări greșite, misiunea se blochează (`Misiune.blocata = true`) și coordonatorul primește o alertă `MISIUNE_BLOCATA`. Coordonatorul poate debloca misiunea (`PUT /misiuni/{id}/deblocare`, resetează încercările) sau o poate finaliza manual, cu motiv (`PUT /misiuni/{id}/finalizare-manuala`). Ambele acțiuni apar în jurnalul de audit (`DEBLOCARE_MISIUNE`, respectiv `FINALIZARE_MISIUNE` cu motivul în detalii).
- Fiecare cod greșit apare în jurnalul de audit (`COD_CONFIRMARE_GRESIT`, cu numărul încercării și dacă a dus la blocare).
- Încercarea greșită se salvează chiar dacă cererea HTTP se termină cu eroare (tranzacția nu se anulează pentru `CodConfirmareInvalidException`).

### 6.14 Jurnalul de audit

- `AuditService.inregistreaza(actiune, entitate, entitateId, detalii)` ia utilizatorul din contextul de securitate.
- Se apelează din service-uri, în aceeași tranzacție cu acțiunea, pentru toate valorile din `TipActiune`. La alocare și la mișcări de stoc, `detalii` conține valorile înainte și după (ex. cantitatea de stoc).
- Jurnalul nu are endpoint-uri de modificare sau ștergere.

### 6.15 Teste

- JUnit 5 + Mockito pentru `PrioritateService`, `AlocareService` (inclusiv cazurile de eșec), `StocService`, `GeoUtil`, `RateLimiter`, `CaptchaService`, confirmarea cu cod (corect, greșit, blocare după 5 încercări), `AuditService`.
- MockMvc pentru controllere, inclusiv verificarea accesului pe roluri (401/403) și răspunsul 429.
- Un test verifică faptul că fiecare acțiune din `TipActiune` creează o intrare în jurnal.
- Testele rulează pe H2, cu migrările Flyway.

## 7. Frontend

Aplicație single-page React + TypeScript, responsive (voluntarii o folosesc pe telefon).

### 7.1 Ecrane

| Ecran | Rută | Rol | Conținut |
|---|---|---|---|
| Cerere de ajutor | `/cerere` | public | formular pe pași: problema, locația (pe hartă sau GPS), persoane și vulnerabili, resurse necesare, captcha; la final, codul de urmărire și codul de confirmare, cu explicația fiecăruia |
| Urmărire cerere | `/urmarire` | public | introduce codul, vede statusul și timpul estimat |
| Autentificare | `/login` | cu cont | email și parolă |
| Dashboard | `/coordonator` | COORDONATOR | indicatori (cereri active, critice, adăposturi pline, alerte), harta județului |
| Coada de cereri | `/coordonator/coada` | COORDONATOR | tabel ordonat după scor, filtre, nivelul sugerat de ML lângă cel declarat, buton de alocare |
| Alocare | `/coordonator/alocare/:id` | COORDONATOR | propunerea (adăpost, distanță, voluntar), opțiunea de a o schimba, confirmare |
| Duplicate | `/coordonator/duplicate` | COORDONATOR | grupurile propuse, cu cererile una lângă alta, buton de unire |
| Adăposturi | `/adaposturi` | COORDONATOR, ADMIN | listă, detalii, ocupare, stocuri cu zilele rămase din prognoză, formular |
| Stocuri | `/stocuri/:id` | COORDONATOR | înregistrare donații și distribuiri, istoric |
| Rapoarte | `/rapoarte` | COORDONATOR | grafice Recharts, export CSV |
| Misiunile mele | `/voluntar` | VOLUNTAR | misiuni cu adresă, pornire, finalizare cu câmp pentru codul de confirmare, comutator de disponibilitate, indicator online/offline și numărul de acțiuni în așteptare |
| Administrare | `/admin` | ADMIN | utilizatori, roluri, județe |
| Jurnal de audit | `/admin/audit` | ADMIN | tabel filtrabil după utilizator, acțiune și perioadă |
| Modele ML | `/ml` | ADMIN, COORDONATOR | metricile fiecărui model, matricea de confuzie pentru urgență, numărul de corecturi nefolosite, buton de reantrenare (doar ADMIN) |

### 7.2 Comportament

- Harta (Leaflet): adăposturile verde/galben/roșu după stoc, cererile colorate după urgență, detalii la click.
- Tabelele au sortare, filtrare și paginare. Cererile critice sunt evidențiate.
- Formularele validează înainte de trimitere și afișează erorile primite de la backend.
- Alertele apar ca notificări în colț și într-o listă dedicată.
- Coada, harta și alertele primesc actualizări în timp real prin Server-Sent Events (`/api/evenimente/stream`), cu polling la 10 secunde păstrat ca rezervă automată.
- Căutare rapidă globală (`Ctrl+K`), scurtături din tastatură în coadă (`J`/`K` navigare, `A` alocare), predarea turei în dashboard și notițe coordonator ↔ voluntar pe cerere/misiune.
- JWT-ul se păstrează după login și se atașează automat printr-un interceptor Axios. Un 401 trimite la login.
- Rutele sunt protejate după rol.
- Sugestiile ML sunt marcate vizual ca sugestii (de exemplu o etichetă „sugestie AI”), nu ca date sigure.

### 7.3 Mod offline pentru voluntari (PWA)

- Aplicația este PWA (`vite-plugin-pwa`): se poate instala pe telefon, iar service worker-ul păstrează în cache interfața.
- Lista misiunilor voluntarului se salvează în IndexedDB la fiecare încărcare reușită și se afișează din cache când nu există conexiune.
- Pornirea și finalizarea unei misiuni făcute offline intră într-o coadă locală în IndexedDB, cu id-ul acțiunii, tipul, misiunea, codul de confirmare și momentul.
- Când revine conexiunea (evenimentul `online`), coada se trimite la `POST /voluntari/sincronizare`, în ordine. Backendul răspunde pentru fiecare acțiune cu succes sau eroare (ex. cod greșit), iar interfața arată rezultatul.
- Fiecare acțiune are un id unic generat pe telefon. Backendul ignoră o acțiune deja procesată, ca retrimiterile să nu dubleze nimic. Înregistrarea acțiunii și execuția ei sunt în aceeași tranzacție (cheia unică acționează ca blocare), deci și două retrimiteri simultane execută acțiunea o singură dată. O acțiune deja aplicată (misiunea e deja în starea cerută) se raportează ca succes.
- Și acțiunile făcute online trec prin aceeași coadă și același endpoint, cu id generat pe telefon, ca un timeout să nu ducă la o retrimitere cu alt id.
- Un rezultat „Conflict temporar…” sau un răspuns 429/5xx lasă acțiunea în coadă pentru o nouă încercare; celelalte erori sunt definitive și se afișează.
- Cu tokenul expirat și fără conexiune, voluntarul vede în continuare misiunile din cache și poate adăuga acțiuni în coadă; la revenirea conexiunii este trimis la login, iar coada se păstrează.
- La deconectare se șterg datele locale ale utilizatorului (misiuni, profil, rezultate); dacă există acțiuni nesincronizate, utilizatorul confirmă explicit.
- Modul offline acoperă doar ecranele voluntarului. Ecranele coordonatorului cer conexiune.

## 8. Serviciul ML

### 8.1 Structură

```
ml-service/
├── app/
│   ├── main.py            # FastAPI, endpoint-urile
│   ├── schemas.py         # modelele Pydantic
│   └── models/            # încărcarea și folosirea fiecărui model
├── training/
│   ├── genereaza_date.py  # generatorul de date simulate
│   └── antreneaza.py      # antrenează și salvează modelele
├── artifacts/             # modelele salvate cu joblib
├── tests/
└── requirements.txt
```

Modelele se antrenează o dată (`python -m training.antreneaza` sau `python training/antreneaza.py`) și se încarcă la pornirea serviciului. Nu se antrenează niciodată în timpul unei cereri: dacă un model nu se poate încărca, serviciul pornește `degraded`, iar endpoint-urile lui răspund 503. Generatorul folosește un seed fix, ca rezultatele să fie reproductibile.

### 8.2 Prognoza consumului de stoc

- **Scop:** câte zile mai ajunge fiecare resursă dintr-un adăpost.
- **Intrare:** adapostId, resursa (tip), cantitateCurenta, ocupareCurenta, istoricul de ieșiri zilnice din ultimele 14 zile complete (exact 14 valori ≥ 0; ziua curentă nu intră).
- **Caracteristici:** media consumului pe 3 și 7 zile, consum pe persoană, ocupare, ziua săptămânii, tipul resursei.
- **Model:** `GradientBoostingRegressor` care prezice consumul zilnic. `zileRamase = cantitateCurenta / consumPrezis`.
- **Ieșire:** `{ consumZilnicEstimat, zileRamase }`. `zileRamase` este `null` când consumul prezis e ≤ 0 sau istoricul e doar zerouri; atunci nu se emite alertă. Backendul nu trimite stocurile fără nicio ieșire în fereastră.
- **Endpoint:** `POST /predict/stoc` (acceptă o listă de stocuri, pentru jobul orar).
- **Date simulate:** consum proporțional cu ocuparea, cu zgomot, vârfuri în primele zile după o urgență și variație pe zilele săptămânii.

### 8.3 Clasificarea urgenței din text

- **Scop:** propune un nivel de urgență din descrierea scrisă de cetățean și scoate în evidență cuvintele importante.
- **Intrare:** descriere (text în română).
- **Model:** `TfidfVectorizer` (unigrame și bigrame, fără diacritice și cu litere mici) + `LogisticRegression`.
- **Ieșire:** `{ nivelSugerat, incredere, cuvinteCheie }`. Cuvintele cheie sunt termenii cu cea mai mare contribuție la clasa prezisă.
- **Endpoint:** `POST /predict/urgenta`.
- **Date simulate:** 2.000–3.000 de descrieri generate din șabloane și vocabular pe niveluri. De exemplu, CRITIC conține termeni ca „inconștient”, „sângerează”, „blocați”, „apa crește”, iar SCAZUT conține „pături”, „produse de igienă”. Se adaugă variație și zgomot (greșeli de scriere, lipsa diacriticelor).

### 8.4 Estimarea timpului de rezolvare

- **Scop:** cetățeanul vede o estimare de tipul „aproximativ 2 ore”.
- **Intrare:** nivelUrgenta, județ, nrPersoane, areRaniti, ora din zi, numărul de cereri active din județ, numărul de voluntari disponibili din județ.
- **Model:** `RandomForestRegressor` care prezice minutele până la rezolvare.
- **Ieșire:** `{ minuteEstimate, interval: [min, max] }`. Intervalul vine din dispersia predicțiilor arborilor.
- **Endpoint:** `POST /predict/timp-rezolvare`.
- **Date simulate:** timpul crește cu încărcarea cozii și scade cu nivelul de urgență și cu numărul de voluntari.

### 8.5 Detectarea cererilor duplicate

- **Scop:** grupează cererile care probabil descriu aceeași situație.
- **Intrare:** lista cererilor NOUA dintr-un județ (id, lat, lon, dataCreare, descriere): cel mult cele mai recente 200 din ultimele 48 de ore.
- **Metodă:** `DBSCAN` pe distanța în spațiu și timp (implicit la mai puțin de 500 m și 2 ore), apoi se confirmă în fiecare grup similaritatea textului (cosinus pe TF-IDF peste 0,5).
- **Ieșire:** listă de grupuri `{ cereriIds, scorSimilaritate }`.
- **Endpoint:** `POST /detect/duplicate`.
- Fiecare pereche din grup respectă toate condițiile (distanță, timp, similaritate); grupurile nu se suprapun.
- Backendul îl apelează când intră o cerere nouă și creează `GrupDuplicat`. Coordonatorul confirmă sau respinge unirea. Nimic nu se unește automat.
- O respingere este definitivă: perechile respinse se salvează (`DuplicatRespins`), iar un grup format doar din perechi respinse nu se mai propune.

### 8.6 Învățare din corecturile coordonatorului

- Fiecare `CorecturaUrgenta` (6.8) este un exemplu etichetat real: descrierea și nivelul ales de coordonator.
- `POST /api/ml/reantrenare/urgenta` din backend trimite corecturile nefolosite la `POST /retrain/urgenta` din serviciul ML.
- Serviciul reantrenează modelul pe datele simulate plus corecturi. Corecturile primesc pondere mai mare (`sample_weight`, implicit 3), pentru că sunt etichete reale.
- Modelul nou se evaluează pe același set de test ca cel vechi. Înlocuiește modelul vechi **doar dacă** scorul F1 macro nu scade. Altfel se păstrează cel vechi, iar răspunsul spune de ce.
- Modelele vechi se păstrează în `artifacts/` cu versiune (`urgenta_v1.joblib`, `urgenta_v2.joblib`), ca să se poată reveni: se păstrează ultimele 5 versiuni (v1 și versiunea activă nu se șterg), iar `ML_URGENTA_VERSIUNE` fixează versiunea încărcată la pornire. În Docker, `artifacts/` este un volum (`ml-artifacts`), ca versiunile să supraviețuiască recreării containerului.
- Reantrenarea rulează una câte una (o a doua cerere simultană primește 409); fișierele se scriu atomic (fișier temporar + `os.replace`).
- Backendul trimite corecturile cu id; serviciul ML le deduplică după id, deci o retrimitere după timeout nu le dublează.
- După o reantrenare reușită, backendul marchează corecturile ca `folositaLaAntrenare = true`, într-o tranzacție scurtă, separată de apelul ML. Reantrenarea apare în jurnalul de audit (`REANTRENARE_ML`).

### 8.7 Raportul de performanță

- `antreneaza.py` și reantrenarea scriu `artifacts/metrici.json`, cu versiunea și data fiecărui model.
- Metrici: pentru urgență, acuratețe, F1 pe clase și F1 macro, matricea de confuzie; pentru prognoza de stoc și timpul de rezolvare, MAE, RMSE și R²; pentru duplicate, precizie și recall pe un set simulat cu grupuri cunoscute.
- Fiecare model se compară cu o variantă de bază simplă (ex. media consumului pe 7 zile pentru stoc, cea mai frecventă clasă pentru urgență), ca să se vadă cât aduce modelul în plus.
- Pentru urgență se raportează în plus o evaluare pe situații nevăzute la antrenare (split grupat), ca scorul să nu măsoare doar memorarea șabloanelor; pentru timpul de rezolvare, acoperirea empirică a intervalului.
- `GET /metrici` în serviciul ML returnează fișierul. Backendul îl expune la `GET /api/ml/metrici`.

### 8.8 Integrarea cu backendul

- Clientul `MlClient` din backend folosește `RestClient` cu timeout de conectare de 500 ms și de citire de 2 secunde (reantrenarea are un client separat, cu 120 de secunde). Configurarea e sub `resq.ml` (`base-url`, `token`, `connect-timeout`, `read-timeout`, `reantrenare-timeout`).
- Serviciul ML este intern: nu are port publicat în Docker Compose, iar toate endpoint-urile în afară de `/health` cer antetul `X-Internal-Token` cu valoarea din `ML_INTERNAL_TOKEN` (aceeași variabilă la backend și la ML). Documentația FastAPI (`/docs`) e oprită, cu excepția `ML_ENABLE_DOCS=true`.
- Listele trimise la ML au limite (stocuri ≤ 2000, cereri ≤ 500, corecturi ≤ 5000); valorile NaN/infinit sunt respinse cu 422.
- Dacă serviciul ML nu răspunde, aplicația continuă: câmpurile `*Ml` rămân `null`, prognoza lipsește, duplicatele nu se detectează. Se scrie un warning în log, nu se aruncă eroare către utilizator.
- `GET /health` în serviciul ML (`status`: `ok` sau `degraded`). Backendul îl poate folosi ca să afișeze în dashboard dacă ML e activ.
- Teste pytest pentru fiecare endpoint și un test de backend care verifică funcționarea fără ML (`MlClient` mock-uit să arunce excepție).

## 9. Integrare continuă (GitHub Actions)

Fișierul `.github/workflows/ci.yml` rulează la fiecare push și la fiecare pull request, cu trei joburi în paralel:

- **backend:** Java 21, `mvn -B verify` (compilare, teste, migrări Flyway pe H2);
- **frontend:** Node LTS, `npm ci`, `npm run lint`, `npm test` (Vitest), `npm run build`;
- **ml:** Python 3.11, `pip install -r requirements.txt`, antrenare rapidă pe un set mic de date simulate, `pytest`.

Workflow-ul rulează cu permisiuni minime (`permissions: contents: read`). Dependențele Maven, npm și pip se păstrează în cache între rulări. Branch-ul `main` se protejează în GitHub: un pull request se poate uni doar dacă toate cele trei joburi trec. README-ul afișează badge-ul de status al CI.

## 10. Etape de implementare

Lucrează **etapă cu etapă**. La finalul fiecărei etape: codul compilează, testele trec, CI e verde, iar aplicația pornește. Oprește-te după fiecare etapă și rezumă ce s-a făcut înainte de a trece mai departe.

1. **Fundația.** Structura monorepo, Maven, Docker Compose cu PostgreSQL, migrarea Flyway inițială, toate entitățile, enumerările și repository-urile, datele inițiale, workflow-ul CI (cu joburile frontend și ml deocamdată doar ca schelet).
   Gata când: `docker compose up db backend` pornește, Flyway creează tabelele, Hibernate validează schema, datele inițiale apar în bază, iar CI trece pe GitHub.
2. **Logica de bază.** CRUD pentru adăposturi, stocuri cu mișcări, cereri de ajutor (inclusiv `ResursaCeruta`, codul de urmărire și codul de confirmare), excepțiile și handler-ul global, validarea, Swagger.
   Gata când: toate operațiile merg din Swagger și au teste.
3. **Logica principală.** Scorul și coada, alocarea (propunere și confirmare), ciclul de viață cerere/misiune cu finalizarea pe cod, alertele de prag, securitatea JWT pe roluri, limita de rată, captcha, jurnalul de audit.
   Gata când: testele pentru scor, alocare, accesul pe roluri, confirmarea cu cod, limita de rată și audit trec, inclusiv cazurile de eșec.
4. **Frontend.** Toate ecranele din 7.1 (fără Modele ML), legate de API, cu harta, autentificarea și modul offline pentru voluntari.
   Gata când: fluxul complet merge din browser: cetățeanul trimite cererea, coordonatorul alocă, voluntarul finalizează cu codul, cetățeanul vede REZOLVATA. Finalizarea merge și cu rețeaua oprită din DevTools, apoi se sincronizează la reconectare.
5. **Serviciul ML.** Generatorul de date, antrenarea celor patru modele, metricile, endpoint-urile FastAPI, `MlClient`, jobul de prognoză, corecturile și reantrenarea, ecranul de duplicate, ecranul Modele ML și afișarea sugestiilor în frontend.
   Gata când: cele patru funcții apar în interfață, metricile se văd în ecranul Modele ML, o reantrenare cu corecturi funcționează cap-coadă, iar aplicația merge și cu containerul `ml` oprit.
6. **Simulator și finalizare.** Simulatorul de scenarii, rapoartele și exportul CSV, polling-ul, README cu instrucțiuni de pornire, conturi de test, comanda pentru demonstrație și mențiunea despre datele simulate.
   Gata când: un scenariu rulat cu simulatorul produce cereri, duplicate, alocări și alerte vizibile live în dashboard.

## 11. Simulatorul de scenarii

Script Python în `simulator/`, folosit la demonstrații. Joacă rolul cetățenilor și, opțional, al voluntarilor, prin API-ul real al aplicației.

```
python simulator/ruleaza.py --scenariu inundatie --judet GL --durata 10 --rata 6
```

- `--scenariu`: `inundatie`, `cutremur` sau `incendiu`. Fiecare are fișierul lui de configurare (`scenarii/inundatie.yaml`) cu distribuția nivelurilor de urgență, resursele cerute tipic, șabloanele de descriere și zona afectată (centru și rază).
- `--judet`, `--durata` (minute), `--rata` (cereri pe minut, cu variație aleatoare).
- Cererile se generează în jurul centrului zonei, cu nivelul de urgență și resursele luate din configurarea scenariului.
- Aproximativ 10% din cereri sunt duplicate intenționate (aceeași zonă, descriere reformulată, același nivel de urgență), ca detectarea duplicatelor să aibă ce găsi.
- Opțiunea `--voluntari` simulează și voluntarii: se autentifică cu conturile de test, pornesc și finalizează misiunile alocate după un timp aleator, cu codul de confirmare corect.
- La sfârșit, scriptul afișează un rezumat: cereri trimise, duplicate generate, cereri rezolvate.
- Rulează pe backendul pornit cu profilul `demo` (fără limită de rată și captcha, vezi 6.11). Scriptul verifică profilul înainte de a începe (o cerere fără captcha către un județ inexistent, care nu salvează nimic) și, dacă backendul nu e în `demo`, se oprește cu un mesaj clar.
- Voluntarii simulați finalizează doar misiunile ale căror coduri le cunosc (cele create de simulator), ca să nu blocheze misiuni reale cu coduri greșite.
- Seed fix opțional (`--seed`), ca demonstrația să se poată repeta identic.

## 12. Concepte Java care trebuie să apară în cod

| Concept | Unde |
|---|---|
| Încapsulare | atribute private, getteri și setteri expliciți; `parolaCriptata` fără getter public |
| Moștenire | `Apa`, `Aliment`, `Medicament`, `ArticolIgiena` extind `Resursa` |
| Clasă abstractă și `sealed` (Java 21) | `Resursa` (`sealed ... permits Apa, Aliment, Medicament, ArticolIgiena`), cu `estePerisabila()` abstractă și pattern matching exhaustiv în `switch` fără `default` |
| Interfețe | `Alocabil` (implementată de `Resursa` și `Voluntar`), `Raportabil` (entitățile din rapoarte), repository-urile |
| Polimorfism | `StocService` tratează orice `Resursa` la fel; subclasele suprascriu reguli (`@Override`), de exemplu perisabilitatea și pragul implicit |
| Supraîncărcare | mai mulți constructori pentru `CerereAjutor` și `Adapost` |
| Enumerări și pattern State | toate din 6.2, cu câmpuri și automate de tranziții (`NivelUrgenta.pondere`, `StatusCerere.poateTreceIn`, `StatusMisiune.poateTreceIn`) |
| `record` și serializare | DTO-uri imutabile (`CaptchaDto`, `EroareDto`, `NivelRequest`, `DisponibilitateRequest`, `AlocareRequest`, `ResursaDto`) ca `record ... implements Serializable`, transformate în JSON |
| Adnotare proprie și AOP | `@Auditat` (`RetentionPolicy.RUNTIME`) și `AuditAspect` (`@AfterReturning`) în aceeași tranzacție cu operația auditată |
| Idempotență, concurență și i18n | `IdempotentaCerereService` (`Idempotency-Key` cu cheie unică, tranzacții `REQUIRES_NEW`, expirare 24h și test pe 5 fire concurente); `I18nConfig` (`MessageSource` + `AcceptHeaderLocaleResolver` RO/EN/UK-UA/HU) |
| Colecții | `PriorityQueue` pentru coadă, `HashMap` pentru stocurile pe județe în rapoarte, `ConcurrentHashMap` și `Deque` în `RateLimiter`, `List` pentru voluntari și misiuni, `Set` pentru abilități |
| Iterator | eliminarea cererilor rezolvate din coadă în timpul parcurgerii, cu `Iterator.remove()` |
| Excepții proprii | cele din 6.10 |
| Expresii regulate | telefon și email |
| `java.time` | `LocalDateTime`, `Duration` pentru timpul de așteptare, `DateTimeFormatter` în rapoarte |
| Fișiere și fluxuri | exportul CSV cu `BufferedWriter` |
| Bean și serializare | DTO-urile implementează `Serializable` și se transformă în JSON |
| `static` și `final` | `PondereScor`, `GeoUtil`, pragurile implicite |
| Pachete | structura din 6.1 |

Codul trebuie să fie ușor de explicat la prezentare: metode scurte, nume clare, comentarii doar unde logica nu e evidentă.

## 13. Reguli de lucru

- Un branch pe funcționalitate (`feature/coada-prioritate`, `feature/ml-urgenta` etc.), commit-uri mici cu mesaje clare.
- Nu adăuga biblioteci în afara celor din secțiunea 4 fără să întrebi.
- Nu schimba modelul de date sau endpoint-urile față de acest fișier fără să întrebi. Dacă o schimbare e necesară, actualizează și acest fișier.
- Fără secrete în cod: parole de bază de date și secretul JWT vin din `.env` (cu un `.env.example` în repo).

## 14. Extinderi după versiunea de bază (nu se implementează acum)

- notificări în timp real prin WebSocket, în locul polling-ului;
- SMS sau email către voluntari la alocare;
- preluarea avertizărilor meteo publice pentru pregătirea stocurilor;
- transfer automat de stoc între adăposturi;
- căutarea adăposturilor și voluntarilor în județele vecine când județul nu are resurse;
- aplicație mobilă pentru voluntari, cu navigare;
- istoric al intervențiilor pe hartă.
