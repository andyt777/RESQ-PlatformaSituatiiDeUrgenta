package ro.upb.resq;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import ro.upb.resq.config.DataInitializer;
import ro.upb.resq.ml.MlClient;
import ro.upb.resq.ml.MlProperties;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.Judet;
import ro.upb.resq.model.enums.NivelUrgenta;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.JudetRepository;
import ro.upb.resq.security.CriptareAesGcmService;
import ro.upb.resq.security.stocare.StocareCaptchaMemorie;
import ro.upb.resq.security.stocare.StocareCaptchaRedis;
import ro.upb.resq.security.stocare.StocareRataMemorie;
import ro.upb.resq.security.stocare.StocareRataRedis;
import ro.upb.resq.service.RetentieDateService;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:resq_etapa7;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
        "spring.task.scheduling.enabled=false"
})
class ProtectieOperareEtapa7Test {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private CerereAjutorRepository cereriRepo;
    @Autowired private JudetRepository judeteRepo;
    @Autowired private RetentieDateService retentieService;

    @Test
    void criptareAes256GcmPeCampuriSiRotireChei() {
        // 1. Verificare în baza de date că descrierea și adresa sunt criptate (enc:v1:...), iar coordonatele rămân în clar
        Map<String, Object> rand = jdbc.queryForMap(
                "SELECT id, descriere, adresa, latitudine, longitudine FROM cerere_ajutor LIMIT 1");
        String descriereDb = String.valueOf(rand.get("descriere"));
        String adresaDb = String.valueOf(rand.get("adresa"));
        assertThat(descriereDb).startsWith("enc:v1:");
        assertThat(adresaDb).startsWith("enc:v1:");
        assertThat(((Number) rand.get("latitudine")).doubleValue()).isBetween(43.0, 49.0);

        // 2. Prin JPA, entitatea citește automat textul clar decriptat
        CerereAjutor entitate = cereriRepo.findById(((Number) rand.get("id")).longValue()).orElseThrow();
        assertThat(entitate.getDescriere()).doesNotStartWith("enc:");
        assertThat(entitate.getAdresa()).doesNotStartWith("enc:");

        // 3. Test rotire cheie: text criptat cu cheie v1 poate fi decriptat de instanța v2 (cu cheie-veche = v1)
        CriptareAesGcmService v1 = CriptareAesGcmService.pentruTeste("cheie-initiala-32-caractere-abc!", "", "v1");
        CriptareAesGcmService v2 = CriptareAesGcmService.pentruTeste("cheie-noua-rotita-32-caractere!!",
                "cheie-initiala-32-caractere-abc!", "v2");
        String cifratV1 = v1.cripteaza("Strada Secretă nr. 42, ap. 7");
        assertThat(cifratV1).startsWith("enc:v1:");
        assertThat(v2.decripteaza(cifratV1)).isEqualTo("Strada Secretă nr. 42, ap. 7");
        String cifratV2 = v2.cripteaza("Date noi");
        assertThat(cifratV2).startsWith("enc:v2:");
        assertThat(v2.decripteaza(cifratV2)).isEqualTo("Date noi");
    }

    @Test
    void refreshTokenHttpOnlyCuCsrfRotireSiObservabilitateActuator() throws Exception {
        // 1. Login emite cookie HttpOnly resq_refresh + resq_csrf + header X-Correlation-Id
        MvcResult loginRes = mvc.perform(post("/api/auth/login")
                        .header("X-Correlation-Id", "cid-test-12345678")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "email", "admin@resq.ro", "parola", DataInitializer.PAROLA_ADMIN))))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Correlation-Id", "cid-test-12345678"))
                .andReturn();

        List<String> setCookies = loginRes.getResponse().getHeaders("Set-Cookie");
        assertThat(setCookies).anyMatch(c -> c.contains("resq_refresh=") && c.contains("HttpOnly") && c.contains("SameSite=Strict"));
        String refreshVal = extrageCookie(setCookies, "resq_refresh");
        String csrfVal = extrageCookie(setCookies, "resq_csrf");
        assertThat(refreshVal).isNotBlank();
        assertThat(csrfVal).isNotBlank();

        // 2. Refresh fără header CSRF → 403
        mvc.perform(post("/api/auth/refresh")
                        .cookie(new Cookie("resq_refresh", refreshVal), new Cookie("resq_csrf", csrfVal)))
                .andExpect(status().isForbidden());

        // 3. Refresh valid cu CSRF → 200 + token nou; refolosirea cookie-ului vechi e respinsă (401)
        MvcResult refRes = mvc.perform(post("/api/auth/refresh")
                        .header("X-Resq-Csrf", csrfVal)
                        .cookie(new Cookie("resq_refresh", refreshVal), new Cookie("resq_csrf", csrfVal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();
        String tokenAdmin = json.readTree(refRes.getResponse().getContentAsString()).get("token").asText();

        mvc.perform(post("/api/auth/refresh")
                        .header("X-Resq-Csrf", csrfVal)
                        .cookie(new Cookie("resq_refresh", refreshVal), new Cookie("resq_csrf", csrfVal)))
                .andExpect(status().isUnauthorized());

        // 4. Actuator health public + metrics protejat pentru ADMIN + telemetrie client
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mvc.perform(get("/actuator/metrics")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/metrics").header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk());
        mvc.perform(post("/api/telemetrie/erori-client")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mesaj\":\"Eroare test UI\",\"ruta\":\"/cerere\",\"componenta\":\"ErrorBoundary\"}"))
                .andExpect(status().isAccepted());
    }

    @Test
    void retentie90ZileAnonimizeazaCererileVechiSiPastreazaStatisticile() {
        Judet gl = judeteRepo.findByCod("GL").orElseThrow();
        CerereAjutor veche = new CerereAjutor("RQ-99999", "$2a$10$hash",
                "Descriere personală veche de peste 90 de zile", "Str. Personală nr. 99",
                45.435312, 28.008045, 3, true, false, NivelUrgenta.RIDICAT, gl);
        veche.setStatus(StatusCerere.REZOLVATA);
        veche.setDataRezolvare(LocalDateTime.now().minusDays(95));
        CerereAjutor salvata = cereriRepo.save(veche);

        int numar = retentieService.anonimizeazaCereriExpirate();
        assertThat(numar).isGreaterThanOrEqualTo(1);

        CerereAjutor dupa = cereriRepo.findById(salvata.getId()).orElseThrow();
        assertThat(dupa.getDescriere()).isEqualTo(RetentieDateService.TEXT_ANONIMIZAT);
        assertThat(dupa.getAdresa()).isEqualTo(RetentieDateService.TEXT_ANONIMIZAT);
        assertThat(dupa.getLatitudine()).isEqualTo(45.44);
        assertThat(dupa.getLongitudine()).isEqualTo(28.01);
        assertThat(dupa.getAnonimizataLa()).isNotNull();
        assertThat(dupa.getNrPersoane()).isEqualTo(3); // statisticile rămân
    }

    @Test
    void lantHashAuditIntactApoiDetecteazaFalsificareaDirectaInBaza() throws Exception {
        String tokenAdmin = login("admin@resq.ro", DataInitializer.PAROLA_ADMIN);
        // Generăm o intrare de audit prin logout/creare județ sau folosim endpoint-ul de audit
        mvc.perform(post("/api/admin/judete")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cod\":\"ZZ\",\"nume\":\"Județ Test Audit\"}"))
                .andExpect(status().isCreated());
        // Creăm un adăpost pentru a adăuga sigur o intrare @Auditat cu lanț SHA-256
        mvc.perform(post("/api/adaposturi")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nume\":\"Adăpost Audit\",\"adresa\":\"Str. Audit 1\",\"latitudine\":45.43,"
                                + "\"longitudine\":28.0,\"capacitate\":50,\"ocupare\":0,\"judetCod\":\"GL\"}"))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/admin/audit/verificare").header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.intact").value(true));

        // Simulăm o modificare neautorizată direct în baza de date (bypass JPA)
        Long ultimulId = jdbc.queryForObject("SELECT MAX(id) FROM jurnal_audit", Long.class);
        assertThat(ultimulId).isNotNull();
        jdbc.update("UPDATE jurnal_audit SET detalii = '{\"falsificat\":true}' WHERE id = ?", ultimulId);

        mvc.perform(get("/api/admin/audit/verificare").header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.intact").value(false))
                .andExpect(jsonPath("$.primaIntrareCoruptaId").value(ultimulId));

        // Curățăm rândul falsificat ca să nu afecteze alte teste care folosesc aceeași bază
        jdbc.update("DELETE FROM jurnal_audit WHERE id = ?", ultimulId);
    }

    @Test
    @SuppressWarnings("unchecked")
    void douaImplementariStocareMemorieSiRedisPlusContractMl() throws Exception {
        // 1. Interfața StocareRata & StocareCaptcha: implementarea în memorie
        StocareRataMemorie rataMem = new StocareRataMemorie();
        Instant acum = Instant.now();
        assertThat(rataMem.permite("k1", 2, Duration.ofMinutes(1), acum)).isTrue();
        assertThat(rataMem.permite("k1", 2, Duration.ofMinutes(1), acum)).isTrue();
        assertThat(rataMem.permite("k1", 2, Duration.ofMinutes(1), acum)).isFalse();

        StocareCaptchaMemorie capMem = new StocareCaptchaMemorie();
        capMem.salveaza("c1", 7, Duration.ofMinutes(5), acum.plusSeconds(300));
        assertThat(capMem.consuma("c1", acum)).contains(7);
        assertThat(capMem.consuma("c1", acum)).isEmpty(); // o singură folosire

        // 2. A doua implementare (Redis) pe aceleași interfețe
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ZSetOperations<String, String> zset = mock(ZSetOperations.class);
        ValueOperations<String, String> vals = mock(ValueOperations.class);
        when(redis.opsForZSet()).thenReturn(zset);
        when(redis.opsForValue()).thenReturn(vals);
        when(zset.zCard(anyString())).thenReturn(0L, 2L);
        when(vals.getAndDelete("resq:captcha:c2")).thenReturn("9", (String) null);

        StocareRataRedis rataRedis = new StocareRataRedis(redis);
        assertThat(rataRedis.numeImplementare()).isEqualTo("REDIS");
        assertThat(rataRedis.permite("k1", 2, Duration.ofMinutes(1), acum)).isTrue();
        assertThat(rataRedis.permite("k1", 2, Duration.ofMinutes(1), acum)).isFalse();

        StocareCaptchaRedis capRedis = new StocareCaptchaRedis(redis);
        assertThat(capRedis.numeImplementare()).isEqualTo("REDIS");
        capRedis.salveaza("c2", 9, Duration.ofMinutes(5), acum.plusSeconds(300));
        assertThat(capRedis.consuma("c2", acum)).contains(9);
        assertThat(capRedis.consuma("c2", acum)).isEmpty();

        // 3. Test de contract Backend <-> ML: MlClient trimite token + schema JSON așteptată și parsează răspunsul
        HttpServer stubMl = HttpServer.create(new InetSocketAddress(0), 0);
        stubMl.createContext("/predict/urgenta", ex -> {
            assertThat(ex.getRequestHeaders().getFirst("X-Internal-Token")).isEqualTo("tok-contract");
            byte[] resp = "{\"nivelSugerat\":\"CRITIC\",\"incredere\":0.94,\"cuvinteCheie\":[\"raniti\",\"apa\"]}"
                    .getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json");
            ex.sendResponseHeaders(200, resp.length);
            ex.getResponseBody().write(resp);
            ex.close();
        });
        stubMl.start();
        try {
            MlProperties props = new MlProperties("http://127.0.0.1:" + stubMl.getAddress().getPort(),
                    Duration.ofSeconds(1), Duration.ofSeconds(2), Duration.ofSeconds(5), "tok-contract", true);
            MlClient client = new MlClient(props);
            var pred = client.clasificaUrgenta("Avem persoane rănite și fără apă");
            assertThat(pred).isPresent();
            assertThat(pred.get().getNivelSugerat()).isEqualTo(NivelUrgenta.CRITIC);
            assertThat(pred.get().getIncredere()).isGreaterThan(0.9);
        } finally {
            stubMl.stop(0);
        }
    }

    private String login(String email, String parola) throws Exception {
        MvcResult res = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", email, "parola", parola))))
                .andExpect(status().isOk())
                .andReturn();
        return json.readTree(res.getResponse().getContentAsString()).get("token").asText();
    }

    private String extrageCookie(List<String> setCookies, String nume) {
        for (String sc : setCookies) {
            if (sc.startsWith(nume + "=")) {
                int semi = sc.indexOf(';');
                return sc.substring(nume.length() + 1, semi > 0 ? semi : sc.length());
            }
        }
        return "";
    }
}
