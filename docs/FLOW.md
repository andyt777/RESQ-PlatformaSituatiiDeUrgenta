# ResQ — cum funcționează aplicația (flow-ul complet)

Document explicativ: ce se întâmplă, pas cu pas, de la momentul în care un cetățean cere ajutor până la livrare,
și ce face fiecare componentă. Regulile exacte sunt în [SPEC.md](../SPEC.md); aici e povestea lor.

---

## 1. Imaginea de ansamblu

ResQ coordonează ajutorul în situații de urgență (inundații, incendii, cutremure). Are **4 componente** care rulează
în Docker și **4 tipuri de utilizatori**.

```mermaid
flowchart LR
    C["👤 Cetățean<br/>(fără cont)"] --> F
    CO["🧭 Coordonator"] --> F
    V["🚐 Voluntar<br/>(telefon, PWA)"] --> F
    A["🛠️ Admin"] --> F
    F["Frontend<br/>React + nginx<br/>:5173"] -- "/api" --> B["Backend<br/>Spring Boot<br/>Java 21"]
    B --> DB[("PostgreSQL<br/>+ Flyway")]
    B -- "X-Internal-Token" --> ML["Serviciul ML<br/>FastAPI + scikit-learn<br/>(intern)"]
```

| Componentă | Rol | De reținut |
|---|---|---|
| **Frontend** (`frontend/`) | interfața pentru toți utilizatorii; nginx servește aplicația și trimite `/api` la backend | e PWA: voluntarul o instalează pe telefon și merge și offline |
| **Backend** (`backend/`) | toată logica: cereri, scor, alocare, stocuri, misiuni, securitate, audit | singurul care vorbește cu baza de date și cu ML-ul |
| **PostgreSQL** | datele; schema se creează doar prin migrări Flyway (`V1`–`V7`) | |
| **Serviciul ML** (`ml-service/`) | 4 modele: urgența din text, timpul de rezolvare, prognoza stocurilor, duplicatele | **opțional**: dacă pică, aplicația merge mai departe, doar fără sugestii |

| Utilizator | Ce face | Ecrane |
|---|---|---|
| **Cetățean** | cere ajutor, urmărește cererea | `/cerere`, `/urmarire` |
| **Coordonator** | prioritizează, alocă, gestionează stocuri și adăposturi, vede rapoarte | `/coordonator`, `/coordonator/coada`, `/coordonator/alocare/:id`, `/coordonator/duplicate`, `/adaposturi`, `/stocuri/:id`, `/rapoarte` |
| **Voluntar** | pornește și finalizează misiuni, inclusiv fără semnal | `/voluntar` |
| **Admin** | conturi, roluri, județe, jurnalul de audit, modelele ML | `/admin`, `/admin/audit`, `/ml` |

---

## 2. Flow-ul principal, pe scurt

Viața unei cereri are 5 stări. Asta e „coloana vertebrală” a aplicației:

```mermaid
stateDiagram-v2
    [*] --> NOUA: cetățeanul trimite cererea
    NOUA --> ALOCATA: coordonatorul confirmă alocarea
    NOUA --> DUPLICAT: coordonatorul o unește cu alta
    ALOCATA --> IN_LIVRARE: voluntarul pornește misiunea
    IN_LIVRARE --> REZOLVATA: voluntarul introduce codul cetățeanului
    REZOLVATA --> [*]
    DUPLICAT --> [*]
```

Orice altă tranziție (de ex. să finalizezi o cerere NOUA) e refuzată cu `409 TranzitieInvalida`.

Pe actori, flow-ul arată așa:

```mermaid
sequenceDiagram
    actor Cet as Cetățean
    participant App as ResQ (backend)
    participant ML as Serviciul ML
    actor Co as Coordonator
    actor Vol as Voluntar

    Cet->>App: trimite cererea (formular + captcha)
    App->>ML: ce urgență sugerezi? cât durează?
    ML-->>App: „CRITIC, ~2h” (sau nimic, dacă ML e oprit)
    App-->>Cet: cod de urmărire RQ-XXXXX + cod de confirmare 6 cifre
    App->>ML: (după salvare) sunt duplicate în județ?
    Co->>App: deschide coada (ordonată după scor)
    Co->>App: cere propunerea de alocare
    App-->>Co: adăpostul cel mai apropiat cu stoc + voluntar potrivit
    Co->>App: confirmă alocarea
    App-->>Vol: misiune nouă (o vede în /voluntar)
    Vol->>App: pornește misiunea
    Vol->>Cet: ajunge cu resursele
    Cet->>Vol: îi dă codul de confirmare
    Vol->>App: finalizează cu codul
    App-->>Cet: cererea apare REZOLVATA la urmărire
```

---

## 3. Pasul 1 — Cetățeanul cere ajutor (`/cerere`)

Formular pe 4 pași, gândit pentru telefon:

1. **Problema** — descrierea liberă („Apa crește în curte, suntem blocați la etaj cu doi copii”).
2. **Locația** — punct pe hartă sau GPS-ul telefonului; județul.
3. **Persoanele** — câte sunt, dacă sunt vulnerabili (copii, vârstnici) sau răniți.
4. **Resursele** — apă, alimente, medicamente, igienă, cu cantități; apoi captcha-ul.

Ce se întâmplă în backend la trimitere (`POST /api/cereri`):

```mermaid
flowchart TD
    A[Cerere primită] --> B{Limită de rată pe IP<br/>5 cereri / 10 min}
    B -- depășită --> X1[429]
    B -- ok --> C{Captcha corect?<br/>câmp capcană gol?}
    C -- nu --> X2[400 / respins tăcut]
    C -- da --> D[Apel ML: urgență sugerată + timp estimat<br/>timeout 2s, în afara tranzacției]
    D --> E[Generează codul de urmărire RQ-XXXXX<br/>și codul de confirmare 6 cifre, salvat doar BCrypt]
    E --> F[(Salvează cererea: status NOUA)]
    F --> G[După commit: detectarea duplicatelor în județ]
    F --> H[Răspuns: cele două coduri]
```

**Cele două coduri sunt diferite, și asta contează:**

- **Codul de urmărire** (`RQ-7K3P9`) — public, cu el cetățeanul vede statusul la `/urmarire`.
- **Codul de confirmare** (6 cifre) — secret, apare **o singură dată**. Cetățeanul i-l dă voluntarului doar când
  primește efectiv ajutorul. E dovada livrării. Pe server e salvat doar ca hash BCrypt, deci nimeni nu-l mai poate
  citi, nici adminul.

**Protecția formularului public:** limită de rată pe IP, captcha aritmetic propriu (valabil 5 minute, o singură
folosire) și un câmp ascuns „capcană” pe care doar boții îl completează.

---

## 4. Pasul 2 — ML-ul dă sugestii (în fundal)

ML-ul **nu decide nimic**, doar sugerează. Deciziile sunt ale coordonatorului. În interfață sugestiile apar marcate
„Sugestie AI”.

| Model | Când rulează | Ce produce | Unde se vede |
|---|---|---|---|
| **Urgența din text** (TF-IDF + regresie logistică) | la trimiterea cererii | nivel sugerat, încredere, cuvintele cheie | în coadă, lângă nivelul declarat |
| **Timpul de rezolvare** (Random Forest) | la trimiterea cererii | „~2 ore”, cu interval | la cetățean (urmărire) și în coadă |
| **Duplicatele** (DBSCAN pe spațiu + timp, apoi similaritatea textului) | după salvarea fiecărei cereri | grupuri de cereri care par aceeași situație | `/coordonator/duplicate` |
| **Prognoza stocurilor** (Gradient Boosting) | o dată pe oră | câte zile mai ajunge fiecare resursă | la adăposturi; alertă dacă < 2 zile |

**Dacă ML-ul e oprit**, aplicația merge normal: câmpurile de sugestie rămân goale, nu se detectează duplicate și
nu există prognoze. Poți testa cu `docker compose stop ml`.

---

## 5. Pasul 3 — Coordonatorul prioritizează (`/coordonator/coada`)

Coada conține doar cererile NOUA, ordonate după un **scor recalculat la fiecare citire**:

```
scor = 100·N + 5·min(P, 20) + 30·V + T/10
```

| Termen | Ce înseamnă | Exemplu |
|---|---|---|
| `N` | nivelul de urgență: CRITIC=4, RIDICAT=3, MEDIU=2, SCAZUT=1 | CRITIC → 400 |
| `P` | numărul de persoane (plafonat la 20) | 3 persoane → 15 |
| `V` | 1 dacă sunt vulnerabili sau răniți | da → 30 |
| `T` | minutele de așteptare | 20 min → 2 |

Exemplu: o cerere CRITIC, 3 persoane, cu un rănit, trimisă acum 20 de minute → `400 + 15 + 30 + 2 = 447`.

Ce trebuie înțeles:

- **Urgența domină intenționat.** O cerere SCAZUT trebuie să aștepte ~50 de ore ca să treacă de o CRITIC nouă.
- **Așteptarea crește încet scorul**, ca nicio cerere să nu rămână uitată la nesfârșit.
- **Nivelul sugerat de ML nu schimbă scorul automat.** Coordonatorul îl vede și, dacă e de acord, schimbă manual
  nivelul (`PUT /api/cereri/{id}/nivel`). Când coordonatorul alege alt nivel decât ML-ul, se salvează o
  **corectură** — un exemplu real din care ML-ul învață mai târziu (pasul 10).

Tot aici, coordonatorul rezolvă **duplicatele** (`/coordonator/duplicate`): vede cererile din grup una lângă alta și
fie le unește (alege una reprezentativă, celelalte devin DUPLICAT), fie respinge grupul. Respingerea e definitivă:
aceleași perechi nu mai sunt propuse.

**Dashboard-ul** (`/coordonator`) dă imaginea de ansamblu: cereri active și critice, adăposturi aproape pline,
alerte, plus harta județului. Se actualizează automat la 10 secunde.

---

## 6. Pasul 4 — Alocarea (`/coordonator/alocare/:id`)

Alocarea are două etape: **propunere** (nu salvează nimic) și **confirmare** (salvează tot, atomic).

```mermaid
flowchart TD
    P[Coordonatorul cere propunerea] --> A1[Adăposturile din același județ<br/>care au stoc pentru TOATE resursele cerute]
    A1 --> A2[Cel mai apropiat de cerere<br/>distanța Haversine]
    A2 --> A3[Un voluntar disponibil din județ<br/>cu PRIM_AJUTOR dacă sunt răniți<br/>preferat cel cu cele mai puține misiuni]
    A3 --> PR[Propunerea: adăpost + distanță + voluntar]
    PR --> D{Coordonatorul}
    D -- schimbă adăpostul sau voluntarul --> PR
    D -- confirmă --> T

    subgraph T[O singură tranzacție]
        T1[Scade stocul + mișcări IESIRE] --> T2[Creează misiunea ACTIVA]
        T2 --> T3[Voluntarul devine indisponibil]
        T3 --> T4[Cererea devine ALOCATA]
        T4 --> T5[Verifică pragurile de stoc → alerte]
    end
```

Dacă nu există adăpost cu stoc suficient sau voluntar potrivit, răspunsul e `409` cu motivul, iar cererea rămâne
NOUA în coadă. Doi coordonatori care alocă simultan nu pot consuma același stoc de două ori: alocarea folosește
blocări în baza de date.

---

## 7. Pasul 5 — Voluntarul livrează (`/voluntar`)

Voluntarul vede misiunile lui, cu adresa și resursele. Are două acțiuni:

1. **Pornire** → misiunea și cererea trec în `IN_LIVRARE`.
2. **Finalizare cu codul de confirmare** primit de la cetățean → `REZOLVATA`, voluntarul redevine disponibil.

**Protecția codului:**

- un cod greșit crește un contor și apare în jurnalul de audit;
- după **5 coduri greșite**, misiunea se blochează și coordonatorul primește alerta `MISIUNE_BLOCATA`;
- coordonatorul o poate debloca sau o poate finaliza manual, cu un motiv obligatoriu (de ex. cetățeanul și-a pierdut
  codul). Ambele acțiuni se auditează.

---

## 8. Modul offline al voluntarului (PWA)

Voluntarii lucrează des fără semnal (inundații, zone rurale). Aplicația e construită pentru asta:

```mermaid
sequenceDiagram
    actor Vol as Voluntar
    participant Tel as Telefon (IndexedDB)
    participant App as Backend

    Note over Vol,Tel: fără semnal
    Vol->>Tel: pornește misiunea / finalizează cu codul
    Tel->>Tel: pune acțiunea în coadă, cu un id unic generat pe telefon
    Note over Vol,App: revine semnalul (evenimentul „online”)
    Tel->>App: POST /voluntari/sincronizare (acțiunile, în ordine)
    App->>App: pentru fiecare: deja procesată? → răspunde la fel, nu o repetă
    App-->>Tel: rezultat pe acțiune (succes / cod greșit / conflict temporar)
    Tel-->>Vol: arată rezultatele; acțiunile reușite ies din coadă
```

Idei cheie:

- **Toate acțiunile trec prin coadă**, și online, și offline. Așa un timeout nu poate duce la o acțiune dublată.
- **Idempotență:** fiecare acțiune are un id unic. Dacă telefonul o retrimite (de două ori, chiar simultan), backendul
  o execută o singură dată.
- Misiunile se păstrează local și se văd **chiar și cu sesiunea expirată**, cât timp nu e semnal.
- La deconectare, datele locale (adrese, descrieri) se șterg de pe telefon.

---

## 9. Stocuri, adăposturi și alerte

- **Adăposturi** (`/adaposturi`): capacitate, ocupare, stocurile fiecărei resurse și zilele rămase din prognoza ML.
- **Stocuri** (`/stocuri/:id`): donațiile intră ca mișcări `INTRARE`, distribuirile ca `IESIRE`. O ieșire mai mare
  decât stocul e refuzată.
- **Alerte** (clopoțelul din antet, actualizat la 10 secunde):

| Alertă | Când apare |
|---|---|
| `STOC_SUB_PRAG` | după o mișcare, stocul a scăzut sub pragul resursei |
| `PROGNOZA_EPUIZARE` | jobul orar: prognoza ML spune că stocul ajunge mai puțin de 2 zile |
| `MISIUNE_BLOCATA` | 5 coduri de confirmare greșite pe o misiune |

---

## 10. ML-ul învață din coordonatori (`/ml`)

```mermaid
flowchart LR
    A[Coordonatorul schimbă nivelul<br/>altfel decât a sugerat ML] --> B[(Corectură salvată)]
    B --> C[Adminul apasă „Reantrenează”]
    C --> D[ML reantrenează: date simulate<br/>+ corecturi cu pondere 3]
    D --> E{F1 macro pe același set de test<br/>a scăzut?}
    E -- nu --> F[Modelul nou devine activ<br/>versiune nouă, corecturile marcate folosite]
    E -- da --> G[Se păstrează modelul vechi<br/>răspunsul spune de ce]
```

Pagina `/ml` arată metricile fiecărui model comparate cu o variantă de bază simplă (ca să se vadă cât aduce modelul în
plus), matricea de confuzie pentru urgență și numărul de corecturi nefolosite. Toate datele de antrenare sunt
**simulate**, generate cu un seed fix.

---

## 11. Rapoarte și audit

- **Rapoarte** (`/rapoarte`): pentru un județ și o perioadă de cel mult 366 de zile — cereri primite și rezolvate,
  timpul mediu de rezolvare, resursele distribuite pe tip, ocuparea adăposturilor. Grafice și export CSV scris manual
  (`BufferedWriter`), protejat la formula injection pentru Excel.
- **Jurnalul de audit** (`/admin/audit`): fiecare acțiune importantă (alocare, mișcare de stoc, schimbare de nivel,
  unire de duplicate, coduri greșite, deblocări, reantrenări, deconectări) se înregistrează cu cine, ce, când și
  detaliile înainte/după. Jurnalul nu poate fi modificat sau șters.

---

## 12. Securitatea, transversal

| Mecanism | Ce protejează |
|---|---|
| JWT pe roluri (`ADMIN`, `COORDONATOR`, `VOLUNTAR`) + `@PreAuthorize` | fiecare endpoint e permis doar rolurilor potrivite |
| `versiuneToken` | la schimbarea parolei/rolului sau la deconectare, tokenurile vechi devin invalide imediat |
| Limită de rată pe IP (IP-ul real, din spatele nginx) | formularul public, login-ul, urmărirea, captcha-ul |
| Cod de confirmare BCrypt + blocare după 5 încercări | dovada livrării nu poate fi ghicită |
| Token intern `X-Internal-Token`, ML fără port public | nimeni din afară nu poate reantrena sau „otrăvi” modelele |
| Antete de securitate în nginx (CSP etc.) | atacuri XSS, clickjacking |
| Profilul `prod` | fără conturi de test, fără Swagger, cu toate protecțiile pornite |

---

## 13. Simulatorul de scenarii (pentru demonstrații)

`python simulator/ruleaza.py --scenariu inundatie --judet GL --durata 10 --rata 6 --voluntari --seed 42`

Joacă rolul cetățenilor (cereri reale prin API, cu ~10% duplicate intenționate) și, cu `--voluntari`, al voluntarilor
care pornesc și finalizează misiunile. Rulează doar pe profilul `demo` (fără captcha și limită de rată). În timpul
rulării, dashboard-ul coordonatorului se umple live.

---

## 14. Unde se vor lega ideile noi (pentru MD-ul de implementare)

Ideile păstrate în discuție, puse pe pasul din flow pe care îl îmbunătățesc:

| Pas din flow | Idei |
|---|---|
| Identitate, peste tot | mascota **Grivei** (câine de salvare, vocea sugestiilor AI), logo nou, paleta portocaliu reflectorizant + bleumarin (roșul doar pentru CRITIC), fontul Atkinson Hyperlegible, mod întunecat „dispecerat”, animații cu urme de lăbuțe |
| 1 — Animația cu Grivei în formular | (a) în timpul celor 4 pași, Grivei merge discret pe bara de progres cu urme de lăbuțe; (b) la trimitere (~1,5 s), prinde cererea și pornește în fugă: „Grivei a pornit cu cererea ta”; (c) pe confirmare se așază calm lângă bilet și coduri: „Am primit cererea. Păstrează codul de confirmare și dă-l doar voluntarului”; (d) fără semnal: stă cu urechile ciulite, „Fără semnal — cererea e salvată și pleacă automat”, apoi pornește la revenirea semnalului; (e) la eroare își înclină capul, fără alarmă. Reguli: codurile apar imediat, animația nu le întârzie; SVG + CSS, fără biblioteci noi; static când sistemul cere „reduce animațiile”. |
| 1 — Banner 112 | pe formularul cetățeanului, vizibil de la primul pas: „Pericol imediat de viață? Sună la 112” (link `tel:112`). ResQ nu înlocuiește 112: acoperă perioada de după primul impact (blocați, evacuați, fără apă/hrană) |
| 1 — Cetățeanul cere ajutor | formular multilingv (RO/EN/UA/HU), mod „un deget”; **bilet salvabil** (PNG cu codul de urmărire + QR spre „Pe urme”) și codul păstrat în `localStorage` → banner „Cererea ta activă”; **trimitere offline** a cererii, care pleacă automat la revenirea semnalului (de rezolvat: captcha-ul cere server) |
| 2 — ML | câinele „doarme” când ML-ul e oprit |
| 3 — Coada și duplicatele | „De ce e pe locul 1?” (explicarea scorului), câinele „adulmecă” duplicatele (ce i-a dat de bănuit) |
| 4 — Alocarea | **Plan B la lipsa de stoc**: căutare în județele vecine (Haversine) și împărțirea cererii între două adăposturi (cere o schimbare de model: misiune cu mai multe ridicări); **„De ce adăpostul X și voluntarul Y?”** — etichete scurte cu motivele propunerii |
| 5 — Livrarea | butonul „Navighează” pentru voluntar; codul de confirmare existent făcut mai vizibil ca legătură cetățean ↔ voluntar (fără „livrat fără confirmare” la voluntar — rămâne doar finalizarea manuală a coordonatorului, cu motiv) |
| Urmărire (`/urmarire`) | „Pe urme” — traseul cererii ca urme de lăbuțe |
| 9 — Adăposturi | check-in cu QR la intrarea în adăpost; **estimare de epuizare în ore** („Apă: ~4 ore la ritmul actual”) din rata ieșirilor recente, fără ML — și varianta de rezervă când ML-ul e oprit |
| Dashboard și demonstrații | Replay al crizei pe hartă, hartă termică, tur ghidat de câine |
| Harta incidentelor (doar COORDONATOR) | pagină dedicată pe tot ecranul cu toate cererile (și cele rezolvate); filtre după stare, nivel, perioadă și resursă; gruparea punctelor apropiate (clustering); panou lateral cu detaliile cererii și acțiuni rapide (alocă, vezi duplicatele); **conceptul nou de Incident** — evenimentul mare (ex. „Inundația din Galați, 14 decembrie”) declarat de coordonator cu tip, zonă și perioadă, la care se atașează cererile din zonă; pe hartă apare ca zonă colorată, cu statistici (cereri, rezolvate, durată). Se leagă de Replay (rulează pe un incident), de rapoarte (pe incident) și de simulator (un scenariu creează un incident). Cere o entitate și endpoint-uri noi (schimbare de SPEC). |
| Voluntar — Grivei la final de misiune | la închiderea misiunii Grivei apare `multumit` („Misiune încheiată — 4 persoane au primit apă”); dacă tura e lungă, un mesaj calm despre pauză; **nimic în timpul livrării** |
| Voluntar (`/voluntar`) | **notificări push** prin PWA („Ai o misiune nouă în Galați”), și cu aplicația închisă |
| Coordonator, peste tot | **căutare rapidă (Ctrl+K)** după cod, localitate, adăpost sau voluntar; **scurtături de tastatură** în coadă (`J`/`K` următoarea/precedenta, `A` alocă); **predarea turei**: rezumat automat al ultimelor 8 ore (rezolvate, blocate, stocuri în scădere), „raportat” de Grivei |
| Misiunea (coordonator ↔ voluntar) | **notițe pe cerere/misiune**: mesaje scurte între coordonator și voluntar („poarta e prin spate”) |
| Antet, peste tot | **bara de stare a sistemului**: ML activ (Grivei treaz/adormit), acțiuni offline în așteptare, ultima actualizare |
| AI pentru cetățean (A) | **completare automată din text sau voce**: din „suntem 4, bunicul e rănit, nu mai avem apă” se completează persoanele, rănit/vulnerabil și resursele, iar omul doar confirmă; **traducere automată** a cererilor scrise în altă limbă (UA, HU, EN), cu originalul alături |
| AI pentru coordonator (B) | **copilot de dispecerat** (Grivei vorbește): răspunde la „Ce e cel mai urgent acum?” sau „Unde rămânem fără apă azi?” din datele reale, cu linkuri spre cereri, stocuri și voluntari; doar recomandă, nu execută nimic fără confirmare; **rezumatul turei și al incidentului** în limbaj natural; **explicații în cuvinte** pentru scor, alocare și duplicate |
| RAG agentic și sfaturile lui Grivei | **proceduri** pentru coordonatori din ghidurile oficiale, cu citare; **instrucțiuni pentru cetățeni** din sursa oficială, cuvânt cu cuvânt, cu traduceri verificate, disponibile offline; **lecții din incidentele trecute** din rapoartele post-incident; **Grivei dă sfaturile**: cartonașe cât aștepți ajutorul, sfaturi declanșate de context, „Întreabă-l pe Grivei”, **Rucsacul lui Grivei** (trusa de urgență), sfaturi de siguranță pentru voluntar, lecții și proceduri pentru coordonator. Detalii în [IMPLEMENTARE.md](IMPLEMENTARE.md), Etapa 4 |
| Din platformele reale de dezastre | **3W** (cine face ce și unde) și **revendicarea** cererilor de către ONG-urile partenere, cu adresa deblocată abia după revendicare; **starea de verificare** a cererilor; **„STOP donații”** și **promisiuni de donație pe interval orar**; **zone tăcute** (localități fără niciun semnal); **raportare pentru altcineva**; **FEFO** (întâi ce expiră primul); **limita de efort** și **check-in „Sunt bine”** pentru voluntari. Detalii în [IMPLEMENTARE.md](IMPLEMENTARE.md) |
| ML clasic mai util (C) | **prognoza cererilor pe zone** pentru poziționarea voluntarilor; **sugestii de mutare a stocurilor** între adăposturi (exces în A, lipsă mâine în B); **feedback 👍/👎** pe fiecare sugestie, folosit la reantrenare |
| Protecția datelor, peste tot | **HTTPS obligatoriu** în producție (+ HSTS); **criptare pe câmpuri** (AES-256-GCM, cheie doar din variabilă de mediu) pentru datele sensibile: descrierea, adresa și coordonatele cererii, descrierea din corecturi, telefonul voluntarului — prin `AttributeConverter` JPA, cu plan de rotire a cheii; **criptare locală** a cozii offline și a misiunilor din IndexedDB (WebCrypto, cheie neexportabilă); **retenție**: după 90 de zile de la rezolvare, adresa și descrierea se anonimizează automat, rămân doar statisticile. Nu end-to-end: serverul și ML-ul trebuie să citească cererea ca să o prioritizeze și să o aloce. |
| Folosire reală | **coordonatori pe județ** (fiecare coordonator vede și modifică doar județele lui — necesar pentru mai multe instituții); **înscrierea voluntarilor** printr-un formular public (abilități, zonă, disponibilitate), cu aprobare de la coordonator; **program și ture** pentru voluntari; **SMS pentru cetățeni** fără internet („Voluntarul e în drum”) și **SMS/email către voluntari la alocare** (cost pe mesaj) |
| Timp real și context (din SPEC 14) | **notificări în timp real prin WebSocket** în locul polling-ului la 10 secunde; **avertizări meteo publice** preluate automat, pentru pregătirea stocurilor înaintea unui eveniment |
| Încredere și lege | **pagini legale** (politică de confidențialitate, termeni) și **consimțământ** pe formularul cetățeanului (GDPR); **accesibilitate WCAG AA** (contrast, cititoare de ecran, text mărit, navigare din tastatură) |
| Funcționare stabilă | **teste end-to-end** Playwright pe fluxul cetățean → coordonator → voluntar; **monitorizare** (erori, timpi de răspuns, starea ML-ului, alerte); **backup automat al bazei, cu restaurare testată**; **test de încărcare** cu simulatorul |
| Prezentare | **aplicația online la o adresă publică, cu HTTPS**; **documentul de pitch** (problemă, clienți, model de business, riscuri); **video demo de 2 minute**, ca rezervă |

Direcțiile viitoare din SPEC 14 sunt toate acoperite: WebSocket, SMS/email la voluntari și avertizările meteo apar mai sus; transferul de stoc e acoperit de „sugestii de mutare a stocurilor” (cu confirmare umană, nu automat); județele vecine de Plan B; aplicația mobilă cu navigare de PWA + „Navighează”; istoricul pe hartă de harta incidentelor și Replay.

### Tipuri de situații de urgență

**Poziționare (decisă):** ResQ acoperă faza de **după impact** — provizii, evacuare, adăposturi, spitale, regăsirea
familiilor. Salvarea propriu-zisă (foc, dărâmături, apă, munte, ambulanță) rămâne la profesioniști, prin **112**;
ResQ trimite clar spre 112 și face legătura, dar nu trimite voluntari neinstruiți în intervenții.

**Tipul incidentului configurează aplicația:** la declararea unui incident („Cutremur – București”) se schimbă automat
întrebările din formular, tipurile de resurse, abilitățile cerute voluntarilor și straturile hărții. Configurarea e pe
tip, în fișiere de configurare (ca scenariile simulatorului).

| Tip | Ce face ResQ specific |
|---|---|
| 🌊 Inundații | cerere de **evacuare** ca tip separat; abilități **barcă**, **4x4**; pe hartă **zone inundate** și **drumuri blocate** (alocarea le evită); resurse: saci de nisip, pompe, cizme |
| 🔥 Incendii | **zone de evacuare** marcate pe hartă; familiile rămase fără casă intră direct în fluxul de adăpost; resurse: măști, haine, pături; alertă de vânt/fum din avertizările meteo |
| 🏚️ Cutremure | **„Sunt în siguranță”** (familia se marchează în regulă, ca rudele să o regăsească); **persoane dispărute** (raportare și căutare, acces controlat, nu public); **evaluarea clădirilor** (ingineri marchează sigur/nesigur; adăposturi doar în clădiri sigure); volum mare de cereri și rețea căzută → offline și prioritizare critice; abilități medic, psiholog, inginer structurist |
| ⛰️ Munte | fără salvare montană: ecran „Ești pe munte? Sună la 112 / Salvamont” cu **coordonatele GPS afișate mare**, ca omul să le citească dispecerului (util oriunde cineva nu știe unde e) |
| 🏥 Spitale | **entitate nouă pe hartă**, cu capacitatea declarată (paturi libere, terapie intensivă, stare normal/aglomerat/plin); **spitalele pot cere resurse** ca instituție (generatoare, combustibil, apă, materiale sanitare), cu prioritate separată; **fără date medicale despre pacienți** |
| 🌡️ Caniculă și ger | **centre de răcorire / încălzire** pe hartă, cu program și locuri; vizite de verificare la persoanele vulnerabile izolate |
| ⚡ Pană de curent extinsă | **puncte de încărcare** (telefoane, aparate medicale) și generatoare pe hartă; offline și SMS devin principalul canal |
| 🚰 Lipsă de apă potabilă | **puncte de distribuție** cu program, cantitate disponibilă și cozi |
| ☣️ Accident chimic / industrial | ecran de **adăpostire pe loc** („închide geamurile, nu ieși”) cu instrucțiunile autorităților; zone de excludere pe hartă |
| 🦠 Epidemie / carantină | **livrări fără contact** la persoanele izolate (voluntarul lasă la ușă, confirmarea fără apropiere) |
| 🧳 Val de refugiați | cazare, **traducere** (legat de formularul multilingv și traducerea AI), transport, informații de bază în limba lor |
| 🚆 Accident cu multe victime | **capacitatea spitalelor** în timp real, ca răniții să fie distribuiți, nu duși toți la cel mai apropiat |

### Nevoi comune tuturor tipurilor

| Idee | Ce face |
|---|---|
| **Registrul persoanelor vulnerabile** (cu consimțământ) | vârstnici singuri, oameni dependenți de oxigen sau dializă se înscriu dinainte; la un incident în zona lor, sunt contactați **primii**, fără să aștepte să ceară ei |
| **Puncte de distribuție** | la volum mare, oamenii vin la un punct (program, ce se dă, coadă), în loc de livrare la fiecare ușă |
| **„De ce avem nevoie” public** | lista publică a resurselor care lipsesc, ca donațiile să fie utile (nu haine când lipsește apa); ofertele de donații se potrivesc cu nevoile |
| **Animale** | adăposturi care acceptă animale de companie (mulți refuză evacuarea fără ele); cereri pentru animale |
| **Transport la evacuare** | autobuze și mașini disponibile, locuri libere, potrivire cu cei care nu au cum pleca |
| **Sprijin psihologic** | cereri de sprijin emoțional, voluntari psihologi, linii de ajutor afișate |
| **Anunțuri oficiale publice** | pagină publică cu avertizările autorităților, adăposturile deschise și punctele de distribuție (fără date personale) |
| **Roluri pentru parteneri** | conturi pentru legătura cu ISU (doar citire), spitale și ONG-uri partenere, fiecare cu acces limitat la ce îi trebuie |
| **Faza de refacere** | după criză: evaluarea pagubelor, nevoile de reconstrucție, ajutorul pe termen lung |

### Grivei peste tot

Grivei, identitatea vizuală și AI-ul sunt **sufletul aplicației** și au prioritate egală cu restul. Grivei apare pe
fiecare ecran, cu un rol, nu ca decor: ghidează cetățeanul prin formular și îi duce cererea, îi arată traseul la
urmărire, explică sugestiile AI coordonatorului (scor, alocare, duplicate), „doarme” când ML-ul e oprit, raportează
la predarea turei, îl însoțește pe voluntar pe teren și conduce turul ghidat. Tonul se adaptează contextului: calm pe
ecranele cetățeanului, jucăuș în stările goale și la succes.

### Direcții tehnice Java (materia la care se prezintă proiectul)

Proiectul se prezintă la o materie de **Java**, deci fiecare feature nou se construiește astfel încât să arate
concepte Java clare. Acestea vin **în plus** față de identitate și AI, nu în locul lor.

| Zonă | Ce se adaugă |
|---|---|
| Design patterns | **Strategy** — strategie de alocare și prioritizare pe tip de incident (`StrategieAlocare` cu `AlocareInundatie`, `AlocareCutremur` …); **State** — ciclul de viață al cererii cu tranzițiile permise definite în enum; **Observer** — evenimentele Spring existente (`CerereSalvataEvent`), extinse la notificări; **Factory** — configurarea formularului și a resurselor din tipul incidentului |
| Java modern (21) | `sealed` pe ierarhia `Resursa` + **pattern matching** în `switch`; **records** pentru DTO-uri; **`CompletableFuture`** pentru apelurile ML în paralel (urgență + timp); **virtual threads** pentru notificările în timp real (SSE); **Streams / `Collectors.groupingBy`** în rapoarte, alături de `HashMap` |
| Algoritmi | **Plan B** ca algoritm greedy (împărțirea cererii între cele mai puține adăposturi apropiate); **Dijkstra** pe un graf simplificat de drumuri, cu drumurile blocate excluse |
| Infrastructură | adnotare proprie **`@Auditat`** + **AOP** (auditul se scrie automat, nu manual în fiecare serviciu); **interfață cu două implementări** pentru limita de rată (memorie / Redis); **import CSV** cu `BufferedReader`; **ShedLock** pentru joburile programate |
| AI în Java | backend-ul Java apelează LLM-ul, validează răspunsul structurat și aplică regulile de siguranță (cheia API nu poate sta în browser); în interfață, vocea rămâne Grivei |
| Contract și timp real | tipuri TypeScript generate din OpenAPI; cheie de idempotență la `POST /cereri`; **Server-Sent Events** (`SseEmitter`) în loc de polling, cu polling-ul ca rezervă; outbox pentru notificări |
| Date | **PostGIS** pentru zone (incidente, zone inundate, drumuri blocate) și interogări de proximitate |
| Teste | **Testcontainers** (PostgreSQL real în loc de H2); **ArchUnit** (teste de arhitectură); teste **parametrizate** JUnit 5 pentru scor și tranziții; Playwright end-to-end + `nginx -t` în CI; test de încărcare |
| Calitate și securitate în CI | Dependabot, `npm audit`, `pip-audit`, OWASP dependency-check, CodeQL, Trivy; loguri JSON cu id de corelare; Actuator + metrici; jurnal de audit cu lanț de hash-uri; tokenuri scurte + refresh în cookie `HttpOnly` |
| Frontend | TanStack Query în locul polling-ului manual; încărcarea paginilor la cerere (pachetul de grafice de 539 kB); i18next pentru multilingv; design tokens + Storybook pentru identitatea Grivei |
| Livrare | medii dev / staging / producție; backup zilnic cu restaurare testată; ADR-uri pentru deciziile importante |
| Nu se adaugă | Kubernetes, microservicii, Kafka, MLOps complet — prea complexe pentru dimensiunea proiectului |

**Condiții pentru partea LLM (A și B), de proiectat înainte de implementare:**

- API extern (Claude implicit, cu furnizorul interschimbabil); cheia doar din variabilă de mediu; costuri pe utilizare, cu limite.
- Date personale: descrierile se anonimizează înainte de trimitere (fără nume, telefoane, adrese exacte); de menționat pentru GDPR.
- Textul cetățeanului e nesigur (prompt injection): LLM-ul doar extrage, traduce și sugerează; nu poate schimba nivelul, aloca sau închide nimic; ieșirea e structurată și validată, iar deciziile rămân la om.
- Rezervă: fără cheie sau cu API-ul căzut, aplicația merge ca acum (ML clasic, formular manual).
- Arhitectura AI se stabilește cu specialistul `ai-engineer` înainte de cod (furnizor, structured outputs, evaluare, cost și latență).

**Decizii luate deja:**

- Biletul salvabil conține codul de urmărire și QR-ul; codul de confirmare se afișează separat, cu avertisment, nu pe bilet.
- QR-ul se generează cu biblioteca `qrcode` (bibliotecă nouă, aprobată conform SPEC 13).
- Plan B se face în două etape: întâi căutarea în județele vecine (fără schimbare de model), apoi împărțirea cererii între
  cel mult două adăposturi (schimbare de model: misiune cu cel mult două ridicări). Detalii în [IMPLEMENTARE.md](IMPLEMENTARE.md).
- Nu se adaugă „livrat fără confirmare” la voluntar.
- ResQ rămâne pe faza de după impact; salvarea propriu-zisă merge la 112.
- Harta incidentelor e doar pentru coordonatori.
- Grivei, identitatea vizuală și AI-ul sunt sufletul aplicației: prioritate egală, Grivei apare peste tot.
- Direcțiile tehnice Java vin în plus, pentru că proiectul se prezintă la materia de Java.

**Unde se lucrează:** pe branch-ul `feature/identitate-grivei`, pornit din `fix/audit-etape-4-6` (depinde de remedieri).
