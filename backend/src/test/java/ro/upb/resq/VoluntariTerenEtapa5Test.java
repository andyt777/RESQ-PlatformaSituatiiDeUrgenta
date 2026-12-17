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
import ro.upb.resq.model.entity.CheckInSiguranta;
import ro.upb.resq.model.entity.Misiune;
import ro.upb.resq.model.entity.TuraVoluntar;
import ro.upb.resq.model.enums.StareNotificare;
import ro.upb.resq.model.enums.TipAlerta;
import ro.upb.resq.model.enums.TipZonaHarta;
import ro.upb.resq.repository.AlertaRepository;
import ro.upb.resq.repository.CheckInSigurantaRepository;
import ro.upb.resq.repository.MisiuneRepository;
import ro.upb.resq.repository.NotificareOutboxRepository;
import ro.upb.resq.repository.TuraVoluntarRepository;
import ro.upb.resq.service.CheckInSigurantaService;
import ro.upb.resq.service.NotificareOutboxService;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Teste de integrare pentru Etapa 5 — Voluntarii pe teren. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:resq_etapa5;MODE=PostgreSQL;"
        + "DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1")
class VoluntariTerenEtapa5Test {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private NotificareOutboxService outboxService;
    @Autowired private NotificareOutboxRepository outboxRepo;
    @Autowired private CheckInSigurantaService checkInService;
    @Autowired private CheckInSigurantaRepository checkInRepo;
    @Autowired private TuraVoluntarRepository tureRepo;
    @Autowired private MisiuneRepository misiuniRepo;
    @Autowired private AlertaRepository alerteRepo;

    private String login(String email, String parola) throws Exception {
        String r = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"parola\":\"" + parola + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(r).get("token").asText();
    }

    @Test
    void inscrierePublicaVoluntarCuAbilitatiNoiSiAprobareCuNotificareOutbox() throws Exception {
        String creata = mvc.perform(post("/api/inscrieri-voluntari")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nume": "Radu Inginer",
                                  "email": "radu.inginer@resq-test.ro",
                                  "telefon": "0745111222",
                                  "judetCod": "GL",
                                  "zona": "Galați Centru / Țiglina",
                                  "disponibilitateText": "Seara și weekend",
                                  "motivatie": "Experiență 4x4 și evaluare clădiri",
                                  "abilitati": ["MASINA_4X4", "INGINER_STRUCTURIST", "PSIHOLOG"],
                                  "consimtamantGdpr": true
                                }"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.stare").value("IN_ASTEPTARE"))
                .andReturn().getResponse().getContentAsString();
        long inscriereId = json.readTree(creata).get("id").asLong();

        String tokenCoord = login("coordonator@resq.ro", DataInitializer.PAROLA_COORDONATOR);
        String aprobata = mvc.perform(put("/api/inscrieri-voluntari/" + inscriereId + "/aproba")
                        .header("Authorization", "Bearer " + tokenCoord))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stare").value("APROBATA"))
                .andExpect(jsonPath("$.parolaTemporara").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        String parolaTemp = json.readTree(aprobata).get("parolaTemporara").asText();

        // Noul voluntar se autentifică și își pornește tura + se abonează la Web Push
        String tokenNou = login("radu.inginer@resq-test.ro", parolaTemp);
        mvc.perform(post("/api/voluntari/ture/pornire")
                        .header("Authorization", "Bearer " + tokenNou)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pragOre\":6,\"pragMisiuni\":3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activa").value(true))
                .andExpect(jsonPath("$.pragOre").value(6));

        mvc.perform(post("/api/notificari/push/abonament")
                        .header("Authorization", "Bearer " + tokenNou)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"endpoint\":\"https://push.example/sub/radu\",\"p256dh\":\"k1\",\"auth\":\"a1\"}"))
                .andExpect(status().isOk());

        // Worker-ul livrează notificările din outbox
        int livrate = outboxService.proceseazaOutbox();
        assertThat(livrate).isGreaterThanOrEqualTo(1);
        assertThat(outboxRepo.findAll()).anyMatch(n -> n.getStare() == StareNotificare.TRIMISA);
    }

    @Test
    void limitaDeEfortFortareAuditataLivrareFaraContactSiCheckInExpirat() throws Exception {
        String tokenCoord = login("coordonator@resq.ro", DataInitializer.PAROLA_COORDONATOR);
        String tokenVol = login("voluntar@resq.ro", DataInitializer.PAROLA_VOLUNTAR);

        // Voluntarul pornește tura cu prag 1 misiune și îl atinge
        String turaJson = mvc.perform(post("/api/voluntari/ture/pornire")
                        .header("Authorization", "Bearer " + tokenVol)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pragOre\":8,\"pragMisiuni\":1}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long turaId = json.readTree(turaJson).get("id").asLong();
        long voluntarId = json.readTree(turaJson).get("voluntarId").asLong();

        TuraVoluntar tura = tureRepo.findById(turaId).orElseThrow();
        tura.inregistreazaMisiuneFinalizata();
        tureRepo.saveAndFlush(tura);

        mvc.perform(get("/api/voluntari/ture/curenta")
                        .header("Authorization", "Bearer " + tokenVol))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pestePrag").value(true))
                .andExpect(jsonPath("$.sfatPauza", containsString("pauză")));

        // Creăm o cerere NOUA în GL
        String cJson = mvc.perform(post("/api/cereri")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "descriere": "Familie izolată în epidemie, avem nevoie de apă fără contact",
                                  "adresa": "Str. Brăilei 99, Galați",
                                  "latitudine": 45.435,
                                  "longitudine": 28.055,
                                  "nrPersoane": 3,
                                  "areVulnerabili": false,
                                  "areRaniti": false,
                                  "nivelUrgenta": "RIDICAT",
                                  "judetCod": "GL",
                                  "consimtamantGdpr": true,
                                  "resurse": [{"resursaId": 1, "cantitate": 2}]
                                }"""))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String cod = json.readTree(cJson).get("codUrmarire").asText();

        String coadaJson = mvc.perform(get("/api/cereri/coada").param("judet", "GL")
                        .header("Authorization", "Bearer " + tokenCoord))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long cerereId = -1;
        for (JsonNode n : json.readTree(coadaJson)) {
            if (cod.equals(n.get("codUrmarire").asText())) {
                cerereId = n.get("id").asLong();
            }
        }
        assertThat(cerereId).isPositive();

        String adapJson = mvc.perform(get("/api/adaposturi").param("judet", "GL")
                        .header("Authorization", "Bearer " + tokenCoord))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long adapostId = json.readTree(adapJson).get(0).get("id").asLong();

        // Fără forțare, voluntarul peste prag este respins cu 409
        mvc.perform(put("/api/cereri/" + cerereId + "/alocare")
                        .header("Authorization", "Bearer " + tokenCoord)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"adapostId\":" + adapostId + ",\"voluntarId\":" + voluntarId + "}"))
                .andExpect(status().isConflict());

        // Cu forțare + motiv explicit + livrare fără contact → 200 OK + notificare outbox
        String misiuneJson = mvc.perform(put("/api/cereri/" + cerereId + "/alocare")
                        .header("Authorization", "Bearer " + tokenCoord)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"adapostId\":" + adapostId + ",\"voluntarId\":" + voluntarId
                                + ",\"forteazaPestePrag\":true,\"motivFortare\":\"Singurul disponibil în sector\","
                                + "\"livrareFaraContact\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.livrareFaraContact").value(true))
                .andReturn().getResponse().getContentAsString();
        long misiuneId = json.readTree(misiuneJson).get("id").asLong();

        // Check-in de siguranță expirat → alertă calmă „Voluntar fără confirmare”
        Misiune misiune = misiuniRepo.findById(misiuneId).orElseThrow();
        LocalDateTime trecut = LocalDateTime.now().minusMinutes(20);
        checkInRepo.saveAndFlush(new CheckInSiguranta(
                misiune, misiune.getVoluntar(), "Zonă inundată Șendreni", TipZonaHarta.INUNDATA,
                trecut.minusMinutes(15), trecut));

        int alerteNoi = checkInService.verificaExpirate();
        assertThat(alerteNoi).isGreaterThanOrEqualTo(1);
        assertThat(alerteRepo.findAll()).anySatisfy(a -> {
            assertThat(a.getTip()).isEqualTo(TipAlerta.VOLUNTAR_FARA_CONFIRMARE);
            assertThat(a.getMesaj()).contains("Voluntar fără confirmare").doesNotContain("în pericol");
        });
    }
}
