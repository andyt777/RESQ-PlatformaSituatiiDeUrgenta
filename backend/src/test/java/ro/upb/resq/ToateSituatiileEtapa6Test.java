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
import org.springframework.test.web.servlet.MvcResult;
import ro.upb.resq.config.DataInitializer;
import ro.upb.resq.config.Etapa6DataInitializer;
import ro.upb.resq.model.entity.Adapost;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.FacilitateCritica;
import ro.upb.resq.model.entity.Localitate;
import ro.upb.resq.model.entity.Resursa;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.repository.AdapostRepository;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.FacilitateCriticaRepository;
import ro.upb.resq.repository.LocalitateRepository;
import ro.upb.resq.repository.ResursaRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:resq_etapa6;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
        "spring.task.scheduling.enabled=false"
})
class ToateSituatiileEtapa6Test {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private FacilitateCriticaRepository facilitatiRepo;
    @Autowired private ResursaRepository resurseRepo;
    @Autowired private AdapostRepository adaposturiRepo;
    @Autowired private LocalitateRepository localitatiRepo;
    @Autowired private CerereAjutorRepository cereriRepo;

    @Test
    void facilitatiCriticeSpitaleCereriInstitutionaleSiQrCheckIn() throws Exception {
        // 1. Public GET /api/facilitati expune toate cele 4 tipuri din ierarhia sigilată FacilitateCritica
        MvcResult rezFac = mvc.perform(get("/api/facilitati"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode listaFac = json.readTree(rezFac.getResponse().getContentAsString());
        assertThat(listaFac.size()).isGreaterThanOrEqualTo(4);
        List<FacilitateCritica> toate = facilitatiRepo.gasesteToateCuJudet();
        assertThat(toate).allSatisfy(f -> assertThat(FacilitateCritica.descriePeHarta(f)).isNotBlank());

        // 2. Contul SPITAL își actualizează paturile și trimite cerere instituțională cu prioritate separată
        String tokenSpital = login("spital@resq.ro", Etapa6DataInitializer.PAROLA_SPITAL);
        Long spitalId = facilitatiRepo.gasesteSpitale().get(0).getId();
        Long resursaId = resurseRepo.findAll().get(0).getId();

        mvc.perform(put("/api/spitale/" + spitalId + "/capacitate")
                        .header("Authorization", "Bearer " + tokenSpital)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "paturiLibere", 12, "paturiAtiLibere", 2, "stare", "AGLOMERAT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stare").value("AGLOMERAT"))
                .andExpect(jsonPath("$.paturiLibere").value(12));

        mvc.perform(post("/api/spitale/cereri-institutionale")
                        .header("Authorization", "Bearer " + tokenSpital)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "spitalId", spitalId,
                                "descriere", "Necesar urgent de apă sterilă și truse sanitare pentru UPU.",
                                "nivelUrgenta", "CRITIC",
                                "resurse", List.of(Map.of("resursaId", resursaId, "cantitate", 25))))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codUrmarire").isNotEmpty());

        // 3. Inginerul structurist marchează un adăpost ca PERICULOASA → QR check-in respins; apoi SIGURA → reușește
        String tokenInginer = login("inginer@resq.ro", Etapa6DataInitializer.PAROLA_INGINER);
        String tokenCoord = login("coordonator@resq.ro", DataInitializer.PAROLA_COORDONATOR);
        Adapost adapost = adaposturiRepo.findToateCuJudet().get(0);
        int ocupareInitiala = adapost.getOcupare();

        mvc.perform(post("/api/cladiri/evaluari")
                        .header("Authorization", "Bearer " + tokenInginer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "adresa", adapost.getAdresa(),
                                "latitudine", adapost.getLatitudine(),
                                "longitudine", adapost.getLongitudine(),
                                "judetCod", adapost.getJudet().getCod(),
                                "adapostId", adapost.getId(),
                                "stare", "PERICULOASA",
                                "observatii", "Fisuri majore la stâlpii de rezistență"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.stare").value("PERICULOASA"));

        mvc.perform(post("/api/adaposturi/" + adapost.getId() + "/checkin-qr")
                        .header("Authorization", "Bearer " + tokenCoord)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "codQr", adapost.getCodQrCheckin(), "persoane", 2))))
                .andExpect(status().isBadRequest());

        mvc.perform(post("/api/cladiri/evaluari")
                        .header("Authorization", "Bearer " + tokenInginer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "adresa", adapost.getAdresa(),
                                "latitudine", adapost.getLatitudine(),
                                "longitudine", adapost.getLongitudine(),
                                "judetCod", adapost.getJudet().getCod(),
                                "adapostId", adapost.getId(),
                                "stare", "SIGURA",
                                "observatii", "Verificare completă — clădire sigură pentru cazare"))))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/adaposturi/" + adapost.getId() + "/checkin-qr")
                        .header("Authorization", "Bearer " + tokenCoord)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "codQr", adapost.getCodQrCheckin(), "persoane", 2))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ocupare").value(ocupareInitiala + 2));
    }

    @Test
    void sigurantaPublicaDisparutiControlatiDonatii3WSiConfidentialitatePartener() throws Exception {
        // 1. Marcaj public „Sunt în siguranță” + verificare în căutare
        mvc.perform(post("/api/siguranta")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "nume", "Elena Popescu",
                                "localitate", "Galați",
                                "judetCod", "GL",
                                "mesaj", "Suntem toți bine la Școala 28"))))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/siguranta").param("q", "Elena"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nume").value("Elena Popescu"));

        // 2. Persoane dispărute: acces interzis voluntarului (403), permis partenerului/coordonatorului
        String tokenVoluntar = login("voluntar@resq.ro", DataInitializer.PAROLA_VOLUNTAR);
        String tokenPartener = login("partener@resq.ro", Etapa6DataInitializer.PAROLA_PARTENER);
        String tokenCoord = login("coordonator@resq.ro", DataInitializer.PAROLA_COORDONATOR);

        mvc.perform(get("/api/disparuti").header("Authorization", "Bearer " + tokenVoluntar))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/disparuti")
                        .header("Authorization", "Bearer " + tokenPartener)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "numeComplet", "Ion Georgescu",
                                "varsta", 72,
                                "ultimaLocatie", "Piața Centrală Galați",
                                "contactApartinator", "0744111222",
                                "judetCod", "GL"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.stare").value("CAUTATA"));

        // 3. Registrul vulnerabili cere consimțământ GDPR explicit
        mvc.perform(post("/api/vulnerabili")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "nume", "Maria Ionescu", "adresa", "Str. Domnească 5",
                                "telefon", "0744333444", "nevoiSpeciale", "Oxigen la domiciliu",
                                "latitudine", 45.43, "longitudine", 28.05, "judetCod", "GL",
                                "consimtamantGdpr", false))))
                .andExpect(status().isBadRequest());

        // 4. Lista publică „De ce avem nevoie” + programare promisiune donație + avertizări meteo
        mvc.perform(get("/api/nevoi-publice"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].statusDonatie").isNotEmpty());
        mvc.perform(get("/api/meteo/avertizari"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].recomandareStoc").isNotEmpty());

        Adapost adapost = adaposturiRepo.findToateCuJudet().get(0);
        Resursa resursa = resurseRepo.findAll().get(0);
        LocalDateTime start = LocalDateTime.now().plusHours(4);
        mvc.perform(post("/api/donatii/promisiuni")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "donatorNume", "Asociația Solidaritate",
                                "donatorContact", "0744999888",
                                "adapostId", adapost.getId(),
                                "resursaId", resursa.getId(),
                                "cantitate", 50,
                                "intervalStart", start.toString(),
                                "intervalSfarsit", start.plusHours(1).toString()))))
                .andExpect(status().isCreated());

        // 5. 3W parteneri + confidențialitate progresivă la revendicare cerere
        List<Localitate> locs = localitatiRepo.findAll();
        if (!locs.isEmpty()) {
            mvc.perform(post("/api/parteneri/3w")
                            .header("Authorization", "Bearer " + tokenPartener)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json.writeValueAsString(Map.of(
                                    "localitateId", locs.get(0).getId(),
                                    "resursaId", resursa.getId(),
                                    "dataStart", LocalDate.now().toString(),
                                    "dataSfarsit", LocalDate.now().plusDays(3).toString(),
                                    "detalii", "Distribuție zilnică"))))
                    .andExpect(status().isCreated());
            mvc.perform(get("/api/parteneri/3w/avertizari")
                            .header("Authorization", "Bearer " + tokenCoord))
                    .andExpect(status().isOk());
        }

        CerereAjutor cerereNoua = cereriRepo.findAll().stream()
                .filter(c -> c.getStatus() == StatusCerere.NOUA)
                .findFirst().orElseThrow();

        // Înainte de revendicare: adresa exactă este ascunsă (null) pentru partener
        MvcResult inainte = mvc.perform(get("/api/parteneri/cereri")
                        .header("Authorization", "Bearer " + tokenPartener))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode listaInainte = json.readTree(inainte.getResponse().getContentAsString());
        JsonNode tintaInainte = null;
        for (JsonNode n : listaInainte) {
            if (n.get("cerereId").asLong() == cerereNoua.getId()) tintaInainte = n;
        }
        assertThat(tintaInainte).isNotNull();
        assertThat(tintaInainte.get("adresaExacta").isNull()).isTrue();

        // După revendicare: adresa exactă se deblochează
        MvcResult revRes = mvc.perform(post("/api/parteneri/cereri/" + cerereNoua.getId() + "/revendica")
                        .header("Authorization", "Bearer " + tokenPartener))
                .andExpect(status().isCreated())
                .andReturn();
        Long revId = json.readTree(revRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult dupa = mvc.perform(get("/api/parteneri/cereri")
                        .header("Authorization", "Bearer " + tokenPartener))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode listaDupa = json.readTree(dupa.getResponse().getContentAsString());
        JsonNode tintaDupa = null;
        for (JsonNode n : listaDupa) {
            if (n.get("cerereId").asLong() == cerereNoua.getId()) tintaDupa = n;
        }
        assertThat(tintaDupa).isNotNull();
        assertThat(tintaDupa.get("adresaExacta").asText()).isEqualTo(cerereNoua.getAdresa());

        // Coordonatorul poate anula revendicarea
        mvc.perform(put("/api/parteneri/revendicari/" + revId + "/anuleaza")
                        .header("Authorization", "Bearer " + tokenCoord)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("motiv", "Preluată de echipajul ISU"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stare").value("ANULATA"));
    }

    private String login(String email, String parola) throws Exception {
        MvcResult res = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", email, "parola", parola))))
                .andExpect(status().isOk())
                .andReturn();
        return json.readTree(res.getResponse().getContentAsString()).get("token").asText();
    }
}
