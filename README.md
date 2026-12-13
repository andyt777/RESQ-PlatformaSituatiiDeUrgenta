# ResQ

[![CI](https://github.com/andyt777/RESQ-PlatformaSituatiiDeUrgenta/actions/workflows/ci.yml/badge.svg)](https://github.com/andyt777/RESQ-PlatformaSituatiiDeUrgenta/actions/workflows/ci.yml)

Aplicație web pentru coordonarea resurselor în situații de urgență (inundații, incendii, cutremure): centralizează pe județe adăposturile, stocurile, voluntarii și cererile de ajutor, prioritizează cererile printr-un scor dinamic, propune alocări optime și oferă predicții ML, mod offline PWA pentru voluntari, rapoarte cu export CSV și simulator de scenarii.

Proiect semestrial **Programare Java** — UPB, FIIR. Specificația completă: [SPEC.md](SPEC.md).

> **Stare:** Complet (Etapele 1–6 implementate) — Backend Spring Boot 3, Frontend React + TypeScript PWA, Serviciu ML FastAPI + scikit-learn, Rapoarte & CSV, Simulator de scenarii și CI complet pe GitHub Actions.

## Structură

```text
resq/
├── backend/        Java 21, Spring Boot 3.5, Maven, PostgreSQL + Flyway, Swagger
├── frontend/       React + TypeScript, Vite, Tailwind CSS, Leaflet, Recharts, PWA + IndexedDB
├── ml-service/     Python 3.11+, FastAPI, scikit-learn (4 modele + reantrenare + metrici)
├── simulator/      Python, simulator de scenarii live (inundatie, cutremur, incendiu)
├── .github/workflows/ci.yml
└── docker-compose.yml
```

## Pornire completă (Docker Compose)

1. Copiază configurarea și completează valorile din `.env` (parola bazei, secretul JWT, tokenul intern ML, profilul `dev`, `demo` sau `prod`):
   ```bash
   cp .env.example .env
   ```
   Sau generează direct valori aleatoare (nu se afișează nimic):
   ```bash
   printf 'POSTGRES_DB=resq\nPOSTGRES_USER=resq\nPOSTGRES_PASSWORD=%s\nJWT_SECRET=%s\nSPRING_PROFILES_ACTIVE=dev\nML_INTERNAL_TOKEN=%s\n' \
     "$(openssl rand -hex 16)" "$(openssl rand -base64 48 | tr -d '\n')" "$(openssl rand -hex 32)" > .env
   ```
2. Pornește toate cele 4 containere (`db`, `ml`, `backend`, `frontend`):
   ```bash
   docker compose up --build
   ```
   Flyway creează schema la prima pornire (`V1`–`V7`), în profilurile `dev`/`demo` se încarcă datele de test, iar imaginea `ml` antrenează modelele determinist la build. Modelele (inclusiv versiunile reantrenate) se păstrează în volumul `ml-artifacts`; după o schimbare a codului de antrenare, recreează-l cu `docker compose down && docker volume rm resq_ml-artifacts`.

> **Profilul se alege explicit** (`SPRING_PROFILES_ACTIVE` din `.env`: `dev`, `demo` sau `prod`). Nu există profil implicit,
> pentru că `dev` și `demo` creează conturi cu parole publice de test: nu le porni pe o mașină expusă în rețea.
> `prod` nu încarcă date de test, păstrează limita de rată și captcha-ul și oprește Swagger.

### Adrese locale
- **Aplicația Web (Frontend PWA):** http://localhost:5173
- **API Backend & Swagger UI:** http://localhost:8080/swagger-ui.html (doar pe `127.0.0.1`; dacă portul 8080 e ocupat, setează `BACKEND_PORT=8081` în `.env`)
- **Serviciu ML:** intern, fără port publicat. Backendul îl apelează pe rețeaua Docker cu antetul `X-Internal-Token` (`ML_INTERNAL_TOKEN`).

Frontend-ul (nginx) trimite `/api` mai departe la backend și setează antetele de securitate (CSP, `nosniff`, `Referrer-Policy` etc.); limita de rată folosește IP-ul real al clientului din `X-Forwarded-For`.

*(Aplicația funcționează complet și fără serviciul ML: poți testa oricând cu `docker compose stop ml`.)*

## Conturi de test (profilurile `dev` și `demo`)

| Rol | Email | Parolă |
|---|---|---|
| ADMIN | `admin@resq.ro` | `Admin123!` |
| COORDONATOR | `coordonator@resq.ro` | `Coord123!` |
| VOLUNTAR | `voluntar@resq.ro` (și `voluntar2`…`voluntar7@resq.ro`) | `Volunt123!` |

Cererile preîncărcate de test au codul de confirmare **`123456`**, ca fluxul de finalizare a misiunii să poată fi demonstrat imediat. Aceste conturi există doar în datele de test.

## Demonstrație live cu simulatorul de scenarii

Simulatorul trimite cereri reale prin API-ul backendului (inclusiv ~10% duplicate intenționate) și, cu `--voluntari`, pornește și finalizează misiunile alocate cu codul corect de confirmare.

1. Setează `SPRING_PROFILES_ACTIVE=demo` în `.env` (dezactivează limita de rată și captcha pentru demonstrație) și repornește backend-ul:
   ```bash
   docker compose up --build
   ```
2. Instalează dependențele simulatorului și rulează scenariul:
   ```bash
   pip install -r simulator/requirements.txt
   python simulator/ruleaza.py --scenariu inundatie --judet GL --durata 10 --rata 6 --voluntari --seed 42
   ```
   Scenarii disponibile în `simulator/scenarii/`: `inundatie`, `cutremur`, `incendiu`.
   Deschide dashboard-ul (`http://localhost:5173/coordonator`) ca să urmărești cererile, duplicatele, alocările și alertele actualizându-se live la fiecare 10 secunde.

## Funcționalități cheie

- **Public (`/cerere`, `/urmarire`):** formular pe 4 pași cu hartă Leaflet / GPS, protecție anti-abuz (limită de rată pe IP, captcha aritmetic propriu, câmp capcană `website`), generare cod urmărire (`RQ-XXXXX`) și cod de confirmare (6 cifre, stocat doar BCrypt).
- **Coordonator (`/coordonator`, `/coordonator/coada`, `/coordonator/alocare/:id`, `/coordonator/duplicate`, `/adaposturi`, `/stocuri/:id`, `/rapoarte`):** coadă ordonată dinamic după scor, alocare optimă (distanță Haversine + abilități voluntar), blocări concurente, alerte de prag / epuizare / misiuni blocate, rapoarte Recharts și export CSV scris manual cu `BufferedWriter` și `DateTimeFormatter`.
- **Voluntar PWA offline (`/voluntar`):** aplicație instalabilă (`vite-plugin-pwa`), cache local în IndexedDB (`idb`), pornire și finalizare misiuni cu cod și fără conexiune, sincronizare automată idempotentă (`POST /api/voluntari/sincronizare`) la reconectare, inclusiv pentru acțiunile făcute online. Misiunile din cache rămân vizibile și cu sesiunea expirată, iar datele locale se șterg la deconectare.
- **Admin (`/admin`, `/admin/audit`, `/ml`):** administrare utilizatori/roluri/județe, jurnal de audit imuabil filtrabil și paginat, metrici ML + matrice de confuzie + reantrenare din corecturile coordonatorilor.
- **Autentificare & Securitate:** JWT stateless cu invalidare instantanee la schimbarea parolei/rolului și la deconectare (`versiuneToken`, `POST /api/auth/logout`), autorizare pe roluri (`@PreAuthorize`), export CSV protejat la formula injection, serviciu ML intern cu token, fără secrete în cod.

## Date simulate ML

Toate datele de antrenare pentru modelele de Machine Learning (prognoza consumului de stoc, clasificarea urgenței din text, estimarea timpului de rezolvare și evaluarea detectării duplicatelor) sunt **simulate** (generate determinist cu un seed fix în `ml-service/training/genereaza_date.py`), nu provin din situații reale. Predicțiile apar în interfață etichetate explicit ca **Sugestie AI**, iar deciziile finale aparțin coordonatorului. Metricile (`ml-service/artifacts/metrici.json`) includ și o evaluare a urgenței pe situații nevăzute la antrenare, ca scorul să nu reflecte doar memorarea șabloanelor de text.

## Rularea testelor

```bash
# Backend (Java 21, JUnit 5, Mockito, MockMvc, Flyway pe H2)
cd backend && mvn -B verify

# Frontend (ESLint, Vitest pentru logica offline, TypeScript, Vite build + PWA)
cd frontend && npm ci && npm run lint && npm test && npm run build

# Serviciu ML (Python, antrenare rapidă + pytest)
cd ml-service && pip install -r requirements.txt && python -m training.antreneaza --rapid && pytest -v
```
