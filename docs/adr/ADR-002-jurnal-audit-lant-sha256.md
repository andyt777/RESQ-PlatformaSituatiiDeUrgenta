# ADR-002: Jurnal de audit imutabil cu lanț de hash-uri SHA-256

- **Stare:** Acceptat (Etapa 7)
- **Context:** Jurnalul de audit (`jurnal_audit`) înregistrează decizii critice în crize (alocări, forțări prag efort, evaluări structurale, deblocări cod, acces la date ale partenerilor). Deși entitatea JPA este `@Immutable`, o modificare directă prin SQL în baza de date ar fi trecut neobservată.
- **Decizie:**
  1. Fiecare intrare `JurnalAudit` stochează `hash_anterior` (hash-ul intrării precedente sau `GENESIS`) și `hash_curent = SHA-256(hash_anterior | actiune | entitate | entitateId | detalii | data_ms | utilizatorId)`.
  2. Endpoint-ul `GET /api/admin/audit/verificare` (acces exclusiv `ADMIN`) parcurge secvențial jurnalul, recalculează fiecare hash și semnalează imediat prima intrare alterată sau ștearsă.
- **Consecințe:** Detectare deterministă a oricărei falsificări retroactiv în baza de date, cu overhead neglijabil (un calcul SHA-256 per operație auditată).
