package ro.upb.resq.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import ro.upb.resq.config.DataInitializer;
import ro.upb.resq.config.Etapa6DataInitializer;
import ro.upb.resq.model.enums.Rol;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Accesul pe roluri (SPEC 6.11, 6.15): 401 fără token, 403 cu rol greșit, acces cu rolul corect. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:resq_securitate;MODE=PostgreSQL;"
        + "DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SecuritateAccesTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;

    private final Map<Rol, String> tokenuri = new EnumMap<>(Rol.class);

    @BeforeAll
    void autentificare() throws Exception {
        tokenuri.put(Rol.ADMIN, login("admin@resq.ro", DataInitializer.PAROLA_ADMIN));
        tokenuri.put(Rol.COORDONATOR, login("coordonator@resq.ro", DataInitializer.PAROLA_COORDONATOR));
        tokenuri.put(Rol.VOLUNTAR, login("voluntar@resq.ro", DataInitializer.PAROLA_VOLUNTAR));
        tokenuri.put(Rol.SPITAL, login("spital@resq.ro", Etapa6DataInitializer.PAROLA_SPITAL));
        tokenuri.put(Rol.PARTENER, login("partener@resq.ro", Etapa6DataInitializer.PAROLA_PARTENER));
        tokenuri.put(Rol.INGINER, login("inginer@resq.ro", Etapa6DataInitializer.PAROLA_INGINER));
    }

    private String login(String email, String parola) throws Exception {
        String raspuns = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"parola\":\"" + parola + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(raspuns).get("token").asText();
    }

    private static final String ADAPOST_VALID = """
            {"nume":"Sala Test","adresa":"Str. Test 1","latitudine":45.43,"longitudine":28.0,
             "capacitate":100,"ocupare":0,"judetCod":"GL"}""";

    /** Endpoint protejat: metodă, cale, corp valid (ca validarea să nu răspundă înaintea autorizării), roluri permise. */
    static Stream<Arguments> endpointuriProtejate() {
        return Stream.of(
                Arguments.of(HttpMethod.POST, "/api/auth/logout", null, Set.of(Rol.values())),
                Arguments.of(HttpMethod.PUT, "/api/cereri/duplicate/1", "{\"respinge\":true}", Set.of(Rol.COORDONATOR)),
                Arguments.of(HttpMethod.POST, "/api/adaposturi", ADAPOST_VALID, Set.of(Rol.ADMIN, Rol.COORDONATOR)),
                Arguments.of(HttpMethod.PUT, "/api/adaposturi/1", ADAPOST_VALID, Set.of(Rol.ADMIN, Rol.COORDONATOR)),
                Arguments.of(HttpMethod.PUT, "/api/alerte/1/citita", null, Set.of(Rol.COORDONATOR)),
                Arguments.of(HttpMethod.PUT, "/api/misiuni/1/finalizare", "{\"codConfirmare\":\"123456\"}", Set.of(Rol.VOLUNTAR)),
                Arguments.of(HttpMethod.PUT, "/api/misiuni/1/finalizare-manuala",
                        "{\"motiv\":\"Cetățeanul a pierdut codul\"}", Set.of(Rol.COORDONATOR)),
                Arguments.of(HttpMethod.GET, "/api/cereri/coada", null, Set.of(Rol.COORDONATOR)),
                Arguments.of(HttpMethod.PUT, "/api/cereri/1/nivel", "{\"nivelUrgenta\":\"MEDIU\"}", Set.of(Rol.COORDONATOR)),
                Arguments.of(HttpMethod.POST, "/api/cereri/1/alocare", null, Set.of(Rol.COORDONATOR)),
                Arguments.of(HttpMethod.PUT, "/api/cereri/1/alocare", "{\"adapostId\":1,\"voluntarId\":1}", Set.of(Rol.COORDONATOR)),
                Arguments.of(HttpMethod.GET, "/api/cereri/duplicate", null, Set.of(Rol.COORDONATOR)),
                Arguments.of(HttpMethod.GET, "/api/adaposturi", null, Set.of(Rol.ADMIN, Rol.COORDONATOR)),
                Arguments.of(HttpMethod.GET, "/api/adaposturi/1/stocuri", null, Set.of(Rol.ADMIN, Rol.COORDONATOR)),
                Arguments.of(HttpMethod.POST, "/api/stocuri/1/miscari", "{\"tip\":\"INTRARE\",\"cantitate\":1}", Set.of(Rol.COORDONATOR)),
                Arguments.of(HttpMethod.GET, "/api/stocuri/1/miscari", null, Set.of(Rol.COORDONATOR)),
                Arguments.of(HttpMethod.GET, "/api/alerte", null, Set.of(Rol.COORDONATOR)),
                Arguments.of(HttpMethod.GET, "/api/voluntari", null, Set.of(Rol.COORDONATOR, Rol.ADMIN)),
                Arguments.of(HttpMethod.GET, "/api/voluntari/profil", null, Set.of(Rol.VOLUNTAR)),
                Arguments.of(HttpMethod.GET, "/api/voluntari/misiuni", null, Set.of(Rol.VOLUNTAR)),
                Arguments.of(HttpMethod.PUT, "/api/voluntari/disponibilitate", "{\"disponibil\":true}", Set.of(Rol.VOLUNTAR)),
                Arguments.of(HttpMethod.POST, "/api/voluntari/sincronizare", "{\"actiuni\":[]}", Set.of(Rol.VOLUNTAR)),
                Arguments.of(HttpMethod.PUT, "/api/misiuni/1/pornire", null, Set.of(Rol.VOLUNTAR)),
                Arguments.of(HttpMethod.PUT, "/api/misiuni/1/deblocare", null, Set.of(Rol.COORDONATOR)),
                Arguments.of(HttpMethod.GET, "/api/admin/utilizatori", null, Set.of(Rol.ADMIN)),
                Arguments.of(HttpMethod.GET, "/api/admin/judete", null, Set.of(Rol.ADMIN)),
                Arguments.of(HttpMethod.GET, "/api/admin/audit", null, Set.of(Rol.ADMIN)),
                Arguments.of(HttpMethod.GET, "/api/ml/health", null, Set.of(Rol.ADMIN, Rol.COORDONATOR)),
                Arguments.of(HttpMethod.GET, "/api/ml/metrici", null, Set.of(Rol.ADMIN, Rol.COORDONATOR)),
                Arguments.of(HttpMethod.GET, "/api/ml/corecturi", null, Set.of(Rol.ADMIN)),
                Arguments.of(HttpMethod.POST, "/api/ml/reantrenare/urgenta", null, Set.of(Rol.ADMIN)),
                Arguments.of(HttpMethod.GET, "/api/rapoarte", null, Set.of(Rol.COORDONATOR)),
                Arguments.of(HttpMethod.GET, "/api/rapoarte/csv", null, Set.of(Rol.COORDONATOR)),
                Arguments.of(HttpMethod.GET, "/api/cereri/harta", null, Set.of(Rol.COORDONATOR)),
                Arguments.of(HttpMethod.PUT, "/api/cereri/1/verificare", "{\"stareVerificare\":\"CONFIRMATA_OFICIAL\"}", Set.of(Rol.COORDONATOR)),
                Arguments.of(HttpMethod.GET, "/api/incidente", null, Set.of(Rol.ADMIN, Rol.COORDONATOR)),
                Arguments.of(HttpMethod.GET, "/api/incidente/configurari", null, Set.of(Rol.ADMIN, Rol.COORDONATOR)),
                Arguments.of(HttpMethod.GET, "/api/predare-tura", null, Set.of(Rol.COORDONATOR)),
                Arguments.of(HttpMethod.GET, "/api/cautare?q=GL", null, Set.of(Rol.ADMIN, Rol.COORDONATOR)),
                Arguments.of(HttpMethod.GET, "/api/cereri/1/notite", null, Set.of(Rol.ADMIN, Rol.COORDONATOR)),
                Arguments.of(HttpMethod.GET, "/api/evenimente/stream", null, Set.of(Rol.ADMIN, Rol.COORDONATOR)),
                Arguments.of(HttpMethod.GET, "/api/ai/status", null, Set.of(Rol.ADMIN, Rol.COORDONATOR)),
                Arguments.of(HttpMethod.POST, "/api/ai/copilot", "{\"intrebare\":\"Care e procedura?\"}", Set.of(Rol.ADMIN, Rol.COORDONATOR)),
                Arguments.of(HttpMethod.GET, "/api/ai/rezumat-tura", null, Set.of(Rol.ADMIN, Rol.COORDONATOR)),
                Arguments.of(HttpMethod.GET, "/api/rag/documente", null, Set.of(Rol.ADMIN, Rol.COORDONATOR)),
                Arguments.of(HttpMethod.GET, "/api/rag/evaluare", null, Set.of(Rol.ADMIN, Rol.COORDONATOR)),
                Arguments.of(HttpMethod.POST, "/api/rag/documente",
                        "{\"codDocument\":\"TEST-DOC\",\"titlu\":\"Test\",\"sursa\":\"ISU\",\"categorie\":\"PROCEDURA_ISU\",\"continut\":\"Continut test\"}",
                        Set.of(Rol.ADMIN)),
                Arguments.of(HttpMethod.GET, "/api/rapoarte-post-incident", null, Set.of(Rol.ADMIN, Rol.COORDONATOR)),
                Arguments.of(HttpMethod.GET, "/api/ml/feedback/sumar", null, Set.of(Rol.ADMIN, Rol.COORDONATOR)),
                Arguments.of(HttpMethod.GET, "/api/ml/prognoza-zone", null, Set.of(Rol.ADMIN, Rol.COORDONATOR)),
                Arguments.of(HttpMethod.GET, "/api/ml/sugestii-transfer-stoc", null, Set.of(Rol.ADMIN, Rol.COORDONATOR)),
                Arguments.of(HttpMethod.GET, "/api/inscrieri-voluntari", null, Set.of(Rol.ADMIN, Rol.COORDONATOR)),
                Arguments.of(HttpMethod.GET, "/api/voluntari/efort", null, Set.of(Rol.ADMIN, Rol.COORDONATOR)),
                Arguments.of(HttpMethod.GET, "/api/voluntari/ture/curenta", null, Set.of(Rol.VOLUNTAR)),
                Arguments.of(HttpMethod.GET, "/api/voluntari/checkin/active", null, Set.of(Rol.VOLUNTAR)),
                Arguments.of(HttpMethod.GET, "/api/notificari/outbox", null, Set.of(Rol.ADMIN, Rol.COORDONATOR)),
                Arguments.of(HttpMethod.GET, "/api/spitale/mele", null, Set.of(Rol.SPITAL, Rol.ADMIN, Rol.COORDONATOR)),
                Arguments.of(HttpMethod.GET, "/api/disparuti", null, Set.of(Rol.ADMIN, Rol.COORDONATOR, Rol.PARTENER)),
                Arguments.of(HttpMethod.GET, "/api/cladiri/evaluari", null, Set.of(Rol.INGINER, Rol.ADMIN, Rol.COORDONATOR, Rol.PARTENER)),
                Arguments.of(HttpMethod.GET, "/api/vulnerabili", null, Set.of(Rol.ADMIN, Rol.COORDONATOR)),
                Arguments.of(HttpMethod.GET, "/api/parteneri/3w", null, Set.of(Rol.PARTENER, Rol.ADMIN, Rol.COORDONATOR)),
                Arguments.of(HttpMethod.GET, "/api/parteneri/cereri", null, Set.of(Rol.PARTENER, Rol.ADMIN, Rol.COORDONATOR)),
                Arguments.of(HttpMethod.GET, "/api/replay", null, Set.of(Rol.PARTENER, Rol.ADMIN, Rol.COORDONATOR)));
    }

    private MockHttpServletRequestBuilder cerere(HttpMethod metoda, String cale, String corp) {
        MockHttpServletRequestBuilder cerere = request(metoda, cale);
        return corp == null ? cerere : cerere.contentType(MediaType.APPLICATION_JSON).content(corp);
    }

    @ParameterizedTest(name = "{0} {1} fără token → 401")
    @MethodSource("endpointuriProtejate")
    void faraTokenDa401(HttpMethod metoda, String cale, String corp, Set<Rol> permise) throws Exception {
        mvc.perform(cerere(metoda, cale, corp))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.eroare").value("Neautentificat"));
    }

    @ParameterizedTest(name = "{0} {1} cu rol nepermis → 403")
    @MethodSource("endpointuriProtejate")
    void rolNepermisDa403(HttpMethod metoda, String cale, String corp, Set<Rol> permise) throws Exception {
        for (Rol rol : Rol.values()) {
            if (!permise.contains(rol)) {
                mvc.perform(cerere(metoda, cale, corp).header("Authorization", "Bearer " + tokenuri.get(rol)))
                        .andExpect(status().isForbidden())
                        .andExpect(jsonPath("$.eroare").value("AccesInterzis"));
            }
        }
    }

    @ParameterizedTest(name = "{0} {1} cu rol permis → nu e 401/403")
    @MethodSource("endpointuriProtejate")
    void rolPermisTreceDeSecuritate(HttpMethod metoda, String cale, String corp, Set<Rol> permise) throws Exception {
        if (metoda != HttpMethod.GET) {
            return; // operațiile de scriere sunt verificate în fluxurile de integrare
        }
        for (Rol rol : permise) {
            int cod = mvc.perform(cerere(metoda, cale, corp).header("Authorization", "Bearer " + tokenuri.get(rol)))
                    .andReturn().getResponse().getStatus();
            assertThat(cod).as(rol + " pe " + cale).isNotIn(401, 403);
        }
    }

    @Test
    void tokenInvalidSauFalsificatDa401() throws Exception {
        String falsificat = tokenuri.get(Rol.VOLUNTAR).substring(0, tokenuri.get(Rol.VOLUNTAR).length() - 2) + "xx";

        mvc.perform(get("/api/alerte").header("Authorization", "Bearer " + falsificat))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/alerte").header("Authorization", "Bearer nu-e-un-jwt"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void endpointurilePubliceNuCerToken() throws Exception {
        mvc.perform(get("/api/judete")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(42));
        mvc.perform(get("/api/resurse")).andExpect(status().isOk());
        mvc.perform(get("/api/captcha")).andExpect(status().isOk()).andExpect(jsonPath("$.intrebare").exists());
        mvc.perform(get("/api/cereri/RQ-22222")).andExpect(status().isNotFound()); // 404, nu 401
        mvc.perform(get("/api/grivei/sfaturi").param("tip", "CUTREMUR")).andExpect(status().isOk());
        mvc.perform(get("/api/grivei/rucsac")).andExpect(status().isOk());
        mvc.perform(post("/api/ai/extrage-cerere").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"suntem 4, bunicul e ranit, nu mai avem apa\"}"))
                .andExpect(status().isOk());
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    }

    @Test
    void loginulGresitDaAcelasiMesajPentruEmailInexistentSiParolaGresita() throws Exception {
        for (String corp : new String[]{
                "{\"email\":\"admin@resq.ro\",\"parola\":\"gresita\"}",
                "{\"email\":\"nimeni@resq.ro\",\"parola\":\"gresita\"}"}) {
            mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(corp))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.mesaj").value("Email sau parolă greșite."));
        }
    }

    @Test
    void loginulCorectIntoarceRolulSiNuParola() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\" Coordonator@resq.ro \",\"parola\":\"" + DataInitializer.PAROLA_COORDONATOR + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("COORDONATOR"))
                .andExpect(jsonPath("$.tip").value("Bearer"))
                .andExpect(jsonPath("$.parola").doesNotExist())
                .andExpect(jsonPath("$.parolaCriptata").doesNotExist());
    }

    @Test
    void schimbareaParoleiInvalideazaTokenurileVechi() throws Exception {
        String cont = """
                {"nume":"Cont Test","email":"%s","parola":"%s","rol":"COORDONATOR"}""";
        long id = json.readTree(mvc.perform(post("/api/admin/utilizatori").header("Authorization", "Bearer " + tokenuri.get(Rol.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON).content(cont.formatted("schimbare@resq.ro", "ParolaVeche1!")))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asLong();
        String tokenVechi = login("schimbare@resq.ro", "ParolaVeche1!");
        mvc.perform(get("/api/alerte").header("Authorization", "Bearer " + tokenVechi)).andExpect(status().isOk());

        mvc.perform(request(HttpMethod.PUT, "/api/admin/utilizatori/" + id).header("Authorization", "Bearer " + tokenuri.get(Rol.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON).content(cont.formatted("schimbare@resq.ro", "ParolaNoua22!")))
                .andExpect(status().isOk());

        mvc.perform(get("/api/alerte").header("Authorization", "Bearer " + tokenVechi)).andExpect(status().isUnauthorized());
        String tokenNou = login("schimbare@resq.ro", "ParolaNoua22!");
        mvc.perform(get("/api/alerte").header("Authorization", "Bearer " + tokenNou)).andExpect(status().isOk());
    }

    @Test
    void retrogradareaInvalideazaImediatTokenulDeAdmin() throws Exception {
        String admin2 = """
                {"nume":"Admin Doi","email":"admin2@resq.ro","parola":"ParolaAdmin2!","rol":"%s"}""";
        long id = json.readTree(mvc.perform(post("/api/admin/utilizatori").header("Authorization", "Bearer " + tokenuri.get(Rol.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON).content(admin2.formatted("ADMIN")))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asLong();
        String tokenAdmin2 = login("admin2@resq.ro", "ParolaAdmin2!");

        String fara = admin2.replace(",\"parola\":\"ParolaAdmin2!\"", "");
        mvc.perform(request(HttpMethod.PUT, "/api/admin/utilizatori/" + id).header("Authorization", "Bearer " + tokenuri.get(Rol.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON).content(fara.formatted("COORDONATOR")))
                .andExpect(status().isOk());

        // Tokenul vechi (cu rolul ADMIN) nu mai poate crea conturi.
        mvc.perform(get("/api/admin/utilizatori").header("Authorization", "Bearer " + tokenAdmin2))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutInvalideazaToateTokenurileContuluiSiIntraInJurnal() throws Exception {
        // Cont separat: logout-ul ar invalida tokenurile partajate ale celorlalte teste.
        String cont = """
                {"nume":"Cont Logout","email":"logout@resq.ro","parola":"ParolaLogout1!","rol":"COORDONATOR"}""";
        mvc.perform(post("/api/admin/utilizatori").header("Authorization", "Bearer " + tokenuri.get(Rol.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON).content(cont))
                .andExpect(status().isCreated());
        String token1 = login("logout@resq.ro", "ParolaLogout1!");
        String token2 = login("logout@resq.ro", "ParolaLogout1!"); // alt dispozitiv
        mvc.perform(get("/api/alerte").header("Authorization", "Bearer " + token2)).andExpect(status().isOk());

        mvc.perform(post("/api/auth/logout").header("Authorization", "Bearer " + token1))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/alerte").header("Authorization", "Bearer " + token1)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/alerte").header("Authorization", "Bearer " + token2)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/logout").header("Authorization", "Bearer " + token1))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/audit").param("actiune", "DECONECTARE")
                        .header("Authorization", "Bearer " + tokenuri.get(Rol.ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.continut[0].actiune").value("DECONECTARE"))
                .andExpect(jsonPath("$.continut[0].utilizatorNume").value("Cont Logout"));

        // Un login nou funcționează în continuare.
        String tokenNou = login("logout@resq.ro", "ParolaLogout1!");
        mvc.perform(get("/api/alerte").header("Authorization", "Bearer " + tokenNou)).andExpect(status().isOk());
    }

    @Test
    void listaUtilizatorilorNuContineParole() throws Exception {
        String raspuns = mvc.perform(get("/api/admin/utilizatori").header("Authorization", "Bearer " + tokenuri.get(Rol.ADMIN)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(raspuns).doesNotContain("parola").doesNotContain("$2a$");
    }
}
