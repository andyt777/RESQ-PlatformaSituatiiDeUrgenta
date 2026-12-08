package ro.upb.resq;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import ro.upb.resq.config.DataInitializer;
import ro.upb.resq.model.enums.StatusMisiune;
import ro.upb.resq.repository.MisiuneRepository;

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
        "spring.datasource.url=jdbc:h2:mem:resq_sync_offline;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1"
})
class SincronizareOfflineTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private MisiuneRepository misiuni;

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
}
