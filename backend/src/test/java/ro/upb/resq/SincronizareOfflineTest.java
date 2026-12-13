package ro.upb.resq;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import ro.upb.resq.config.DataInitializer;
import ro.upb.resq.model.dto.ActiuneOfflineRequest;
import ro.upb.resq.model.dto.RezultatActiuneOfflineDto;
import ro.upb.resq.model.entity.Misiune;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.entity.Voluntar;
import ro.upb.resq.model.enums.StatusMisiune;
import ro.upb.resq.model.enums.TipActiuneOffline;
import ro.upb.resq.repository.MisiuneRepository;
import ro.upb.resq.repository.UtilizatorRepository;
import ro.upb.resq.repository.VoluntarRepository;
import ro.upb.resq.security.UtilizatorAutentificat;
import ro.upb.resq.service.SincronizareService;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Flux de sincronizare offline: pornire + finalizare în lot și idempotență la retrimitere (SPEC 7.3). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:resq_sync_offline;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000"
})
class SincronizareOfflineTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private MisiuneRepository misiuni;
    @Autowired private UtilizatorRepository utilizatori;
    @Autowired private VoluntarRepository voluntari;
    @Autowired private SincronizareService sincronizare;
    @Autowired private JdbcTemplate jdbc;

    private String login(String email, String parola) throws Exception {
        String raspuns = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"parola\":\"" + parola + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(raspuns).get("token").asText();
    }

    @Test
    void sincronizeazaPornireSiFinalizareInOrdineSiIgnoraRetrimiterea() throws Exception {
        // voluntar2 are o misiune ACTIVA din DataInitializer, cu codul de test 123456
        String tokenVoluntar = login("voluntar2@resq.ro", DataInitializer.PAROLA_VOLUNTAR);

        // Profilul voluntarului raportează disponibilitatea inițială
        mvc.perform(get("/api/voluntari/profil").header("Authorization", "Bearer " + tokenVoluntar))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.disponibil").value(false));

        String listaMisiuni = mvc.perform(get("/api/voluntari/misiuni")
                        .header("Authorization", "Bearer " + tokenVoluntar))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode misiuniJson = json.readTree(listaMisiuni);
        long misiuneId = misiuniJson.get(0).get("id").asLong();

        String corp = """
                {
                  "actiuni": [
                    {"id": "uuid-pornire-1", "tip": "PORNIRE", "misiuneId": %d, "moment": "2026-12-08T10:00:00"},
                    {"id": "uuid-finalizare-1", "tip": "FINALIZARE", "misiuneId": %d, "codConfirmare": "%s", "moment": "2026-12-08T10:15:00"}
                  ]
                }
                """.formatted(misiuneId, misiuneId, DataInitializer.COD_CONFIRMARE_TEST);

        // Prima sincronizare: ambele reușesc în ordine
        mvc.perform(post("/api/voluntari/sincronizare")
                        .header("Authorization", "Bearer " + tokenVoluntar)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corp))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].succes").value(true))
                .andExpect(jsonPath("$[0].duplicat").value(false))
                .andExpect(jsonPath("$[1].succes").value(true))
                .andExpect(jsonPath("$[1].duplicat").value(false))
                .andExpect(jsonPath("$[1].misiune.status").value("FINALIZATA"));

        assertThat(misiuni.findById(misiuneId).orElseThrow().getStatus()).isEqualTo(StatusMisiune.FINALIZATA);

        // Retrimiterea exact aceluiași lot: idempotentă (duplicat=true, succes=true, fără eroare de tranziție)
        mvc.perform(post("/api/voluntari/sincronizare")
                        .header("Authorization", "Bearer " + tokenVoluntar)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corp))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].succes").value(true))
                .andExpect(jsonPath("$[0].duplicat").value(true))
                .andExpect(jsonPath("$[1].succes").value(true))
                .andExpect(jsonPath("$[1].duplicat").value(true));

        // Coordonatorul poate lista voluntarii disponibili din GL pentru alocări
        String tokenCoord = login("coordonator@resq.ro", DataInitializer.PAROLA_COORDONATOR);
        mvc.perform(get("/api/voluntari?judet=GL&disponibil=true")
                        .header("Authorization", "Bearer " + tokenCoord))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").isNumber());
    }

    /**
     * Același telefon retrimite simultan aceeași acțiune (ex. două taburi, sau retry după timeout).
     * Acțiunea trebuie executată o singură dată: o evidență, o intrare de audit, un singur rezultat „nou”.
     */
    @Test
    void douaRetrimiteriSimultaneAleAceleiasiActiuniOExecutaOSinguraData() throws Exception {
        // voluntar3 are o misiune ACTIVA din DataInitializer.
        Utilizator cont = utilizatori.findByEmail("voluntar3@resq.ro").orElseThrow();
        Voluntar voluntar = voluntari.findByUtilizatorId(cont.getId()).orElseThrow();
        Misiune misiune = misiuni.findByVoluntarId(voluntar.getId()).stream()
                .filter(m -> m.getStatus() == StatusMisiune.ACTIVA)
                .findFirst().orElseThrow();
        ActiuneOfflineRequest actiune = new ActiuneOfflineRequest("uuid-concurent-1", TipActiuneOffline.PORNIRE,
                misiune.getId(), null, null);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<RezultatActiuneOfflineDto>> viitoare = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            viitoare.add(executor.submit(() -> {
                autentifica(cont);
                try {
                    start.await();
                    return sincronizare.sincronizeaza(List.of(actiune)).get(0);
                } finally {
                    SecurityContextHolder.clearContext();
                }
            }));
        }
        start.countDown();
        List<RezultatActiuneOfflineDto> rezultate = new ArrayList<>();
        for (Future<RezultatActiuneOfflineDto> viitor : viitoare) {
            rezultate.add(viitor.get(30, TimeUnit.SECONDS));
        }
        executor.shutdown();

        // Exact un rezultat „executat acum”; celălalt e duplicatul memorat sau un conflict de reîncercat.
        assertThat(rezultate).filteredOn(r -> r.isSucces() && !r.isDuplicat()).hasSize(1);
        assertThat(rezultate).allMatch(r -> r.isDuplicat() && r.isSucces()
                || !r.isDuplicat() && r.isSucces()
                || SincronizareService.MESAJ_CONFLICT.equals(r.getMesaj()));

        assertThat(misiuni.findById(misiune.getId()).orElseThrow().getStatus()).isEqualTo(StatusMisiune.IN_LIVRARE);
        assertThat(jdbc.queryForObject("select count(*) from actiune_offline where cod_actiune = ?",
                Integer.class, "uuid-concurent-1")).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "select count(*) from jurnal_audit where actiune = 'PORNIRE_MISIUNE' and entitate_id = ?",
                Integer.class, misiune.getId())).isEqualTo(1);
    }

    @Test
    void idempotentaPeStareSiMesajGenericPentruMisiuneStrainaSauInexistenta() throws Exception {
        // voluntar@resq.ro are o misiune deja IN_LIVRARE; voluntar4 are misiuni FINALIZATE (străine pentru el).
        String token = login("voluntar@resq.ro", DataInitializer.PAROLA_VOLUNTAR);
        long misiuneProprie = json.readTree(mvc.perform(get("/api/voluntari/misiuni")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).get(0).get("id").asLong();
        Utilizator altCont = utilizatori.findByEmail("voluntar4@resq.ro").orElseThrow();
        long misiuneStraina = misiuni.findByVoluntarId(
                voluntari.findByUtilizatorId(altCont.getId()).orElseThrow().getId()).get(0).getId();

        String corp = """
                {
                  "actiuni": [
                    {"id": "uuid-stare-1", "tip": "PORNIRE", "misiuneId": %d},
                    {"id": "uuid-straina-1", "tip": "PORNIRE", "misiuneId": %d},
                    {"id": "uuid-inexistenta-1", "tip": "PORNIRE", "misiuneId": 999999}
                  ]
                }
                """.formatted(misiuneProprie, misiuneStraina);

        mvc.perform(post("/api/voluntari/sincronizare")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corp))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].succes").value(true))
                .andExpect(jsonPath("$[0].duplicat").value(false))
                .andExpect(jsonPath("$[0].mesaj").value(SincronizareService.MESAJ_DEJA_IN_STARE))
                .andExpect(jsonPath("$[0].misiune.status").value("IN_LIVRARE"))
                .andExpect(jsonPath("$[1].succes").value(false))
                .andExpect(jsonPath("$[1].mesaj").value(SincronizareService.MESAJ_INACCESIBILA))
                .andExpect(jsonPath("$[2].succes").value(false))
                .andExpect(jsonPath("$[2].mesaj").value(SincronizareService.MESAJ_INACCESIBILA));

        // Misiunea străină nu a fost atinsă, iar pentru ea nu s-a memorat nimic.
        assertThat(jdbc.queryForObject("select count(*) from actiune_offline where cod_actiune in (?, ?)",
                Integer.class, "uuid-straina-1", "uuid-inexistenta-1")).isZero();
    }

    private static void autentifica(Utilizator utilizator) {
        var identitate = new UtilizatorAutentificat(utilizator.getId(), utilizator.getEmail(), utilizator.getRol());
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                identitate, null, List.of(new SimpleGrantedAuthority(identitate.autoritate()))));
    }
}
