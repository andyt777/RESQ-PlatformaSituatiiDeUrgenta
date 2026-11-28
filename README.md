# ResQ

[![CI](https://github.com/andyt777/RESQ-PlatformaSituatiiDeUrgenta/actions/workflows/ci.yml/badge.svg)](https://github.com/andyt777/RESQ-PlatformaSituatiiDeUrgenta/actions/workflows/ci.yml)

Aplicație web pentru coordonarea resurselor în situații de urgență (adăposturi, stocuri, voluntari, cereri de ajutor).
Proiect semestrial Java — UPB, FIIR. Specificația completă: [SPEC.md](SPEC.md).

> **Stare:** Etapa 3 (Logica principală) — backend complet pentru fluxul de bază: autentificare JWT pe roluri, coada după scor, alocarea, ciclul de viață al misiunii cu finalizare pe cod, alerte, limită de rată, captcha, jurnal de audit. Frontend-ul vine în Etapa 4.

## Structură

```
resq/
├── backend/        Java 21, Spring Boot 3.5, Maven, PostgreSQL + Flyway
├── frontend/       (Etapa 4) React + TypeScript, Vite
├── ml-service/     (Etapa 5) Python, FastAPI, scikit-learn
├── simulator/      (Etapa 6) scriptul de scenarii
└── docker-compose.yml
```

## Pornire

1. Copiază configurarea și completează valorile (parola bazei, secretul JWT):
   ```bash
   cp .env.example .env
   ```
2. Pornește baza de date și backend-ul:
   ```bash
   docker compose up --build db backend
   ```
   Flyway creează schema la prima pornire, iar în profilul `dev` se încarcă datele de test.

> **Profilul se alege explicit** (`SPRING_PROFILES_ACTIVE` din `.env`: `dev` sau `demo`). Nu există profil implicit,
> pentru că `dev` și `demo` creează conturi cu parolele publice de mai jos: nu le porni pe o mașină accesibilă din rețea.
> Fără profil, aplicația pornește fără date de test și cere obligatoriu `JWT_SECRET`.

Backend-ul ascultă pe `http://localhost:8080`. Documentația interactivă a API-ului (Swagger) este la
`http://localhost:8080/swagger-ui.html`.

### Autentificare

`POST /api/auth/login` cu `{"email": "...", "parola": "..."}` întoarce un JWT. Celelalte cereri îl trimit în antetul
`Authorization: Bearer <token>`. În Swagger: butonul **Authorize**, apoi lipești tokenul.

Secretul JWT vine din `JWT_SECRET` (minim 32 de caractere). Doar în profilul `dev`, dacă lipsește, se generează unul
temporar la pornire (tokenurile nu mai sunt valide după o repornire).

### Endpoint-uri

Lista completă, cu rolurile, este în [SPEC.md, secțiunea 6.8](SPEC.md) și în Swagger. Pe scurt:

| Cine | Ce poate face |
|---|---|
| public | `POST /api/cereri` (cu captcha), `GET /api/cereri/{cod}`, `GET /api/captcha`, `GET /api/judete`, `GET /api/resurse`, `POST /api/auth/login` |
| COORDONATOR | coada (`GET /api/cereri/coada`), nivel, alocare (propunere + confirmare), duplicate, stocuri și mișcări, alerte, deblocarea / finalizarea manuală a misiunilor |
| VOLUNTAR | misiunile proprii, pornire, finalizare cu codul de confirmare, disponibilitate |
| ADMIN | conturi, județe, adăposturi, jurnalul de audit (`GET /api/admin/audit`, filtrabil și paginat) |

Erorile au mereu forma `{ "eroare": "...", "mesaj": "...", "timestamp": "..." }`
(400 validare, 401 neautentificat, 403 rol nepermis, 404 inexistent, 409 conflict de reguli, 429 prea multe cereri).

### Protecția formularului public

- **Limită de rată pe IP:** 5 cereri / 10 minute la `POST /api/cereri`; limite proprii pentru urmărire, captcha și login.
- **Captcha aritmetic propriu:** valabil 5 minute, o singură folosire.
- **Câmp capcană** (`website`), ascuns în formular.
- În profilul `demo` limita și captcha-ul sunt oprite, pentru simulator (`application-demo.yml`).

### Teste

```bash
cd backend
mvn verify
```

Testele rulează pe H2 (modul de compatibilitate PostgreSQL), cu aceleași migrări Flyway: teste unitare (JUnit 5 +
Mockito), teste de controller (MockMvc), accesul pe roluri (401/403), limita de rată (429), concurența pe stocuri și
un flux complet cetățean → coordonator → voluntar, care verifică și că fiecare acțiune auditată ajunge în jurnal.

## Conturi de test (profilurile `dev` și `demo`)

| Rol | Email | Parolă |
|---|---|---|
| ADMIN | admin@resq.ro | `Admin123!` |
| COORDONATOR | coordonator@resq.ro | `Coord123!` |
| VOLUNTAR | voluntar@resq.ro (și voluntar2…voluntar7@resq.ro) | `Volunt123!` |

Cererile de test au codul de confirmare `123456`, ca fluxul de finalizare a misiunii să poată fi demonstrat.
Aceste conturi există doar în datele de test; nu le folosi într-un mediu real.

## Date simulate

Toate datele de antrenare pentru modelele ML sunt **simulate** (generate cu un seed fix), nu provin din situații reale.
