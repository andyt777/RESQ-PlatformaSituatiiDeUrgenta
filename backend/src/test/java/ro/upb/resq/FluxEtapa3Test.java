package ro.upb.resq;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;
import ro.upb.resq.config.DataInitializer;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.GrupDuplicat;
import ro.upb.resq.model.entity.JurnalAudit;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.model.enums.TipActiune;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.CorecturaUrgentaRepository;
import ro.upb.resq.repository.GrupDuplicatRepository;
import ro.upb.resq.repository.JurnalAuditRepository;
import ro.upb.resq.service.CaptchaService;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Fluxul complet al Etapei 3 prin API, pe datele de test (profil dev) și cu captcha pornit:
 * cetățean → coordonator → voluntar → cetățean, blocarea după coduri greșite, administrare.
 * Testele rulează în ordine și construiesc unul pe altul; ultimul verifică jurnalul de audit.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:resq_flux3;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1",
        "resq.protectie.captcha-activ=true"})
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class FluxEtapa3Test {

    private static final Pattern CAPTCHA = Pattern.compile("^(\\d+) ([+-]) (\\d+) = \\?$");

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private CerereAjutorRepository cereri;
    @Autowired private CorecturaUrgentaRepository corecturi;
    @Autowired private GrupDuplicatRepository grupuri;
    @Autowired private JurnalAuditRepository jurnal;
    @Autowired private TransactionTemplate tranzactie;

    private String admin;
    private String coordonator;
    private String codUrmarire;
    private String codConfirmare;
    private long cerereId;

    // ---------------------------------------------------------------- cetățeanul

    @Test
    @Order(1)
    void cetateanulTrimiteCerereaCuCaptcha() throws Exception {
        admin = login("admin@resq.ro", DataInitializer.PAROLA_ADMIN);
        coordonator = login("coordonator@resq.ro", DataInitializer.PAROLA_COORDONATOR);

        // Fără captcha → 400.
        mvc.perform(post("/api/cereri").contentType(MediaType.APPLICATION_JSON).content(formular(null, null, "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.eroare").value("CaptchaInvalid"));

        // Câmpul capcană completat → respins fără explicație.
        JsonNode captcha = citeste(mvc.perform(get("/api/captcha")));
        mvc.perform(post("/api/cereri").contentType(MediaType.APPLICATION_JSON)
                        .content(formular(captcha.get("id").asText(), rezolva(captcha), "http://bot")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mesaj").value(CaptchaService.MESAJ_ESEC));

        captcha = citeste(mvc.perform(get("/api/captcha")));
        JsonNode creata = citeste(mvc.perform(post("/api/cereri").contentType(MediaType.APPLICATION_JSON)
                        .content(formular(captcha.get("id").asText(), rezolva(captcha), "")))
                .andExpect(status().isCreated()));
        codUrmarire = creata.get("codUrmarire").asText();
        codConfirmare = creata.get("codConfirmare").asText();
        cerereId = cereri.findByCodUrmarire(codUrmarire).orElseThrow().getId();

        mvc.perform(get("/api/cereri/{cod}", codUrmarire)).andExpect(jsonPath("$.status").value("NOUA"));
    }

    // ---------------------------------------------------------------- coordonatorul

    @Test
    @Order(2)
    void coordonatorulVedeCoadaSiSchimbaNivelul() throws Exception {
        JsonNode coada = citeste(mvc.perform(cu(get("/api/cereri/coada").param("judet", "GL"), coordonator)));
        assertThat(StreamSupport.stream(coada.spliterator(), false).map(n -> n.get("id").asLong()))
                .contains(cerereId);
        assertThat(StreamSupport.stream(coada.spliterator(), false).map(n -> n.get("status").asText()))
                .containsOnly("NOUA");
        assertThat(StreamSupport.stream(coada.spliterator(), false).map(n -> n.get("scor").asDouble()).toList())
                .isSortedAccordingTo((a, b) -> Double.compare(b, a));

        mvc.perform(cu(put("/api/cereri/{id}/nivel", cerereId), coordonator)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nivelUrgenta\":\"CRITIC\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nivelUrgenta").value("CRITIC"));
        // ML lipsește (sugestie null), deci alegerea coordonatorului devine o corectură.
        assertThat(corecturi.findByCerereId(cerereId)).hasSize(1);
    }

    @Test
    @Order(3)
    void coordonatorulAlocaCerereaPropusa() throws Exception {
        JsonNode propunere = citeste(mvc.perform(cu(post("/api/cereri/{id}/alocare", cerereId), coordonator))
                .andExpect(status().isOk()));

        mvc.perform(cu(put("/api/cereri/{id}/alocare", cerereId), coordonator)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(alocare(propunere.get("adapostId").asLong(), propunere.get("voluntarId").asLong())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVA"))
                .andExpect(jsonPath("$.codConfirmare").doesNotExist());

        // A doua alocare a aceleiași cereri: tranziție invalidă.
        mvc.perform(cu(post("/api/cereri/{id}/alocare", cerereId), coordonator)).andExpect(status().isConflict());
        mvc.perform(get("/api/cereri/{cod}", codUrmarire)).andExpect(jsonPath("$.status").value("ALOCATA"));
    }

    // ---------------------------------------------------------------- voluntarul

    @Test
    @Order(4)
    void voluntarulPornesteSiFinalizeazaCuCodul() throws Exception {
        // În Galați, singurul voluntar disponibil din datele de test este voluntar4 (Elena).
        String voluntar = login("voluntar4@resq.ro", DataInitializer.PAROLA_VOLUNTAR);
        long misiuneId = misiuneaCererii(voluntar, cerereId).get("id").asLong();

        mvc.perform(cu(put("/api/misiuni/{id}/pornire", misiuneId), voluntar)).andExpect(status().isOk());

        // Cod greșit → 400, iar încercarea rămâne salvată (tranzacția NU se anulează).
        finalizare(voluntar, misiuneId, gresit(codConfirmare)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mesaj", containsString("Mai ai 4")));
        assertThat(misiuneaCererii(voluntar, cerereId).get("incercariRamase").asInt()).isEqualTo(4);

        finalizare(voluntar, misiuneId, codConfirmare).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FINALIZATA"));

        // Cetățeanul vede REZOLVATA.
        mvc.perform(get("/api/cereri/{cod}", codUrmarire))
                .andExpect(jsonPath("$.status").value("REZOLVATA"))
                .andExpect(jsonPath("$.dataRezolvare").exists());
    }

    @Test
    @Order(5)
    void cinciCoduriGresiteBlocheazaMisiuneaIarCoordonatorulIntervine() throws Exception {
        // voluntar@resq.ro are în datele de test o misiune IN_LIVRARE (cod 123456).
        String voluntar = login("voluntar@resq.ro", DataInitializer.PAROLA_VOLUNTAR);
        JsonNode misiune = StreamSupport.stream(citeste(mvc.perform(cu(get("/api/voluntari/misiuni"), voluntar)))
                        .spliterator(), false)
                .filter(m -> m.get("status").asText().equals("IN_LIVRARE")).findFirst().orElseThrow();
        long misiuneId = misiune.get("id").asLong();

        for (int i = 0; i < 5; i++) {
            finalizare(voluntar, misiuneId, "000000").andExpect(status().isBadRequest());
        }
        finalizare(voluntar, misiuneId, DataInitializer.COD_CONFIRMARE_TEST).andExpect(status().isConflict());

        JsonNode alerte = citeste(mvc.perform(cu(get("/api/alerte"), coordonator)));
        assertThat(StreamSupport.stream(alerte.spliterator(), false)
                .anyMatch(a -> a.get("tip").asText().equals("MISIUNE_BLOCATA")
                        && a.get("misiuneId").asLong() == misiuneId)).isTrue();

        mvc.perform(cu(put("/api/misiuni/{id}/deblocare", misiuneId), coordonator))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.blocata").value(false))
                .andExpect(jsonPath("$.incercariRamase").value(5));

        mvc.perform(cu(put("/api/misiuni/{id}/finalizare-manuala", misiuneId), coordonator)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motiv\":\"Cetățeanul a pierdut codul; confirmat telefonic.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FINALIZATA"));
    }

    @Test
    @Order(6)
    void coordonatorulAlegeAltVoluntarDecatCelPropus() throws Exception {
        JsonNode coada = citeste(mvc.perform(cu(get("/api/cereri/coada").param("judet", "GL"), coordonator)));
        JsonNode faraRaniti = StreamSupport.stream(coada.spliterator(), false)
                .filter(c -> !c.get("areRaniti").asBoolean() && c.get("descriere").asText().contains("apă potabilă"))
                .findFirst().orElseThrow();
        long id = faraRaniti.get("id").asLong();
        JsonNode propunere = citeste(mvc.perform(cu(post("/api/cereri/{id}/alocare", id), coordonator))
                .andExpect(status().isOk()));

        long altVoluntar = voluntariDisponibiliGl().stream()
                .filter(v -> v != propunere.get("voluntarId").asLong()).findFirst().orElseThrow();
        mvc.perform(cu(put("/api/cereri/{id}/alocare", id), coordonator).contentType(MediaType.APPLICATION_JSON)
                        .content(alocare(propunere.get("adapostId").asLong(), altVoluntar)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.voluntarId").value(altVoluntar));
    }

    @Test
    @Order(7)
    void coordonatorulUnesteDuplicatele() throws Exception {
        // Grupurile le creează serviciul ML în Etapa 5; aici simulăm unul.
        List<Long> ids = tranzactie.execute(t -> {
            List<CerereAjutor> noi = cereri.findByStatus(StatusCerere.NOUA).stream().limit(2).toList();
            GrupDuplicat grup = new GrupDuplicat();
            noi.forEach(grup::adaugaCerere);
            grupuri.save(grup);
            return noi.stream().map(CerereAjutor::getId).toList();
        });
        JsonNode grup = citeste(mvc.perform(cu(get("/api/cereri/duplicate"), coordonator))).get(0);
        assertThat(grup.get("cereri").size()).isEqualTo(2);

        mvc.perform(cu(put("/api/cereri/duplicate/{id}", grup.get("id").asLong()), coordonator)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cerereReprezentativaId\":" + ids.get(0) + "}"))
                .andExpect(status().isNoContent());

        assertThat(cereri.findById(ids.get(1)).orElseThrow().getStatus()).isEqualTo(StatusCerere.DUPLICAT);
        assertThat(cereri.findById(ids.get(0)).orElseThrow().getStatus()).isEqualTo(StatusCerere.NOUA);
    }

    // ---------------------------------------------------------------- administratorul

    @Test
    @Order(8)
    void adminulAdministreazaAdaposturiSiConturi() throws Exception {
        JsonNode adapost = citeste(mvc.perform(cu(post("/api/adaposturi"), admin).contentType(MediaType.APPLICATION_JSON)
                        .content(adapostJson(0)))
                .andExpect(status().isCreated()));
        mvc.perform(cu(put("/api/adaposturi/{id}", adapost.get("id").asLong()), admin)
                        .contentType(MediaType.APPLICATION_JSON).content(adapostJson(10)))
                .andExpect(status().isOk());

        String voluntarNou = """
                {"nume":"Dan Voluntar","email":"Dan@Resq.ro","parola":"ParolaNoua1!","rol":"VOLUNTAR",
                 "telefon":"0740123456","judetCod":"GL","abilitati":["PRIM_AJUTOR"]}""";
        mvc.perform(cu(post("/api/admin/utilizatori"), admin).contentType(MediaType.APPLICATION_JSON).content(voluntarNou))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("dan@resq.ro"))
                .andExpect(jsonPath("$.judetCod").value("GL"));
        mvc.perform(cu(post("/api/admin/utilizatori"), admin).contentType(MediaType.APPLICATION_JSON).content(voluntarNou))
                .andExpect(status().isConflict());
        mvc.perform(cu(post("/api/admin/utilizatori"), admin).contentType(MediaType.APPLICATION_JSON)
                        .content(voluntarNou.replace("0740123456", "12345").replace("Dan@", "alt@")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mesaj", containsString("telefon")));

        login("dan@resq.ro", "ParolaNoua1!");
    }

    @Test
    @Order(9)
    void fiecareTipDeActiuneAreCelPutinOIntrareInJurnal() throws Exception {
        // Reantrenarea se auditează și când serviciul ML e oprit (ca în profilul de test).
        mvc.perform(cu(post("/api/ml/reantrenare/urgenta"), admin)).andExpect(status().isOk());

        Set<TipActiune> inregistrate = jurnal.findAll().stream().map(JurnalAudit::getActiune).collect(Collectors.toSet());

        // DECONECTARE și acțiunile Etapelor 2 și 4 au propriile teste dedicate.
        assertThat(inregistrate).containsExactlyInAnyOrderElementsOf(
                EnumSet.complementOf(EnumSet.of(
                        TipActiune.DECONECTARE,
                        TipActiune.CREARE_INCIDENT,
                        TipActiune.INCHIDERE_INCIDENT,
                        TipActiune.GESTIONARE_ZONA_HARTA,
                        TipActiune.VERIFICARE_CERERE,
                        TipActiune.INCARCARE_DOCUMENT_RAG,
                        TipActiune.RAPORT_POST_INCIDENT,
                        TipActiune.TRANSFER_STOC_SUGESTIE,
                        TipActiune.INSCRIERE_VOLUNTAR,
                        TipActiune.FORTARE_PRAG_EFORT,
                        TipActiune.EVALUARE_CLADIRE,
                        TipActiune.REVENDICARE_CERERE,
                        TipActiune.ANULARE_REVENDICARE,
                        TipActiune.CHECKIN_QR_ADAPOST,
                        TipActiune.ACTUALIZARE_FACILITATE,
                        TipActiune.PUBLICARE_ANUNT,
                        TipActiune.CONTACTARE_VULNERABIL)));

        // Filtrarea din endpoint-ul de audit.
        mvc.perform(cu(get("/api/admin/audit").param("actiune", "MISCARE_STOC").param("dimensiune", "5"), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElemente", greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.continut[*].actiune", everyItem(is("MISCARE_STOC"))))
                .andExpect(jsonPath("$.continut[0].detalii", containsString("inainte")))
                .andExpect(jsonPath("$.continut[0].utilizatorNume").value("Ioana Coordonator"));
    }

    // ---------------------------------------------------------------- utilitare

    private String login(String email, String parola) throws Exception {
        return citeste(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"parola\":\"" + parola + "\"}"))
                .andExpect(status().isOk())).get("token").asText();
    }

    private MockHttpServletRequestBuilder cu(MockHttpServletRequestBuilder cerere, String token) {
        return cerere.header("Authorization", "Bearer " + token);
    }

    private JsonNode citeste(ResultActions rezultat) throws Exception {
        return json.readTree(rezultat.andReturn().getResponse().getContentAsString());
    }

    private static int rezolva(JsonNode captcha) {
        Matcher m = CAPTCHA.matcher(captcha.get("intrebare").asText());
        assertThat(m.matches()).isTrue();
        int a = Integer.parseInt(m.group(1));
        int b = Integer.parseInt(m.group(3));
        return m.group(2).equals("+") ? a + b : a - b;
    }

    private static String formular(String captchaId, Integer raspuns, String website) {
        return """
                {"descriere":"Apa a intrat în casă, avem nevoie de apă potabilă","adresa":"Str. Brăilei 7, Galați",
                 "latitudine":45.437,"longitudine":28.009,"nrPersoane":2,"nivelUrgenta":"RIDICAT","judetCod":"GL",
                 "resurse":[{"resursaId":1,"cantitate":5}],
                 "captchaId":%s,"captchaRaspuns":%s,"website":"%s"}"""
                .formatted(captchaId == null ? "null" : "\"" + captchaId + "\"", raspuns, website);
    }

    private static String alocare(long adapostId, long voluntarId) {
        return "{\"adapostId\":" + adapostId + ",\"voluntarId\":" + voluntarId + "}";
    }

    private static String adapostJson(int ocupare) {
        return """
                {"nume":"Sala de test","adresa":"Str. Test 1, Galați","latitudine":45.44,"longitudine":28.02,
                 "capacitate":40,"ocupare":%d,"judetCod":"GL"}""".formatted(ocupare);
    }

    private static String gresit(String cod) {
        return cod.equals("000000") ? "111111" : "000000";
    }

    private ResultActions finalizare(String token, long misiuneId, String cod) throws Exception {
        return mvc.perform(cu(put("/api/misiuni/{id}/finalizare", misiuneId), token)
                .contentType(MediaType.APPLICATION_JSON).content("{\"codConfirmare\":\"" + cod + "\"}"));
    }

    private JsonNode misiuneaCererii(String token, long idCerere) throws Exception {
        return StreamSupport.stream(citeste(mvc.perform(cu(get("/api/voluntari/misiuni"), token))).spliterator(), false)
                .filter(m -> m.get("cerereId").asLong() == idCerere).findFirst().orElseThrow();
    }

    private List<Long> voluntariDisponibiliGl() throws Exception {
        return StreamSupport.stream(citeste(mvc.perform(cu(get("/api/admin/utilizatori"), admin))).spliterator(), false)
                .filter(u -> "GL".equals(u.path("judetCod").asText()) && u.path("disponibil").asBoolean())
                .map(u -> u.get("voluntarId").asLong())
                .toList();
    }
}
