# ResQ — planul de implementare: identitate, Grivei, AI și extinderi

**Data:** 2026-12-14 · **Branch:** `feature/identitate-grivei` (pornit din `fix/audit-etape-4-6`)
**Documente legate:** [FLOW.md](FLOW.md) (cum funcționează aplicația + lista completă de idei), [SPEC.md](../SPEC.md)

---

## 1. De ce facem asta

ResQ funcționează corect (Etapele 1–6 + remedierile din audit), dar e **corect și anonim**: piesele există (scor,
alocare, cod de confirmare, offline, ML, simulator), însă nu spun o poveste și nu se țin minte. Vrem ca ResQ să fie:

1. **O aplicație cu identitate**, ca proiectele de hackathon care au câștigat prin concept: un personaj, o metaforă,
   un feature-semnătură. Personajul e **Grivei**, câinele de salvare, și este **sufletul aplicației**.
2. **Utilă pentru oameni reali**: cetățeni în panică pe telefon, coordonatori în ture lungi, voluntari fără semnal.
3. **Un proiect de Java solid**: proiectul se prezintă la materia de **Java**, deci fiecare feature nou se construiește
   astfel încât să arate concepte Java clare.

**Inspirație din platforme reale de dezastre** (preluăm idei, nu cod): registrul „cine face ce și unde” (3W) din
platformele open-source de management al dezastrelor; revendicarea cazurilor cu adresa deblocată abia după revendicare,
din platformele de coordonare între ONG-uri; separarea nevoilor verificate de oferte și pașii scurți și clari, din
proiectele civice românești pentru refugiați; starea de verificare a informației, din platformele de crowdsourcing de
criză. Problemele de teren pe care le țintim: donațiile nepotrivite („al doilea dezastru”), zonele fără semnal,
oamenii fără telefon, alimentele și medicamentele expirate, epuizarea voluntarilor.

## 2. Obiective, non-obiective, anti-obiective

**Obiective**

- Grivei apare pe fiecare ecran, cu un rol (ghid, explicator al AI-ului, raportor), nu ca decor.
- AI-ul devine vizibil și util: completează formularul, traduce, explică, recomandă — prin vocea lui Grivei.
- Conceptul de **Incident** (evenimentul mare) configurează aplicația pe tipul situației de urgență.
- Fiecare etapă arată cel puțin un concept Java nou, numit explicit (vezi secțiunea 6).
- Fiecare etapă se poate demonstra cap-coadă, independent de etapele următoare.

**Non-obiective**

- ResQ **nu face salvare propriu-zisă** (foc, dărâmături, apă, munte, ambulanță): trimite clar la **112**.
- Fără date medicale despre pacienți.
- Fără Kubernetes, microservicii, Kafka sau MLOps complet.

**Anti-obiective** (ar fi un eșec chiar dacă „funcționează”)

- Grivei care **întârzie** sau **încurcă** un cetățean în panică (animații care blochează codurile, ton jucăuș pe
  ecranul de cerere).
- Un LLM care **poate decide** ceva (nivelul, alocarea, închiderea unei misiuni) pe baza textului unui cetățean.
- Feature-uri care merg doar cu ML-ul/LLM-ul pornit: totul trebuie să aibă o variantă de rezervă.
- O prezentare la Java dominată de React și Python.

## 3. Constrângeri

- **SPEC 13:** orice schimbare de model sau endpoint se trece și în `SPEC.md`; bibliotecile noi se aprobă (lista în
  secțiunea 8).
- **Flyway:** migrările existente (`V1`–`V7`) nu se editează; fiecare etapă adaugă migrări noi (`V8`, `V9` …).
- **CSP-ul din nginx:** fonturile și scripturile se servesc local; orice resursă externă nouă (tile-uri, API) se adaugă
  explicit în CSP.
- **Tot ce există trebuie să rămână verde:** `mvn verify`, `npm test` + lint + build, `pytest`.
- **Securitate:** cheile API doar din variabile de mediu; textul cetățeanului e nesigur (prompt injection).
- **Profilurile** `dev` / `demo` / `prod` și simulatorul trebuie să funcționeze după fiecare etapă.

## 4. Cum organizăm munca — abordări considerate

| Abordare | Cum arată | Pro | Contra |
|---|---|---|---|
| **A. Pe straturi** | întâi tot backend-ul nou, apoi tot frontend-ul, apoi identitatea | puține schimbări de context | nimic demonstrabil până la final; Grivei vine ultimul, deși e sufletul |
| **B. Felii verticale pe etape** ✅ | fiecare etapă livrează un flux complet (bază → API → ecran → Grivei → teste) | fiecare etapă se poate prezenta; riscurile apar devreme; se poate opri oricând cu un produs coerent | unele componente comune trebuie făcute în Etapa 0 |
| **C. Tot deodată** | un branch mare cu toate ideile | — | imposibil de revizuit și de testat; risc mare |

**Alegerea: B.** Identitatea și Grivei intră în **Etapa 0**, ca toate etapele următoare să le folosească.

## 5. Etapele

**Branch-uri:** întâi se unește în `main` PR-ul cu remedierile din audit (`fix/audit-etape-4-6`). Apoi fiecare etapă:
un branch `feature/etapa-N-<nume>` din `main`, PR în `main`, CI verde, review, merge. Până la unirea remedierilor,
Etapa 0 poate porni din `feature/identitate-grivei`.

**Bibliotecile** din secțiunea 8 se aprobă de tine la începutul etapei; planul detaliat presupune aprobarea, iar
unde există o alternativă fără bibliotecă (ex. client HTTP propriu în locul SDK-ului) ea e notată.

Ordinea e aleasă după: valoarea la prezentare, dependențe, risc.

### Etapa 0 — Fundația: identitatea Grivei și Java modern

**Scop:** tot ce folosesc etapele următoare.

Identitate (frontend):

- **Grivei**: set de ilustrații SVG proprii, 6 ipostaze — `atent`, `adulmeca`, `alearga`, `doarme`, `multumit`,
  `calm` — câine de salvare cu vestă reflectorizantă, stil vectorial simplu. Componentă `<Grivei ipostaza mesaj ton>`
  cu `ton = calm | jucaus`, animații CSS, static la `prefers-reduced-motion`.
- **Design tokens** (CSS variables + Tailwind theme): portocaliu reflectorizant (brand) + bleumarin (bază); **roșul
  rezervat doar pentru CRITIC**; culorile de urgență definite o singură dată.
- **Font** Atkinson Hyperlegible, inclus local (CSP).
- **Logo** nou (capul lui Grivei într-un pin de locație) — înlocuiește crucea (risc legal: emblema Crucii Roșii);
  iconițe PWA regenerate.
- **Mod întunecat „dispecerat”** pentru ecranele coordonatorului (comutator, preferința salvată).
- **Bara de stare** în antet: ML activ (Grivei treaz/adormit), acțiuni offline în așteptare, ultima actualizare.
- **Banner 112** pe formularul cetățeanului, de la primul pas: „Pericol imediat de viață? Sună la 112” (`tel:112`).
- Grivei în toate stările goale, de încărcare și de eroare existente.

Java (backend) — refactorizări fără schimbare de comportament, ca bază pentru restul:

- **`sealed`** pe ierarhia `Resursa` (`permits Apa, Aliment, Medicament, ArticolIgiena`) + **pattern matching** în
  `switch` acolo unde se tratează tipurile.
- **Records** pentru DTO-urile simple (păstrând `Serializable`, SPEC 12).
- **State:** tranzițiile permise ale `StatusCerere` / `StatusMisiune` definite în enum (`poateTreceIn(...)`), folosite
  de servicii în locul `if`-urilor.
- **`@Auditat` + AOP:** adnotare proprie; un aspect scrie în jurnal după succesul metodei. Se migrează treptat
  apelurile manuale `audit.inregistreaza(...)`; detaliile înainte/după rămân explicite unde contează (stocuri).
- Teste: **Testcontainers** (PostgreSQL real) pentru testele de integrare, H2 păstrat doar unde e mult mai rapid;
  **ArchUnit** (controller-ele nu folosesc repository-uri; serviciile nu depind de controller-e); teste
  **parametrizate** pentru scor și tranziții.

CI: `nginx -t` pe configurația frontend-ului; Dependabot; CodeQL.

**Criterii de acceptare:** Grivei apare pe toate ecranele existente; nicio regresie în teste; ArchUnit și
Testcontainers rulează în CI; contrastul culorilor de urgență verificat (WCAG AA).

### Etapa 1 — Cetățeanul și Grivei

**Scop:** fluxul public devine semnătura aplicației.

- **Animația din formular:** Grivei pe bara de progres cu urme de lăbuțe → la trimitere prinde cererea și pornește
  (~1,5 s) → pe confirmare se așază lângă bilet. **Codurile apar imediat**, animația nu le întârzie.
- **„Pe urme”** (`/urmarire`): traseul cererii ca urme de lăbuțe (primită → evaluată → voluntar găsit → în drum →
  livrat) + timpul estimat.
- **Bilet salvabil**: PNG cu codul de urmărire + **QR** spre „Pe urme” (biblioteca `qrcode`); **codul de confirmare
  nu e pe bilet** — se afișează separat, cu avertisment. Codul de urmărire se păstrează în `localStorage` → banner
  „Cererea ta activă” la redeschidere.
- **Trimitere offline** a cererii: se salvează local și pleacă automat la revenirea semnalului („Fără semnal — cererea
  e salvată și pleacă automat”). Captcha-ul se cere la momentul trimiterii efective (dacă utilizatorul nu mai e pe
  pagină, cererea așteaptă revenirea lui). **Cheie de idempotență** pe `POST /cereri` (header `Idempotency-Key`),
  ca o retrimitere să nu creeze două cereri.
- **Raportare pentru altcineva:** bifa „Trimit pentru un vecin / o rudă fără telefon” separă **persoana care raportează**
  (contact) de **beneficiar** (adresă, persoane); codul de confirmare îl primește cel care raportează și i-l transmite
  beneficiarului; voluntarul vede ambele.
- **Ecranul „Ești pe munte / nu știi unde ești?”**: trimite la 112 / Salvamont și afișează coordonatele GPS mare.
- **Multilingv** RO / EN / UA / HU cu `i18next` (texte scoase din componente).
- **Mod „un deget”**: butoane mari, o întrebare pe ecran.
- **Consimțământ GDPR** pe formular + pagini „Confidențialitate” și „Termeni”.
- **Accesibilitate WCAG AA** pe fluxul public (cititoare de ecran, tastatură, text mărit).

Java: endpoint idempotent (cheie stocată cu rezultatul, expirare), teste de concurență pe retrimitere.

**Criterii de acceptare:** un cetățean trimite o cerere de pe telefon, offline, în ucraineană, iar ea ajunge o singură
dată, după revenirea semnalului; biletul salvat deschide „Pe urme”.

### Etapa 2 — Incidentul și harta

**Scop:** conceptul care leagă toate tipurile de situații.

- Entitate **`Incident`**: tip (`TipIncident`), nume, zonă (poligon), început, sfârșit, stare (activ / închis).
  Coordonatorul îl declară; cererile din zonă i se atașează automat (și manual).
- **Configurare pe tip** (fișiere validate, încărcate la pornire): pentru fiecare tip — întrebările suplimentare din
  formular, tipurile de cereri, resursele, abilitățile voluntarilor, straturile hărții. **Factory** construiește
  configurarea din tip.
- **PostGIS** (imaginea `postgis/postgis:16-*`): coloane geografice pentru incidente și zone; interogări „în zonă” și
  „cele mai apropiate N”. Coordonatele cererilor rămân în clar (necesare pentru funcțiile de bază; vezi Etapa 7).
- Entitate **`ZonaHarta`**: tip (`INUNDATA`, `EVACUARE`, `EXCLUDERE`, `DRUM_BLOCAT`), geometrie, incident.
- **Harta incidentelor** (`/coordonator/harta`, doar COORDONATOR): pe tot ecranul, toate cererile (și cele rezolvate),
  filtre (stare, nivel, perioadă, resursă, incident), **clustering**, panou lateral cu detaliile cererii și acțiuni
  rapide, straturi pentru zone, **hartă termică**.
- **Starea de verificare a cererii** (`StareVerificare`): `NEVERIFICATA` → `CONFIRMATA_TEREN` → `CONFIRMATA_OFICIAL`.
  Devine `CONFIRMATA_TEREN` automat când voluntarul pornește misiunea; coordonatorul o poate marca oficial. Pe hartă e
  filtru și etichetă; **nu scade automat prioritatea**, ca o urgență reală neverificată să nu fie ignorată.
- **Zone tăcute:** orice localitate din zona unui incident care nu a trimis nicio cerere de peste X ore (configurabil)
  apare ca „Zonă tăcută — de verificat”, iar Grivei întreabă: „Din satul X nu a venit niciun semnal de 3 ore. Trimitem
  o echipă în recunoaștere?” Cere lista localităților cu coordonate — importată doar pentru județele de demonstrație
  (ca graful de drumuri).
- **Coordonatori pe județ**: un coordonator vede și modifică doar județele atribuite (relație `Utilizator`–`Judet`);
  verificarea se face în servicii, cu teste de acces. **Implicit închis:** un coordonator fără județe nu vede nimic;
  **ADMIN** vede tot; datele de test atribuie explicit județele scenariilor (`coordonator@resq.ro` → GL, B, CJ), ca
  demo-ul și simulatorul să meargă.
- Zonele (incidente, zone inundate, drumuri blocate) le **desenează coordonatorul pe hartă**; nu e nevoie de
  poligoanele județelor (județul rămâne un atribut).
- Simulatorul creează un incident la fiecare scenariu.
- Rapoartele se pot filtra pe incident.

**Criterii de acceptare:** la scenariul „inundatie GL”, simulatorul creează incidentul; harta arată zona, cererile
grupate și drumurile blocate; un coordonator din alt județ nu vede nimic din GL.

### Etapa 3 — Coordonatorul inteligent (algoritmi Java)

**Scop:** algoritmii backend-ului devin vizibili, explicabili și mai buni — cea mai „Java” etapă.

- **„De ce e pe locul 1?”**: descompunerea scorului pe termeni (urgență, persoane, vulnerabili, așteptare), spusă de
  Grivei.
- **„De ce adăpostul X și voluntarul Y?”**: etichete cu motivele propunerii (cel mai apropiat cu stoc complet, 3,4 km;
  abilitate potrivită: prim ajutor).
- **Strategy:** `StrategieAlocare` cu o implementare per tip de incident (ex. la cutremur se cere `MEDIC` pentru
  răniți, la inundație `BARCA` pentru evacuare). Formula de bază a scorului din SPEC 6.4 rămâne; strategia poate ajusta
  ponderi și abilități, configurat pe tip.
- **Plan B la lipsa de stoc**, în două părți:
  1. căutarea în **județele vecine**: lista vecinilor fiecărui județ e o tabelă statică (migrare), iar distanța se
     calculează cu Haversine-ul existent (`GeoUtil`) — nu depinde de PostGIS;
  2. **împărțirea cererii între cel mult două adăposturi** (algoritm greedy: cel mai apropiat adăpost ia tot ce poate,
     al doilea completează; cu teste) — schimbare de model: o misiune cu cel mult două **ridicări**
     (`RidicareMisiune`: adăpost + resurse). Voluntarul vede ridicările în ordine; stocul se scade pe fiecare adăpost
     la confirmare, în aceeași tranzacție; sincronizarea offline rămâne pe misiune (pornire / finalizare).
- **Ocolirea drumurilor blocate:** **Dijkstra** pe un **graf mic, făcut manual**, pentru județele scenariilor de
  demonstrație (GL și vecinii lui): noduri = localități, muchii = drumuri principale cu distanța, într-un fișier din
  repo. Muchiile din `ZonaHarta.DRUM_BLOCAT` se exclud. În afara grafului rămâne Haversine. Importul OSM pentru toată
  țara e în afara scopului (efort mare + licența ODbL).
- **FEFO (First Expired, First Out):** data de expirare trece de pe resursă pe **lot de stoc** (`LotStoc`: cantitate,
  dată de expirare). La alocare și la ieșiri se consumă automat loturile care expiră cel mai curând — `PriorityQueue`
  cu `Comparator` după dată; alertă pentru loturile care expiră în curând. Folosește `estePerisabila()` existent.
- **Estimare de epuizare în ore** („Apă: ~4 ore la ritmul actual”) din rata ieșirilor recente — fără ML; e și
  rezerva când ML-ul e oprit.
- **`CompletableFuture`**: apelurile ML de la o cerere nouă (urgență + timp) în paralel.
- **Timp real:** **Server-Sent Events** (`SseEmitter`) pentru coadă, hartă și alerte, cu **virtual threads**;
  polling-ul la 10 s rămâne rezervă.
- **Căutare rapidă (Ctrl+K)** după cod, localitate, adăpost sau voluntar; **scurtături** în coadă (`J`/`K`, `A`).
- **Notițe pe cerere / misiune** între coordonator și voluntar.
- **Predarea turei:** rezumat al ultimelor 8 ore (rezolvate, blocate, stocuri în scădere) — varianta fără LLM aici,
  textul natural vine în Etapa 4.
- **ShedLock** pentru joburile programate.

**Criterii de acceptare:** o cerere fără stoc complet în județ primește o propunere împărțită sau din județul vecin,
cu motivele afișate; ruta ocolește un drum blocat; noile cereri apar pe hartă fără reîncărcare.

### Etapa 4 — AI-ul, prin Grivei

**Scop:** AI-ul se vede și ajută exact când e nevoie. **Înainte de cod: consultarea `ai-engineer`** pentru arhitectura
detaliată (furnizor, structured outputs, evaluare, cost, latență).

Arhitectura de bază (decisă):

- **Backend-ul Java apelează LLM-ul** (cheia API doar pe server, din variabilă de mediu); interfață `AsistentLlm` cu
  implementarea pentru Claude și una „indisponibil” (rezervă); furnizorul e interschimbabil.
- **Ieșiri structurate** (JSON validat în Java); LLM-ul **doar extrage, traduce, rezumă și sugerează** — nu poate
  schimba nivelul, aloca sau închide nimic.
- **Anonimizare** înainte de trimitere (nume, telefoane, adrese exacte); limite de cost și de rată; jurnalizarea
  apelurilor fără date personale.
- Textul cetățeanului e tratat ca date, niciodată ca instrucțiuni (prompt injection); teste cu texte ostile.

Feature-uri LLM:

- **Completare automată din text sau voce** pe formularul cetățeanului (dictare prin Web Speech API, unde există):
  persoane, rănit/vulnerabil, resurse — omul confirmă.
- **Traducere automată** a cererilor din UA / HU / EN pentru coordonator, cu originalul alături.
- **Copilot de dispecerat** („Grivei vorbește”): întrebări în limbaj natural, răspunsuri din datele reale prin
  instrumente read-only (coadă, stocuri, voluntari), cu linkuri; doar recomandă.
- **Rezumatul turei și al incidentului** în limbaj natural.
- **Explicații în cuvinte** pentru scor, alocare și duplicate.

**RAG agentic** (căutare în documente + agentul care alege sursa), cu **pgvector** în PostgreSQL-ul existent, în
backend-ul Java:

- **Proceduri pentru coordonatori:** ghidurile oficiale (ISU, planurile locale de urgență, procedurile ONG-urilor),
  încărcate **doar de admin**, împărțite în fragmente indexate. Copilotul răspunde la întrebări de tipul „Care e
  procedura de evacuare a unui cămin de bătrâni?” **cu citare** (document, secțiune). Agentul combină sursele: datele
  operaționale le citește din bază prin instrumente (nu se indexează — se schimbă din minut în minut), cunoștințele le
  caută în documente. Ex.: „Avem destulă apă pentru adăpostul din Tecuci conform normelor?” → stocul real + norma din
  ghid, ambele citate.
- **Instrucțiuni pentru cetățeni** (ce faci la cutremur, cum te adăpostești de fum): **LLM-ul nu scrie și nu
  reformulează** instrucțiunile. Fiecare instrucțiune oficială are **traduceri verificate de un om** (RO / EN / UA / HU);
  sistemul doar **alege** fragmentul potrivit și îl afișează **cuvânt cu cuvânt**, cu sursa. Fără traducere verificată
  → originalul în română. Instrucțiunile pentru fiecare tip de incident sunt **precache-uite în PWA** și se deschid
  **offline**, fără server și fără AI.
- **Lecții din incidentele trecute:** la închiderea unui incident, coordonatorul completează un **raport post-incident**
  (ce a mers, ce nu, ce schimbăm). Rapoartele, notițele misiunilor și rezumatele de tură se **anonimizează înainte de
  indexare** și se caută cu trimiteri la incidentele concrete („Ce a mers prost la inundația din 2026?”). Acces doar
  pentru coordonatorii județelor respective; retenția de 90 de zile se aplică și indexului.
- **Siguranță și calitate:** fiecare răspuns are citări; fără sursă găsită → „nu știu”, nu inventează; documentele
  sunt curatoriate (doar adminul le încarcă — un document otrăvit ar putea strecura instrucțiuni); un set de întrebări
  de test măsoară automat calitatea (răspunsul corect găsit, citarea corectă); fără cheie API, documentele rămân
  disponibile prin căutare clasică.

**Sfaturile lui Grivei.** Grivei e **vocea și fața** sfaturilor; **conținutul vine din sursa oficială** (instrucțiunile
verificate de mai sus). Grivei alege sfatul potrivit momentului și îl spune scurt, cu link spre sursă; nu inventează.

- **Cât așteaptă cetățeanul** (după trimitere și pe „Pe urme”): cartonașe scurte, unul pe rând, pe tipul
  incidentului — un sfat, o acțiune, ton calm, cu sursa; disponibile offline.
- **Sfaturi declanșate de context**, fără AI, din reguli simple: descrierea conține „fum” → sfatul despre fum; GPS-ul
  într-o zonă de excludere → „Rămâi în casă, închide geamurile”; noapte + pană de curent → „Folosește lanterna, nu
  lumânări”.
- **„Întreabă-l pe Grivei”** (cetățean): întrebare liberă → Grivei caută în instrucțiunile oficiale și răspunde cu
  cartonașul potrivit, cuvânt cu cuvânt; dacă nu găsește: „Nu știu sigur — sună la 112”.
- **Rucsacul lui Grivei:** listă interactivă pentru trusa de urgență de acasă (apă pentru 3 zile, lanternă, documente,
  medicamente), salvată local; face aplicația utilă și în afara crizelor.
- **La voluntar, înainte de misiune:** sfaturile de siguranță pentru zona și tipul incidentului („Zonă inundată: nu
  intra în apă mai sus de genunchi — poate fi curent electric”).
- **La coordonator:** la declararea unui incident similar cu unul trecut, Grivei aduce lecția („La inundația din 2026,
  pompele s-au terminat în ziua 2 — verifici stocul?”); la situații speciale arată procedura, cu citare.
- **Ton:** cetățean în criză — scurt și calm, fără glume; pregătire și succes — cald, încurajator; coordonator —
  colegial, la obiect. Sfaturile se pot închide sau dezactiva.

ML clasic:

- **Ce i-a „dat de bănuit” la duplicate:** distanța, timpul și cuvintele comune evidențiate.
- **Feedback 👍/👎** pe fiecare sugestie, salvat și folosit la reantrenare.
- **Prognoza cererilor pe zone** (pentru poziționarea voluntarilor).
- **Sugestii de mutare a stocurilor** între adăposturi (cu confirmare umană).

**Criterii de acceptare:** din „suntem 4, bunicul e rănit, nu mai avem apă” formularul se completează corect; fără
cheie API, totul merge ca înainte; un text ostil nu schimbă nicio decizie (test automat); copilotul răspunde la o
întrebare de procedură cu citarea corectă, iar la una fără sursă spune „nu știu”; cartonașele lui Grivei pentru
cutremur se deschid offline, cu textul oficial neschimbat.

### Etapa 5 — Voluntarii pe teren

- **Înscrierea voluntarilor** printr-un formular public (abilități, zonă, disponibilitate), cu aprobare de la
  coordonator.
- **Program și ture** (`TuraVoluntar`).
- **Limita de efort:** un prag de ore lucrate și de misiuni pe tură; alocarea nu mai propune un voluntar peste prag
  (coordonatorul vede un avertisment și poate forța, cu motiv auditat).
- **Grivei la închiderea misiunii:** după finalizarea cu codul, Grivei apare în ipostaza `multumit` cu un mesaj scurt
  și uman, construit din datele misiunii („Misiune încheiată — 4 persoane au primit apă”). Dacă voluntarul e pe tură
  de multe ore (aproape de pragul de efort), urmează un mesaj calm care îi amintește să ia o pauză. **În timpul
  livrării Grivei nu apare deloc** — voluntarul are nevoie doar de adresă, navigare și codul de confirmare. Funcționează
  și offline (mesajul se compune local; la o finalizare offline, Grivei spune „Misiune încheiată — se confirmă când
  revine semnalul”).
- **Check-in de siguranță („Sunt bine”):** când un voluntar intră într-o `ZonaHarta` de tip `INUNDATA` sau `EXCLUDERE`
  în timpul unei misiuni, pornește un timer de confirmare; dacă expiră, dispecerul primește alertă „Voluntar fără
  confirmare” (nu „în pericol” — poate fi doar lipsă de semnal; confirmarea făcută offline se sincronizează). Locația
  voluntarului se folosește **doar în timpul misiunii active, cu consimțământ**, și nu se păstrează după misiune.
- **Notificări push** (Web Push prin PWA) la misiune nouă; **SMS / email** la alocare, prin **outbox** (un worker
  trimite; nimic nu se pierde la o cădere).
- Butonul **„Navighează”** (deschide adresa în aplicația de hărți a telefonului).
- **Livrări fără contact** (pentru epidemii): voluntarul lasă resursele la ușă, iar cetățeanul îi spune **codul de
  confirmare** prin ușă sau la telefon. Regula rămâne aceeași: fără cod, doar coordonatorul poate finaliza manual, cu
  motiv.
- Abilități noi: `BARCA`, `MASINA_4X4`, `MEDIC`, `PSIHOLOG`, `INGINER_STRUCTURIST` (plus cele existente).

### Etapa 6 — Toate tipurile de situații de urgență

Construită pe configurarea pe tip din Etapa 2.

- **Facilități critice**, ca ierarhie (moștenire, ca `Resursa`): `FacilitateCritica` (abstractă) → `Spital`,
  `PunctDistributie`, `CentruTermic` (răcorire / încălzire), `PunctIncarcare`. Fiecare are capacitate, program și
  stare; apar pe hartă.
- **Spitale:** capacitate declarată (paturi, terapie intensivă, stare normal / aglomerat / plin), actualizată de
  contul spitalului; **cereri instituționale** de resurse cu prioritate separată; fără date despre pacienți.
- **Tipuri de cereri** (`TipCerere`): `PROVIZII`, `EVACUARE`, `SPRIJIN_PSIHOLOGIC`, `ANIMALE`, `INSTITUTIONALA`.
- **Cutremur:** **„Sunt în siguranță”** (marcaj public minimal: nume + mesaj); **persoane dispărute** (acces
  controlat); **evaluarea clădirilor** (rol de inginer; adăposturile doar în clădiri sigure).
- **Registrul persoanelor vulnerabile** (cu consimțământ): contactate primele la un incident în zona lor.
- **Animale:** adăposturi care acceptă animale; cereri pentru animale.
- **Transport la evacuare:** vehicule, locuri libere, potrivire cu cei care nu pot pleca singuri.
- **Adăpostire pe loc** (accident chimic): instrucțiunile autorităților + zone de excludere.
- **Refugiați:** cazare, traducere, transport, informații de bază în limba lor.
- **Anunțuri oficiale publice** + **„De ce avem nevoie”** (lista publică a resurselor care lipsesc). **Nevoile
  verificate** (din stocuri și cereri) sunt strict separate de **oferte**. Împotriva „celui de-al doilea dezastru”
  (donații nepotrivite care blochează depozitele): eticheta **„STOP donații”** pe resursele cu depozitul plin („Nu mai
  aduceți haine — stoc 120%”) și **promisiuni de donație pe interval orar** (`PromisiuneDonatie`), ca transporturile
  să nu ajungă toate deodată.
- **3W — cine face ce și unde:** rolul `PARTENER` primește un **registru de acoperire** (organizație → localitate →
  resursă → perioadă), vizibil pe hartă; ResQ avertizează la suprapuneri („Două organizații duc apă în satul X, satul Y
  e neacoperit”).
- **Revendicare de către partenerii ONG:** echipele unei organizații partenere pot **revendica** cereri din zonele lor,
  ca un canal în plus pe lângă alocarea centrală; coordonatorul vede tot și poate anula, iar o revendicare neîncepută
  expiră după X ore. **Confidențialitate:** în vederea partenerilor, cererile nerevendicate apar doar cu **zona
  aproximativă**; adresa exactă și contactul se deblochează abia după revendicare (auditat).
- **Avertizări meteo publice** preluate automat pentru pregătirea stocurilor.
- **Check-in cu QR** la intrarea în adăpost (ocupare actualizată automat).
- **Roluri noi:** `SPITAL`, `PARTENER` (ISU / ONG, doar citire pe ce îi trebuie), `INGINER`.
- **Faza de refacere:** evaluarea pagubelor și nevoile pe termen lung, după închiderea incidentului.

### Etapa 7 — Protecția datelor și operarea

- **HTTPS obligatoriu** în producție + HSTS.
- **Criptare pe câmpuri** (AES-256-GCM, `AttributeConverter` JPA, cheie din variabilă de mediu, plan de rotire):
  descrierea și adresa cererii, descrierea din corecturi, telefonul voluntarului, datele persoanelor dispărute și ale
  registrului de vulnerabili. **Coordonatele nu se criptează** (PostGIS le folosește pentru funcțiile de bază): sunt
  protejate prin controlul accesului, criptarea discului și retenție.
- **Criptare locală** a cozii offline și a misiunilor din IndexedDB (WebCrypto, cheie neexportabilă).
- **Retenție:** după 90 de zile de la rezolvare, adresa, descrierea și coordonatele exacte se anonimizează (coordonatele
  se rotunjesc); rămân statisticile.
- **Tokenuri scurte + refresh în cookie `HttpOnly`** (cu protecție CSRF) în locul JWT-ului din `localStorage`.
- **Jurnal de audit cu lanț de hash-uri** + endpoint de verificare.
- **Limita de rată și captcha-ul pe Redis**, ca a doua implementare a aceleiași interfețe (memoria rămâne pentru dev,
  conform SPEC 12) — necesar pentru mai multe instanțe de backend.
- **Observabilitate:** loguri JSON cu id de corelare (frontend → backend → ML), Actuator + metrici, urmărirea erorilor
  din frontend.
- **Backup zilnic** al bazei cu restaurare testată automat; **test de încărcare** cu simulatorul.
- **Medii** dev / staging / producție, deploy automat pe staging; **ADR-uri** pentru deciziile importante.
- Frontend: **TanStack Query** în locul polling-ului manual; încărcarea paginilor la cerere; **Storybook** cu design
  tokens și toate ipostazele lui Grivei.
- Tipuri TypeScript **generate din OpenAPI**; teste de contract backend ↔ ML; scanări în CI (Trivy, `npm audit`,
  `pip-audit`, OWASP dependency-check).

### Etapa 8 — Prezentarea

- **Replay al crizei:** time-lapse pe harta unui incident, din jurnalul de audit (cereri care apar, voluntari care
  pornesc, cereri rezolvate), cu viteză reglabilă.
- **Tur ghidat de Grivei** (5–6 pași), pornit la prima utilizare și din meniu.
- **Aplicația online** la o adresă publică, cu HTTPS, accesibilă de pe telefon în timpul prezentării.
- **Documentul de pitch** (problemă, clienți, model de business, riscuri) și un **video demo de 2 minute** (rezervă).
- Scenariul de prezentare: simulatorul pornește un cutremur, Grivei ghidează un cetățean, coordonatorul folosește
  Plan B și copilotul, voluntarul livrează offline, Replay-ul închide povestea; apoi codul Java (secțiunea 6).

## 6. Ce concepte Java arată fiecare etapă

| Etapa | Concepte Java noi |
|---|---|
| 0 | `sealed` + pattern matching, records, enum cu comportament (State), adnotare proprie + AOP, Testcontainers, ArchUnit, teste parametrizate |
| 1 | idempotență și concurență (chei unice, tranzacții), i18n pe server pentru mesajele de eroare |
| 2 | Factory, încărcarea și validarea configurării, interogări geografice, autorizare pe date (scoping) |
| 3 | Strategy, algoritm greedy, Dijkstra (`PriorityQueue`), FEFO (`PriorityQueue` + `Comparator` pe loturi), `CompletableFuture`, virtual threads + SSE, ShedLock |
| 4 | interfață cu implementări interschimbabile (LLM / rezervă), validarea ieșirilor structurate, clientul HTTP |
| 5 | outbox + worker programat, Observer (evenimente → notificări), timere programate (check-in de siguranță), reguli în algoritmul de alocare (limita de efort) |
| 6 | moștenire JPA (`FacilitateCritica`), enum-uri noi, roluri noi |
| 7 | `AttributeConverter`, criptografie JCA (AES-GCM), lanț de hash-uri, două implementări ale aceleiași interfețe (memorie / Redis) |

## 7. Schimbări de model de date (migrări noi)

| Etapa | Entități / schimbări |
|---|---|
| 1 | cheie de idempotență pentru cereri; consimțământ pe `CerereAjutor`; persoana care raportează separată de beneficiar |
| 2 | `Incident`, `TipIncident` (din configurare), `ZonaHarta`; `CerereAjutor.incident`; `StareVerificare`; `Localitate` (pentru zonele tăcute, județele de demo); relația `Utilizator`–`Judet` pentru coordonatori; vecinătatea județelor; extensia PostGIS |
| 3 | `RidicareMisiune` (misiune cu mai multe adăposturi); `NotitaMisiune`; graful de drumuri; `LotStoc` (data de expirare mutată de pe resursă pe lot) |
| 4 | `FeedbackSugestie`; traducerea și câmpurile extrase pe `CerereAjutor`; `DocumentOficial`, `FragmentDocument` (cu vector), `InstructiuneCetatean` + `TraducereVerificata` (cu tipul incidentului și regulile de context), `RaportPostIncident`; extensia pgvector |
| 5 | `InscriereVoluntar`, `TuraVoluntar`, `Notificare` (outbox), abonamentele push; `CheckInSiguranta`; pragurile de efort |
| 6 | `FacilitateCritica` + subclase, `TipCerere`, `MarcajSiguranta`, `PersoanaDisparuta`, `EvaluareCladire`, `PersoanaVulnerabila`, `AnuntOficial`, `OfertaDonatie`, `PromisiuneDonatie`, `Vehicul`, `OrganizatiePartener`, `AcoperireZona` (3W), `RevendicareCerere`; roluri noi în `Rol` |
| 7 | coloane criptate, lanțul de hash în `JurnalAudit`, refresh tokens |

Fiecare etapă actualizează SPEC 6.2, 6.3 și 6.8.

## 8. Biblioteci și servicii noi (SPEC 13)

**Aprobate:** `qrcode` (frontend).

**De aprobat la începutul etapei care le folosește:**

| Etapa | Bibliotecă / serviciu | Pentru ce |
|---|---|---|
| 0 | Testcontainers, ArchUnit, Spring AOP, Atkinson Hyperlegible (font) | teste pe PostgreSQL real, teste de arhitectură, `@Auditat`, identitate |
| 1 | `i18next` + `react-i18next` | multilingv |
| 2 | PostGIS (imagine Docker), Hibernate Spatial, `leaflet.markercluster`, `leaflet.heat` | zone, clustering, hartă termică |
| 3 | ShedLock | joburi programate pe mai multe instanțe |
| 4 | SDK-ul Anthropic pentru Java (sau client HTTP propriu); pgvector; un framework RAG pentru Java (Spring AI sau LangChain4j — ales cu `ai-engineer`) | LLM și RAG prin backend |
| 5 | o bibliotecă Web Push pentru Java; un furnizor de SMS / email | notificări |
| 7 | Redis, TanStack Query, Storybook, `openapi-typescript` | scalare, frontend, contract |

## 9. Riscuri

| Risc | Măsură |
|---|---|
| Volumul total e mare față de timpul până la prezentare | etapele sunt independente; ordinea pune întâi ce se vede la prezentare; se poate opri după orice etapă |
| Ilustrațiile lui Grivei arată amatoricesc | un singur stil simplu, consecvent; Storybook pentru verificare; revizuire vizuală înainte de a le folosi peste tot |
| Costuri și dependența de un API LLM | rezervă fără LLM pentru fiecare feature; limite de cost; demo-ul funcționează și fără cheie |
| PostGIS schimbă imaginea bazei și testele | Testcontainers cu aceeași imagine; migrare dedicată; verificare pe date existente |
| Criptarea pe câmpuri complică interogările | doar câmpurile text care nu se filtrează; coordonatele rămân în clar |
| Date personale sensibile (dispăruți, vulnerabili) | acces controlat pe roluri, criptare, consimțământ, retenție, audit |

## 10. Ce rămâne de decis

- **Data prezentării și baremul profesorului de Java:** decid câte etape intră înainte și dacă Etapa 4 (AI) trece
  înaintea Etapei 3. Grivei și AI-ul rămân în etapele principale oricum.
- **Cheia API și bugetul pentru LLM; trimiterea textului anonimizat la un furnizor din SUA (GDPR):** fără ele, Etapa 4
  se reduce la varianta de rezervă sau cere alt furnizor (găzduit în UE sau local).
- **Găzduirea:** influențează PostGIS, Testcontainers în CI, conexiunile SSE, Redis și HTTPS (Etapele 0, 2, 3, 7, 8).
- **Aprobarea bibliotecilor din Etapa 0:** Testcontainers, ArchUnit, Spring AOP, fontul Atkinson Hyperlegible.
- **Furnizorul de SMS / email** (cost).

**Decizii luate de mine** (după revizuire; se pot schimba):

- Plan B: cel mult două adăposturi; vecinii județelor ca tabelă statică + Haversine (fără să aștepte PostGIS).
- Graful pentru Dijkstra: mic, făcut manual, doar pentru județele de demonstrație; fără import OSM.
- Zonele le desenează coordonatorul pe hartă; fără poligoanele județelor.
- Coordonatori pe județ: implicit închis, ADMIN vede tot, datele de test atribuie explicit județele.
- Livrarea fără contact folosește tot codul de confirmare.
- Branch-uri: remedierile intră întâi în `main`, apoi o etapă = un branch din `main`.

## 11. Ce lasă documentul în seama celui care implementează

- Detaliile vizuale ale lui Grivei, în limitele din Etapa 0 (stil, ipostaze, ton).
- Structura exactă a fișierelor de configurare pe tip de incident (cu schemă validată).
- Ponderile concrete ale strategiilor per tip (configurabile, documentate).
- Pentru fiecare etapă, planul detaliat pe sarcini se scrie la începutul etapei.
