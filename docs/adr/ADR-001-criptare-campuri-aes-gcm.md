# ADR-001: Criptare pe câmpuri AES-256-GCM și politică de retenție 90 de zile

- **Stare:** Acceptat (Etapa 7)
- **Context:** Platforma ResQ stochează date cu caracter personal sensibile (adrese, descrieri medicale/de urgență, numere de telefon, persoane dispărute și persoane vulnerabile). În același timp, funcțiile de alocare, hartă termică, zone tăcute și PostGIS au nevoie de interogări geografice pe coordonate.
- **Decizie:**
  1. Criptăm la nivel de aplicație cu **AES-256-GCM** (JCA standard, IV aleator 96 biți, tag autentificare 128 biți) prin `CriptareCampConverter` (`AttributeConverter<String, String>`) coloanele text sensibile: `cerere_ajutor.descriere`, `cerere_ajutor.adresa`, `corectura_urgenta.descriere`, `voluntar.telefon`, câmpurile PII din `persoana_disparuta` și `persoana_vulnerabila`.
  2. **Coordonatele (`latitudine`, `longitudine`) rămân necriptate** pentru interogările geospațiale și sunt protejate prin izolare pe județ (scoping), criptarea volumului de disc și **anonimizare automată la 90 de zile** (`RetentieDateService`, rotunjire la 2 zecimale ≈ 1 km).
  3. **Rotirea cheii fără întrerupere:** fiecare valoare are prefix de versiune (`enc:v1:...`). La rotire, cheia nouă se pune în `RESQ_ENCRYPTION_KEY` (versiune `v2`), iar cheia veche în `RESQ_ENCRYPTION_KEY_PREVIOUS`; citirile vechi reușesc automat, iar scrierile noi folosesc cheia curentă.
- **Consecințe:** Un dump SQL compromis nu expune adrese, descrieri sau telefoane; filtrările SQL `LIKE` nu se mai fac pe coloanele criptate, ci doar pe coduri/județe/statusuri sau în memorie pe seturile deja izolate pe județ.
