# ResQ — Document de Pitch (Etapa 8)

## 1. Problema
În primele 72 de ore ale unui dezastru (inundație, cutremur, incendiu, epidemie, flux de refugiați), intervenția civilă se lovește de cinci blocaje recurente:
1. **Fragmentarea cererilor** — mesaje haotice pe WhatsApp, Facebook și telefon, imposibil de prioritizat obiectiv și pline de duplicate.
2. **„Al doilea dezastru”** — donații nepotrivite și neprogramate care blochează depozitele, în timp ce zonele izolate („zonele tăcute”) rămân fără apă sau medicamente.
3. **Lipsa de vizibilitate 3W** — două ONG-uri trimit apă în același sat, în timp ce satul vecin rămâne complet neacoperit.
4. **Pierderea semnalului pe teren** — voluntarii nu pot confirma livrările offline, nu au verificări de siguranță în zonele inundate și ajung rapid la epuizare.
5. **Protecția datelor sensibile** — adresele, telefoanele și listele de persoane vulnerabile/dispărute circulă necriptate în foi de calcul publice.

## 2. Soluția — ResQ
**ResQ** este o platformă open-source de coordonare a resurselor în situații de urgență, construită în jurul a patru piloni:
- **Pentru cetățeni (fără cont, 4 limbi RO/EN/UA/HU):** formular accesibil („Un deget”, dictare vocală + completare asistată AI), urmărire „Pe urme”, marcaj minimal „Sunt în siguranță” și ghid oficial DSU/IGSU (inclusiv offline) prin mascota **Grivei**.
- **Pentru coordonatori:** coadă cu scor dinamic explicabil („De ce e pe locul 1?”), alocare cu strategie pe tip de incident, rutare **Dijkstra** care ocolește drumurile blocate, **Plan B** (județe vecine / împărțire pe 2 adăposturi), stocuri **FEFO**, detecție **Zone tăcute**, **Copilot RAG** pe proceduri oficiale și **Replay time-lapse** al crizei.
- **Pentru voluntari și parteneri (PWA offline):** funcționează fără internet (IndexedDB criptat local **WebCrypto AES-GCM**, sincronizare idempotentă), navigare directă, check-in „Sunt bine” (fără stocare de coordonate GPS), prag de efort anti-epuizare, **3W ONG** cu confidențialitate progresivă, portal **Spitale** și evaluare structurală (**Inginer**).
- **Securitate și operare enterprise:** criptare pe câmpuri **AES-256-GCM** cu rotire de cheie, jurnal de audit cu **lanț SHA-256** verificabil, refresh token în cookie `HttpOnly`, retenție automată la 90 de zile, stocare duală Memorie/Redis și observabilitate cu `X-Correlation-Id` + Actuator.

## 3. Clienți și adopție
- **Beneficiari instituționali:** Consiliile Județene, Comitetele Județene pentru Situații de Urgență (CJSU), primării și direcții de asistență socială.
- **Organizații partenere:** Crucea Roșie, ONG-uri umanitare, grupuri civice de voluntari, spitale județene și asociații de ingineri structuriști.
- **Strategie de adopție:** pilot gratuit pe 1–2 județe vulnerabile (ex. Galați / zone de risc seismic), exerciții trimestriale cu simulatorul integrat, zero blocaj de furnizor (funcționează 100% și fără chei API externe de LLM/SMS).

## 4. Model de sustenabilitate (Business Model)
- **Nucleu Open-Source (licență permisivă):** cod auditabil de autorități și comunitate, fără taxe per cetățean.
- **Abonament anual SaaS / Suport & Găzduire (B2G / ONG-uri mari):** găzduire izolată în UE, backup automat cu restaurare testată, integrare SMS/Web Push la volum mare, configurare proceduri RAG locale și training anual pentru dispeceri.
- **Finanțare inițială:** granturi europene pentru reziliență civilă (UCPM / PNRR digitalizare) și sponsorizări CSR.

## 5. Riscuri și măsuri de mitigare
| Risc | Măsură implementată în ResQ |
|---|---|
| Lipsa conexiunii / căderea AI sau ML | Mod offline PWA complet (IndexedDB criptat), `AsistentLlmRezerva` local, funcționare normală cu serviciul ML oprit |
| Donații haotice („al doilea dezastru”) | Nevoi verificate separate strict de oferte, etichetă automată **STOP donații** (≥120%) și promisiuni pe interval orar |
| Compromiterea bazei sau falsificarea auditului | Criptare AES-256-GCM pe câmpurile PII, anonimizare automată la 90 de zile, lanț SHA-256 verificabil în `jurnal_audit` |
| Epuizarea voluntarilor | Ture cu prag de ore/misiuni; excludere automată la alocare; forțare doar cu motiv auditat |
| Informații greșite de la AI în urgențe | Sfaturile oficiale către cetățean sunt afișate **cuvânt cu cuvânt** din baza verificată, niciodată generate liber de LLM; fallback explicit la **112** |
