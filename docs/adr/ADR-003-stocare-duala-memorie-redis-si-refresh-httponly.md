# ADR-003: Interfețe duale Memorie/Redis și Refresh Token în cookie HttpOnly

- **Stare:** Acceptat (Etapa 7)
- **Context:** Pentru rulare pe o singură instanță (dev/demo/CI), stocarea în memorie a limitei de rată și a captcha-ului este zero-dependență. Pentru scalare orizontală (mai multe instanțe de backend), starea trebuie partajată prin Redis. În plus, păstrarea unui JWT cu durată lungă doar în `localStorage` crește expunerea în caz de XSS.
- **Decizie:**
  1. Definim interfețele `StocareRata` și `StocareCaptcha` cu câte două implementări interschimbabile: `Memorie` (implicită) și `Redis` (`resq.stocare=redis`, folosind ZSET sliding-window și `GETDEL` atomic).
  2. În `prod`/`staging`, JWT-ul de acces are valabilitate scurtă (`30m`), iar reînnoirea sesiunii se face prin `POST /api/auth/refresh` folosind un cookie `HttpOnly; SameSite=Strict` (`resq_refresh`, stocat ca hash SHA-256 în `refresh_token`, rotit la fiecare folosire) și protecție CSRF double-submit (`X-Resq-Csrf`).
- **Consecințe:** Compatibilitate deplină cu clienții API/simulator și mediul dev fără Redis, pregătit pentru producție distribuită și securizată HTTPS/HSTS.
