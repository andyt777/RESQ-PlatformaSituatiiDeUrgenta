# ResQ

![CI](https://github.com/OWNER/resq/actions/workflows/ci.yml/badge.svg)

Aplicație web pentru coordonarea resurselor în situații de urgență (adăposturi, stocuri, voluntari, cereri de ajutor).
Proiect semestrial Java — UPB, FIIR. Specificația completă: [SPEC.md](SPEC.md).

> **Stare:** Etapa 2 (Logica de bază) — CRUD adăposturi, stocuri cu mișcări, cereri de ajutor cu cod de urmărire și cod de confirmare, validare, erori uniforme, Swagger. Securitatea JWT, coada și alocarea vin în Etapa 3.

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

Backend-ul ascultă pe `http://localhost:8080`. Documentația interactivă a API-ului (Swagger) este la
`http://localhost:8080/swagger-ui.html`.

### Endpoint-uri disponibile (Etapa 2)

| Metodă | Endpoint | Ce face |
|---|---|---|
| GET | `/api/adaposturi?judet=GL` | listează adăposturile (opțional pe județ) |
| GET | `/api/adaposturi/{id}` | detaliile unui adăpost |
| POST / PUT | `/api/adaposturi`, `/api/adaposturi/{id}` | adaugă / editează (un adăpost nou primește stocuri goale pentru fiecare resursă) |
| GET | `/api/adaposturi/{id}/stocuri` | stocurile adăpostului |
| POST / GET | `/api/stocuri/{id}/miscari` | înregistrează o intrare/ieșire; istoricul |
| POST | `/api/cereri` | cererea cetățeanului → cod de urmărire + cod de confirmare |
| GET | `/api/cereri/{cod}` | statusul public al cererii |

Erorile au mereu forma `{ "eroare": "...", "mesaj": "...", "timestamp": "..." }`
(400 validare, 404 inexistent, 409 conflict de reguli, 429 prea multe cereri).

> Până la Etapa 3 endpoint-urile nu cer autentificare, iar mișcările de stoc sunt atribuite primului coordonator din bază.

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
