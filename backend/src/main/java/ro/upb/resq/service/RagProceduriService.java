package ro.upb.resq.service;

import jakarta.validation.ValidationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.ai.DetectorPromptInjection;
import ro.upb.resq.ai.VectorizatorLocal;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.model.entity.DocumentOficial;
import ro.upb.resq.model.entity.FragmentDocument;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.enums.CategorieDocument;
import ro.upb.resq.model.enums.TipActiune;
import ro.upb.resq.repository.DocumentOficialRepository;
import ro.upb.resq.repository.FragmentDocumentRepository;
import ro.upb.resq.security.UtilizatorCurent;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import static ro.upb.resq.service.AuditService.detalii;

/**
 * Gestiunea și căutarea hibridă (vectorială + lexicală) în documentele oficiale pentru coordonatori
 * (ISU, planuri locale, proceduri ONG, normative). Încărcarea este permisă exclusiv rolului ADMIN.
 */
@Service
public class RagProceduriService {

    private static final Logger log = LoggerFactory.getLogger(RagProceduriService.class);
    public static final double PRAG_RELEVANTA = 0.24;

    private final DocumentOficialRepository documente;
    private final FragmentDocumentRepository fragmente;
    private final VectorizatorLocal vectorizator;
    private final DetectorPromptInjection detector;
    private final UtilizatorCurent utilizatorCurent;
    private final AuditService audit;
    private final JdbcTemplate jdbc;
    private final Clock clock;
    private volatile Boolean arePgVector;

    public RagProceduriService(DocumentOficialRepository documente,
                               FragmentDocumentRepository fragmente,
                               VectorizatorLocal vectorizator,
                               DetectorPromptInjection detector,
                               UtilizatorCurent utilizatorCurent,
                               AuditService audit,
                               JdbcTemplate jdbc,
                               Clock clock) {
        this.documente = documente;
        this.fragmente = fragmente;
        this.vectorizator = vectorizator;
        this.detector = detector;
        this.utilizatorCurent = utilizatorCurent;
        this.audit = audit;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void populeazaDocumenteOficialeDacaLipsesc() {
        if (documente.count() > 0) {
            return;
        }
        incarcaIntern("ISU-PROC-01",
                "Procedură evacuare cămine de bătrâni și persoane vulnerabile",
                "IGSU — Ghid operațional evacuare instituții sociale",
                CategorieDocument.PROCEDURA_ISU, "v2025.1",
                """
                # Secțiunea 1 — Evaluare și inventar nominal
                La declanșarea ordinului de evacuare a unui cămin de bătrâni, coordonatorul solicită imediat lista nominală a rezidenților, medicația cronică (insulină, oxigen, cardiace) și împarte beneficiarii în trei grupe: mobili, asistabili cu sprijin și imobilizați la pat.

                # Secțiunea 2 — Prioritate transport și echipaje
                Persoanele imobilizate și cele cu necesar medical continuu se evacuează primele cu autospeciale medicale sau voluntari cu abilitate MEDIC / PRIM_AJUTOR. Fiecare rezident primește brățară de identificare și fișa de medicație; niciun rezident nu este lăsat neînsoțit în punctul de îmbarcare.

                # Secțiunea 3 — Confirmare destinație și raportare
                Adăpostul receptor trebuie să aibă locuri libere, acces fără scări, sursă de curent și apă potabilă verificată. La sosire se face apelul nominal și se confirmă integral dispeceratului.
                """, null);

        incarcaIntern("DSU-NORM-02",
                "Normativ rezerve minime adăposturi temporare",
                "DSU / Crucea Roșie — Standarde minime de cazare temporară (Sphere / RO)",
                CategorieDocument.NORMATIV, "v2025.2",
                """
                # Secțiunea 1 — Normativ apă potabilă
                Necesarul minim standard în adăposturi temporare este de 3 litri de apă potabilă de persoană pe zi pentru băut și prepararea hranei, plus minimum 10 litri de apă menajeră pentru igienă. Rezerva operativă recomandată în adăpost acoperă minimum 72 de ore (3 zile, adică 9 litri de apă potabilă per persoană ocupată).

                # Secțiunea 2 — Normativ alimente și igienă
                Rația minimă zilnică este de 2.100 kcal pe persoană (conserve, hrană neperisabilă și formulă pentru sugari unde există). Loturile perisabile se distribuie strict în ordinea FEFO (primele care expiră ies primele).

                # Secțiunea 3 — Spațiu și ocupare adăpost
                Spațiul minim acoperit este de 3,5 mp pe persoană. La atingerea pragului de 90% ocupare, coordonatorul pregătește deschiderea unui adăpost secundar sau transferul din județul vecin (Plan B).
                """, null);

        incarcaIntern("ISU-INUND-03",
                "Procedură intervenție inundații și evacuare pe apă",
                "IGSU — Manual intervenție inundații",
                CategorieDocument.PROCEDURA_ISU, "v2025.1",
                """
                # Secțiunea 1 — Echipaje și siguranța voluntarilor
                Pentru cererile de evacuare din zone inundate se alocă prioritar voluntari cu abilitate BARCA și veste de salvare. Voluntarii nu intră pe jos în apă care depășește nivelul genunchilor din cauza curenților ascunși și riscului de electrocutare.

                # Secțiunea 2 — Rute și drumuri blocate
                Coordonatorul marchează imediat pe hartă drumurile inundate ca DRUM_BLOCAT pentru ca algoritmul de rutare (Dijkstra) să ocolească tronsoanele impracticabile. Prioritate absolută au persoanele blocate în poduri sau pe acoperișuri și localitățile din Zonele tăcute fără semnal.
                """, null);

        incarcaIntern("ISU-CUTR-04",
                "Procedură intervenție post-cutremur și triaj",
                "DSU — Protocol intervenție seismică",
                CategorieDocument.PROCEDURA_ISU, "v2025.1",
                """
                # Secțiunea 1 — Prioritate medicală și triaj
                După un cutremur, cererile cu persoane rănite sau blocate sub dărâmături au prioritate maximă și necesită echipe cu abilitate MEDIC sau PRIM_AJUTOR. Nu se folosesc lifturile și nu se intră în clădiri cu fisuri structurale majore fără evaluare tehnică.

                # Secțiunea 2 — Adăpostire și utilități
                Cetățenii evacuați se îndrumă spre zone deschise, departe de fațade și stâlpi electrici, iar utilitățile (gaz, energie electrică) se închid la suspectarea scurgerilor. Nu se aprind chibrituri sau lumânări — se folosește doar lanterna.
                """, null);
        log.info("Documente oficiale RAG inițializate: {} documente.", documente.count());
    }

    @Transactional(readOnly = true)
    public List<DocumentSumar> listeazaToate() {
        return documente.findAllByOrderByIncarcatLaDesc().stream()
                .map(d -> new DocumentSumar(
                        d.getId(),
                        d.getCodDocument(),
                        d.getTitlu(),
                        d.getSursa(),
                        d.getCategorie().name(),
                        d.getVersiune(),
                        d.isActiv(),
                        d.getFragmente().size(),
                        d.getIncarcatDe() == null ? "Sistem (DSU/ISU)" : d.getIncarcatDe().getNume(),
                        d.getIncarcatLa()
                ))
                .toList();
    }

    @Transactional
    public DocumentSumar incarcaDocument(String codDocument, String titlu, String sursa,
                                         CategorieDocument categorie, String versiune, String continut) {
        if (detector.esteTextOstil(continut) || detector.esteTextOstil(titlu)) {
            throw new ValidationException(
                    "Documentul conține instrucțiuni suspecte (posibil prompt injection) și a fost respins.");
        }
        Utilizator admin = utilizatorCurent.obtine();
        DocumentOficial salvat = incarcaIntern(codDocument.trim().toUpperCase(Locale.ROOT),
                titlu.trim(), sursa.trim(), categorie,
                (versiune == null || versiune.isBlank()) ? "v1.0" : versiune.trim(),
                continut, admin);
        audit.inregistreaza(TipActiune.INCARCARE_DOCUMENT_RAG, "DocumentOficial", salvat.getId(),
                detalii("cod", salvat.getCodDocument(), "fragmente", salvat.getFragmente().size(),
                        "categorie", salvat.getCategorie().name()));
        return new DocumentSumar(
                salvat.getId(), salvat.getCodDocument(), salvat.getTitlu(), salvat.getSursa(),
                salvat.getCategorie().name(), salvat.getVersiune(), salvat.isActiv(),
                salvat.getFragmente().size(), admin.getNume(), salvat.getIncarcatLa());
    }

    @Transactional
    public void dezactiveazaDocument(Long id) {
        DocumentOficial doc = documente.findById(id)
                .orElseThrow(() -> new ResursaInexistentaException("Document oficial", id));
        doc.setActiv(false);
        audit.inregistreaza(TipActiune.INCARCARE_DOCUMENT_RAG, "DocumentOficial", doc.getId(),
                detalii("cod", doc.getCodDocument(), "activ", false));
    }

    @Transactional(readOnly = true)
    public List<FragmentPotrivit> cautaFragmente(String interogare, int topK) {
        if (interogare == null || interogare.isBlank()) {
            return List.of();
        }
        String qCurat = detector.curataPentruDate(interogare);
        double[] vecQ = vectorizator.vectorizeaza(qCurat);
        List<FragmentDocument> toate = fragmente.findByDocumentActivTrueOrderByDocumentIdAscOrdineAsc();
        List<FragmentPotrivit> gasite = new ArrayList<>();
        for (FragmentDocument f : toate) {
            double scor = vectorizator.scorHibrid(qCurat, vecQ, f.getVectorJson(), f.getTokeniCuvinte());
            if (scor >= PRAG_RELEVANTA) {
                gasite.add(new FragmentPotrivit(
                        f.getDocument().getCodDocument(),
                        f.getDocument().getTitlu(),
                        f.getDocument().getSursa(),
                        f.getSectiune(),
                        f.getContinut(),
                        Math.round(scor * 1000.0) / 1000.0
                ));
            }
        }
        gasite.sort(Comparator.comparingDouble(FragmentPotrivit::scor).reversed());
        return gasite.stream().limit(Math.max(1, topK)).toList();
    }

    /**
     * Evaluare automată a calității RAG (IMPLEMENTARE.md — Etapa 4): rulează un set de întrebări
     * etalon (cu și fără sursă) și măsoară acuratețea regăsirii și a citărilor.
     */
    @Transactional(readOnly = true)
    public RezultatEvaluareRag evalueazaCalitateRag() {
        record Caz(String intrebare, String codAsteptat) {
        }
        List<Caz> cazuri = List.of(
                new Caz("Care e procedura de evacuare a unui cămin de bătrâni?", "ISU-PROC-01"),
                new Caz("Câți litri de apă potabilă pe zi sunt necesari în adăpost conform normelor?", "DSU-NORM-02"),
                new Caz("Ce echipament trebuie pentru evacuare din zonă inundată și barcă?", "ISU-INUND-03"),
                new Caz("Ce facem după un cutremur cu clădiri cu fisuri și triaj răniți?", "ISU-CUTR-04"),
                new Caz("Care este rețeta de cozonac cu nucă și stafide?", null)
        );
        int corecte = 0;
        List<DetaliuEvaluare> detalii = new ArrayList<>();
        for (Caz caz : cazuri) {
            List<FragmentPotrivit> rez = cautaFragmente(caz.intrebare(), 2);
            String gasit = rez.isEmpty() ? null : rez.get(0).codDocument();
            boolean ok = (caz.codAsteptat() == null && gasit == null)
                    || (caz.codAsteptat() != null && caz.codAsteptat().equals(gasit));
            if (ok) {
                corecte++;
            }
            detalii.add(new DetaliuEvaluare(caz.intrebare(), caz.codAsteptat(), gasit, ok));
        }
        double acuratete = cazuri.isEmpty() ? 0.0 : (double) corecte / cazuri.size();
        return new RezultatEvaluareRag(cazuri.size(), corecte, Math.round(acuratete * 1000.0) / 10.0, detalii);
    }

    private DocumentOficial incarcaIntern(String cod, String titlu, String sursa, CategorieDocument categorie,
                                          String versiune, String continut, Utilizator autor) {
        DocumentOficial doc = documente.findByCodDocument(cod).orElse(null);
        if (doc == null) {
            doc = new DocumentOficial(cod, titlu, sursa, categorie, versiune, autor, LocalDateTime.now(clock));
        } else {
            doc.setTitlu(titlu);
            doc.setSursa(sursa);
            doc.setCategorie(categorie);
            doc.setVersiune(versiune);
            doc.setActiv(true);
            doc.stergeFragmente();
        }

        List<SectiuneText> sectiuni = imparteInSectiuni(continut);
        int idx = 1;
        for (SectiuneText s : sectiuni) {
            String textIndexare = titlu + " " + s.sectiune() + " " + s.continut();
            String vecJson = vectorizator.serializeazaVector(vectorizator.vectorizeaza(textIndexare));
            String tokeni = vectorizator.serializeazaTokeni(textIndexare);
            doc.adaugaFragment(s.sectiune(), idx++, s.continut(), vecJson, tokeni);
        }
        DocumentOficial salvat = documente.saveAndFlush(doc);
        sincronizeazaPgVectorDacaDisponibil(salvat);
        return salvat;
    }

    private void sincronizeazaPgVectorDacaDisponibil(DocumentOficial doc) {
        if (!existaPgVector()) {
            return;
        }
        for (FragmentDocument f : doc.getFragmente()) {
            try {
                jdbc.update("UPDATE fragment_document SET embedding = CAST(? AS vector) WHERE id = ?",
                        f.getVectorJson(), f.getId());
            } catch (Exception ex) {
                log.debug("Sincronizarea pgvector pe fragment_document a fost omisă: {}", ex.getMessage());
            }
        }
    }

    private boolean existaPgVector() {
        if (arePgVector != null) {
            return arePgVector;
        }
        try {
            Integer cnt = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.columns WHERE table_name = 'fragment_document' AND column_name = 'embedding'",
                    Integer.class);
            arePgVector = cnt != null && cnt > 0;
        } catch (Exception ex) {
            arePgVector = false;
        }
        return arePgVector;
    }

    private static List<SectiuneText> imparteInSectiuni(String continut) {
        List<SectiuneText> rezultat = new ArrayList<>();
        if (continut == null || continut.isBlank()) {
            return rezultat;
        }
        String sectiuneCurenta = "General";
        StringBuilder buffer = new StringBuilder();
        for (String linie : continut.split("\\R")) {
            String t = linie.trim();
            if (t.startsWith("#")) {
                if (!buffer.isEmpty()) {
                    rezultat.add(new SectiuneText(sectiuneCurenta, buffer.toString().trim()));
                    buffer.setLength(0);
                }
                sectiuneCurenta = t.replaceFirst("^#+\\s*", "").trim();
                if (sectiuneCurenta.isBlank()) {
                    sectiuneCurenta = "General";
                }
            } else if (t.isBlank()) {
                if (buffer.length() > 420) {
                    rezultat.add(new SectiuneText(sectiuneCurenta, buffer.toString().trim()));
                    buffer.setLength(0);
                } else if (!buffer.isEmpty()) {
                    buffer.append(' ');
                }
            } else {
                if (!buffer.isEmpty()) {
                    buffer.append(' ');
                }
                buffer.append(t);
            }
        }
        if (!buffer.isEmpty()) {
            rezultat.add(new SectiuneText(sectiuneCurenta, buffer.toString().trim()));
        }
        return rezultat;
    }

    private record SectiuneText(String sectiune, String continut) {
    }

    public record DocumentSumar(
            Long id,
            String codDocument,
            String titlu,
            String sursa,
            String categorie,
            String versiune,
            boolean activ,
            int numarFragmente,
            String incarcatDe,
            LocalDateTime incarcatLa
    ) {
    }

    public record FragmentPotrivit(
            String codDocument,
            String titluDocument,
            String sursa,
            String sectiune,
            String continut,
            double scor
    ) {
    }

    public record DetaliuEvaluare(String intrebare, String codAsteptat, String codGasit, boolean corect) {
    }

    public record RezultatEvaluareRag(int totalIntrebari, int corecte, double acurateteProcent,
                                      List<DetaliuEvaluare> detalii) {
    }
}
