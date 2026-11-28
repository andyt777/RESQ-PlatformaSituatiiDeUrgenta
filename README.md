# ResQ

![CI](https://github.com/OWNER/resq/actions/workflows/ci.yml/badge.svg)

Aplicație web pentru coordonarea resurselor în situații de urgență (adăposturi, stocuri, voluntari, cereri de ajutor).
Proiect semestrial Java — UPB, FIIR. Specificația completă: [SPEC.md](SPEC.md).

> **Stare:** Etapa 1 (Fundația) — backend cu modelul de date, migrări Flyway și date inițiale. Frontend-ul, serviciul ML și simulatorul vin în etapele următoare.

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

Backend-ul ascultă pe `http://localhost:8080`.

### Teste

```bash
cd backend
mvn verify
```

Testele rulează pe H2 (modul de compatibilitate PostgreSQL), cu aceleași migrări Flyway.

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
