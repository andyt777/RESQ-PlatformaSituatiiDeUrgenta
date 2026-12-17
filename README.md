# ResQ — Platformă de coordonare a resurselor în situații de urgență

[![CI](https://github.com/andyt777/RESQ-PlatformaSituatiiDeUrgenta/actions/workflows/ci.yml/badge.svg)](https://github.com/andyt777/RESQ-PlatformaSituatiiDeUrgenta/actions/workflows/ci.yml)

Aplicație web completă pentru coordonarea resurselor, voluntarilor, spitalelor și partenerilor în situații de urgență (inundații, cutremure, incendii, epidemii, accidente chimice, fluxuri de refugiați).

Proiect semestrial **Programare Java** — UPB, FIIR.
- Specificația tehnică: [SPEC.md](SPEC.md)
- Documentul de pitch: [docs/PITCH.md](docs/PITCH.md)
- Scenariu prezentare live & demo: [docs/SCENARIU_DEMO.md](docs/SCENARIU_DEMO.md)
- Decizii de arhitectură (ADR): `docs/adr/`

> **Stare:** Complet (Etapele 0–8 implementate și verificate) — Java 21 + Spring Boot 3.5 + PostgreSQL/PostGIS/pgvector + Flyway (`V1`–`V16`) + React/TypeScript PWA (TanStack Query, WebCrypto, Leaflet) + FastAPI/scikit-learn ML + Simulator live + CI/CD & securitate.

## Structură

```text
resq/
├── backend/        Java 21, Spring Boot 3.5, Maven, PostgreSQL + Flyway (V1..V16), Actuator, Swagger
├── frontend/       React 18 + TypeScript, Vite, Tailwind CSS, Leaflet, Recharts, TanStack Query, PWA
├── ml-service/     Python 3.11+, FastAPI, scikit-learn (4 modele + reantrenare + metrici)
├── simulator/      Python, simulator de scenarii live (inundatie, cutremur, incendiu)
├── scripts/        Backup + test automat restaurare PostgreSQL, test de încărcare p50/p95
├── docs/           PITCH.md, SCENARIU_DEMO.md, IMPLEMENTARE.md, docs/adr/ADR-001..003
├── Caddyfile       Reverse-proxy HTTPS automat (Let's Encrypt) pentru prezentarea online
├── docker-compose.yml & docker-compose.prod.yml
└── .github/workflows/ci.yml
```

## Pornire completă (Docker Compose)

1. Copiază configurarea și completează `.env` (`POSTGRES_*`, `JWT_SECRET`, `ML_INTERNAL_TOKEN`, `RESQ_ENCRYPTION_KEY`, `SPRING_PROFILES_ACTIVE`):
   ```bash
   cp .env.example .env
   ```
2. Pornește containerele (`db`, `ml`, `backend`, `frontend`):
   ```bash
   docker compose up --build
   ```
   *(Opțional cu Redis pentru scalare multi-instanță: `RESQ_STOCARE=redis docker compose --profile redis up --build`.)*
3. **Deploy online cu HTTPS automat (pentru prezentare de pe telefon):**
   ```bash
   RESQ_DOMAIN=resq.domeniul-tau.ro SPRING_PROFILES_ACTIVE=prod docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d --build
   ```

### Adrese locale
- **Aplicația Web (Frontend PWA):** http://localhost:5173
- **Portal public Info, Nevoi & Siguranță:** http://localhost:5173/informatii
- **Ghid oficial Grivei (offline):** http://localhost:5173/ghid-grivei
- **Design System & Catalog Grivei:** http://localhost:5173/design-system
- **API Backend & Swagger UI:** http://localhost:8080/swagger-ui.html (oprit în `prod`)
- **Observabilitate Actuator:** http://localhost:8080/actuator/health

## Conturi de test (profilurile `dev` și `demo`)

| Rol | Email | Parolă | Ecran principal |
|---|---|---|---|
| `ADMIN` | `admin@resq.ro` | `Admin123!` | `/admin`, `/admin/audit`, `/ml` |
| `COORDONATOR` | `coordonator@resq.ro` | `Coord123!` | `/coordonator`, `/coordonator/harta`, `/coordonator/copilot`, `/coordonator/replay` |
| `VOLUNTAR` | `voluntar@resq.ro` (`voluntar2`…`voluntar7@resq.ro`) | `Volunt123!` | `/voluntar` (PWA offline) |
| `SPITAL` | `spital@resq.ro` | `Spital123!` | `/spital` (paturi/ATI & cereri instituționale) |
| `PARTENER` | `partener@resq.ro` | `Partener123!` | `/partener` (3W ONG & revendicări confidențiale) |
| `INGINER` | `inginer@resq.ro` | `Inginer123!` | `/inginer` (evaluare structurală clădiri & refacere) |

Codul de confirmare pentru cererile preîncărcate de test este **`123456`**.

## Demonstrație live cu simulatorul de scenarii

1. Setează `SPRING_PROFILES_ACTIVE=demo` în `.env` și pornește `docker compose up --build`.
2. Rulează scenariul (inundație, cutremur sau incendiu):
   ```bash
   pip install -r simulator/requirements.txt
   python simulator/ruleaza.py --scenariu cutremur --judet GL --durata 3 --rata 6 --voluntari --seed 42
   ```
3. Urmărește evoluția live pe `/coordonator/harta` și apoi redă întreaga criză time-lapse pe `/coordonator/replay`!

## Funcționalități cheie (Etapele 0–8)

- **Identitate & Accesibilitate (Etapele 0–1):** mascota **Grivei** (5 ipostaze, ton calm în situații critice), font Atkinson Hyperlegible, contrast WCAG AA, 4 limbi (`RO`, `EN`, `UA`, `HU`), mod „Un deget”, idempotență `Idempotency-Key`, raportare pentru altcineva și tur ghidat interactiv.
- **Incidente, Hartă & Coordonator Inteligent (Etapele 2–3):** Factory pe 6 tipuri de incidente, zone de hartă, „Zone tăcute”, Strategy pe tip de incident, **Dijkstra** cu ocolire drum blocat, **Plan B** (județ vecin / 2 adăposturi), loturi **FEFO**, stream **SSE** pe Virtual Threads, căutare `Ctrl+K` și predare tură deterministă.
- **AI prin Grivei & RAG (Etapa 4):** `AsistentLlm` (Claude + rezervă deterministă locală fără cheie API), completare cerere din text/voce, cartonașe oficiale verificate cuvânt cu cuvânt (inclusiv offline), **Copilot RAG** cu citări (pgvector + TF-IDF), lecții post-incident, feedback 👍/👎 și prognoză/transfer stocuri.
- **Voluntari pe teren (Etapa 5):** înscriere publică + aprobare, ture și prag de efort anti-epuizare (forțare auditată), check-in de siguranță „Sunt bine” (fără stocare coordonate GPS, merge offline), livrări fără contact, navigare hărți, notificări prin **Observer + Transactional Outbox** (Push/Email/SMS).
- **Toate tipurile de situații (Etapa 6):** ierarhie `sealed` `FacilitateCritica` (`Spital`, `PunctDistributie`, `CentruTermic`, `PunctIncarcare`), cereri instituționale spitale, „Sunt în siguranță”, persoane dispărute (acces controlat), evaluare structurală clădiri (`INGINER`), registru vulnerabili GDPR, vehicule evacuare, adăposturi pet-friendly + **Check-in QR**, **STOP donații** + promisiuni pe interval orar, **3W ONG** + revendicări cu confidențialitate progresivă, avertizări meteo publice și refacere.
- **Protecția datelor, Operare & Prezentare (Etapele 7–8):** criptare pe câmpuri **AES-256-GCM** cu rotire cheie, **WebCrypto** local în IndexedDB, retenție automată 90 de zile, jurnal de audit cu **lanț SHA-256** verificabil, refresh token în cookie `HttpOnly` + CSRF, interfețe duale **Memorie / Redis**, `X-Correlation-Id` end-to-end + Actuator, TanStack Query + `React.lazy`, **Replay time-lapse** al crizei și **Tur ghidat de Grivei**.

## Date simulate ML

Datele de antrenare pentru modelele ML sunt **simulate** (generate determinist în `ml-service/training/genereaza_date.py`), nu provin din situații reale. Predicțiile apar etichetate explicit ca **Sugestie AI**, iar deciziile finale aparțin coordonatorului.

## Rularea tuturor testelor

```bash
# Backend (Java 21, JUnit 5, ArchUnit, Flyway V1..V16)
cd backend && mvn -B verify

# Frontend (ESLint, Vitest, TypeScript, Vite build + PWA)
cd frontend && npm ci && npm run lint && npm test && npm run build

# Serviciu ML (Python, pytest)
cd ml-service && pip install -r requirements.txt && pytest -v
```
