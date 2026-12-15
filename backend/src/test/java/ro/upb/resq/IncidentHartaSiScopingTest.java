package ro.upb.resq;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import ro.upb.resq.config.ConfigurareIncident;
import ro.upb.resq.config.ConfigurareIncidentFactory;
import ro.upb.resq.config.DataInitializer;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.enums.Rol;
import ro.upb.resq.model.enums.StareVerificare;
import ro.upb.resq.model.enums.TipIncident;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.JudetRepository;
import ro.upb.resq.repository.ResursaRepository;
import ro.upb.resq.repository.UtilizatorRepository;
import ro.upb.resq.security.JwtUtil;
import ro.upb.resq.service.GeometrieUtil;
import ro.upb.resq.service.PrioritateService;

import java.time.LocalDateTime;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Teste de integrare pentru Etapa 2 (IMPLEMENTARE.md):
 * ConfigurareIncidentFactory, Incident + atașare automată în poligon, ZonaHarta,
 * Zone tăcute cu Grivei, StareVerificare (fără scăderea scorului), izolarea coordonatorilor pe județe
 * (implicit închis) și rapoartele filtrate pe incident.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:resq_etapa2;MODE=PostgreSQL;"
        + "DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class IncidentHartaSiScopingTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private ConfigurareIncidentFactory configurari;
    @Autowired private UtilizatorRepository utilizatori;
    @Autowired private JudetRepository judete;
    @Autowired private ResursaRepository resurse;
    @Autowired private CerereAjutorRepository cereri;
    @Autowired private PrioritateService prioritate;
    @Autowired private PasswordEncoder encoder;
    @Autowired private JwtUtil jwtUtil;

    private String tokenAdmin;
    private String tokenCoordDemo; // GL, B, CJ
    private String tokenCoordCj;   // doar CJ
    private String tokenCoordFaraJudete; // niciun județ (implicit închis)
    private String tokenVoluntarGl;

    @BeforeAll
    void pregatireConturi() {
        Utilizator admin = utilizatori.findByEmail("admin@resq.ro").orElseThrow();
        Utilizator coordDemo = utilizatori.findByEmail("coordonator@resq.ro").orElseThrow();
        Utilizator voluntarGl = utilizatori.findByEmail("voluntar@resq.ro").orElseThrow();

        Utilizator coordCj = new Utilizator("Coordonator Cluj", "coord-cj@resq.ro",
                encoder.encode("CoordCj123!"), Rol.COORDONATOR);
        coordCj.inlocuiesteJudete(Set.of(judete.findByCod("CJ").orElseThrow()));
        coordCj = utilizatori.save(coordCj);

        Utilizator coordGol = utilizatori.save(new Utilizator("Coordonator Fără Județ",
                "coord-gol@resq.ro", encoder.encode("CoordGol123!"), Rol.COORDONATOR));

        tokenAdmin = jwtUtil.genereaza(admin);
        tokenCoordDemo = jwtUtil.genereaza(coordDemo);
        tokenCoordCj = jwtUtil.genereaza(coordCj);
        tokenCoordFaraJudete = jwtUtil.genereaza(coordGol);
        tokenVoluntarGl = jwtUtil.genereaza(voluntarGl);
    }

    private RequestPostProcessor cuToken(String token) {
        return req -> {
            req.addHeader("Authorization", "Bearer " + token);
            return req;
        };
    }

    @Test
    void factoryIncarcaSiValideazaToateTipurileDeIncident() throws Exception {
        assertThat(configurari.toate()).hasSize(TipIncident.values().length);
        for (TipIncident tip : TipIncident.values()) {
            ConfigurareIncident cfg = configurari.pentruTip(tip);
            assertThat(cfg.denumire()).isNotBlank();
            assertThat(cfg.intrebariSuplimentare()).isNotEmpty();
            assertThat(cfg.resurseRecomandate()).isNotEmpty();
            assertThat(cfg.straturiHarta()).isNotEmpty();
            assertThat(cfg.pragOreZonaTacuta()).isPositive();
        }

        mvc.perform(get("/api/incidente/configurari").with(cuToken(tokenCoordDemo)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(TipIncident.values().length));
    }

    @Test
    void geometrieRayCastingDistingeInteriorSiExterior() {
        String patrat = """
                {"type":"Polygon","coordinates":[[[23.50,46.70],[23.80,46.70],[23.80,46.85],[23.50,46.85],[23.50,46.70]]]}""";
        assertThat(GeometrieUtil.punctInPoligon(46.7712, 23.6236, patrat)).isTrue();
        assertThat(GeometrieUtil.punctInPoligon(45.4353, 28.0080, patrat)).isFalse();
    }

    @Test
    void incidentAtaseazaAutomatCereriSiDetecteazaZoneTacuteSiZoneHarta() throws Exception {
        long apaId = resurse.findByNume("Apă potabilă").orElseThrow().getId();

        // Declarăm un incident în Cluj care acoperă Cluj-Napoca și Apahida, dar NU Turda.
        String poligonCluj = """
                {"type":"Polygon","coordinates":[[[23.54,46.72],[23.82,46.72],[23.82,46.84],[23.54,46.84],[23.54,46.72]]]}""";
        String bodyIncident = json.writeValueAsString(java.util.Map.of(
                "tip", "INUNDATIE",
                "nume", "Viitură Someșul Mic — test",
                "descriere", "Test automat Etapa 2",
                "judetCod", "CJ",
                "poligonGeojson", poligonCluj
        ));

        JsonNode incident = json.readTree(mvc.perform(post("/api/incidente").with(cuToken(tokenCoordCj))
                        .contentType(MediaType.APPLICATION_JSON).content(bodyIncident))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.stare").value("ACTIV"))
                .andExpect(jsonPath("$.judetCod").value("CJ"))
                .andReturn().getResponse().getContentAsString());
        long incidentId = incident.get("id").asLong();

        // Cererea nouă din Cluj-Napoca (în poligon) trebuie să se atașeze automat la incident.
        JsonNode cerereCreata = json.readTree(mvc.perform(post("/api/cereri")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"descriere":"Subsol inundat în Cluj-Napoca, avem nevoie urgent de apă",
                                 "adresa":"Str. Memorandumului 12, Cluj-Napoca",
                                 "latitudine":46.7705,"longitudine":23.5880,
                                 "nrPersoane":3,"areVulnerabili":true,"areRaniti":false,
                                 "nivelUrgenta":"RIDICAT","judetCod":"CJ","consimtamantGdpr":true,
                                 "resurse":[{"resursaId":%d,"cantitate":10}]}""".formatted(apaId)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
        String codUrmarire = cerereCreata.get("codUrmarire").asText();
        CerereAjutor salvata = cereri.findByCodUrmarire(codUrmarire).orElseThrow();
        assertThat(salvata.getIncident()).isNotNull();
        assertThat(salvata.getIncident().getId()).isEqualTo(incidentId);
        assertThat(salvata.getStareVerificare()).isEqualTo(StareVerificare.NEVERIFICATA);

        // Adăugăm o zonă de evacuare și un drum blocat pe harta incidentului.
        String bodyZona = json.writeValueAsString(java.util.Map.of(
                "tip", "DRUM_BLOCAT",
                "nume", "Pod Someș închis",
                "descriere", "Apă peste carosabil",
                "geometrieGeojson", "{\"type\":\"LineString\",\"coordinates\":[[23.58,46.77],[23.61,46.78]]}"
        ));
        JsonNode zona = json.readTree(mvc.perform(post("/api/incidente/{id}/zone", incidentId)
                        .with(cuToken(tokenCoordCj))
                        .contentType(MediaType.APPLICATION_JSON).content(bodyZona))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tip").value("DRUM_BLOCAT"))
                .andReturn().getResponse().getContentAsString());
        long zonaId = zona.get("id").asLong();

        mvc.perform(get("/api/incidente/{id}/zone", incidentId).with(cuToken(tokenCoordCj)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        // Zone tăcute: Cluj-Napoca a avut cerere recentă deci NU e tăcută; Apahida este în poligon fără semnal -> apare!
        JsonNode tacute = json.readTree(mvc.perform(get("/api/incidente/{id}/zone-tacute", incidentId)
                        .param("ore", "3")
                        .with(cuToken(tokenCoordCj)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        assertThat(tacute.toString()).contains("Apahida");
        assertThat(tacute.toString()).contains("Trimitem o echipă în recunoaștere?");
        assertThat(tacute.toString()).doesNotContain("Cluj-Napoca");

        // Raport filtrat pe incident (JSON + CSV) conține cererea din acest incident.
        mvc.perform(get("/api/rapoarte").param("incidentId", String.valueOf(incidentId))
                        .with(cuToken(tokenCoordCj)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.incidentId").value(incidentId))
                .andExpect(jsonPath("$.cereriPrimite").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)));

        String csv = mvc.perform(get("/api/rapoarte/csv").param("incidentId", String.valueOf(incidentId))
                        .with(cuToken(tokenCoordCj)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(csv).contains("Viitură Someșul Mic");

        // Harta returnează cererea filtrată pe incident și stare de verificare.
        mvc.perform(get("/api/cereri/harta")
                        .param("incidentId", String.valueOf(incidentId))
                        .param("stareVerificare", "NEVERIFICATA")
                        .with(cuToken(tokenCoordCj)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.codUrmarire == '" + codUrmarire + "')]").exists());

        // Ștergerea zonei + închiderea incidentului funcționează.
        mvc.perform(delete("/api/incidente/zone/{zonaId}", zonaId).with(cuToken(tokenCoordCj)))
                .andExpect(status().isNoContent());
        mvc.perform(put("/api/incidente/{id}/inchidere", incidentId).with(cuToken(tokenCoordCj)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stare").value("INCHIS"));
    }

    @Test
    void stareVerificareNuScadeScorulSiDevineConfirmataTerenLaPornire() throws Exception {
        // Luăm o cerere NOUA din Galați din DataInitializer.
        JsonNode coada = json.readTree(mvc.perform(get("/api/cereri/coada").param("judet", "GL")
                        .with(cuToken(tokenCoordDemo)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        long cerereId = coada.get(0).get("id").asLong();
        CerereAjutor inainte = cereri.findById(cerereId).orElseThrow();
        LocalDateTime moment = LocalDateTime.now();
        double scorInainte = prioritate.scor(inainte, moment);

        // Coordonatorul confirmă oficial cererea -> starea se schimbă, dar scorul rămâne identic.
        mvc.perform(put("/api/cereri/{id}/verificare", cerereId)
                        .with(cuToken(tokenCoordDemo))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"stareVerificare\":\"CONFIRMATA_OFICIAL\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stareVerificare").value("CONFIRMATA_OFICIAL"));

        CerereAjutor dupa = cereri.findById(cerereId).orElseThrow();
        assertThat(dupa.getStareVerificare()).isEqualTo(StareVerificare.CONFIRMATA_OFICIAL);
        assertThat(prioritate.scor(dupa, moment)).isEqualTo(scorInainte);

        // Verificăm și tranziția automată NEVERIFICATA -> CONFIRMATA_TEREN când voluntarul pornește misiunea.
        // Alegem o cerere fără răniți (altfel ar necesita voluntar cu PRIM_AJUTOR, care poate fi ocupat).
        long cerereNouaId = -1;
        for (JsonNode nod : coada) {
            if (nod.get("id").asLong() != cerereId && !nod.get("areRaniti").asBoolean()) {
                cerereNouaId = nod.get("id").asLong();
                break;
            }
        }
        assertThat(cerereNouaId).isPositive();
        JsonNode propunere = json.readTree(mvc.perform(post("/api/cereri/{id}/alocare", cerereNouaId)
                        .with(cuToken(tokenCoordDemo)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        long adapostId = propunere.get("adapostId").asLong();
        long voluntarId = propunere.get("voluntarId").asLong();

        JsonNode misiune = json.readTree(mvc.perform(put("/api/cereri/{id}/alocare", cerereNouaId)
                        .with(cuToken(tokenCoordDemo))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"adapostId\":" + adapostId + ",\"voluntarId\":" + voluntarId + "}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        long misiuneId = misiune.get("id").asLong();

        // Găsim contul voluntarului alocat și pornim misiunea.
        String emailVoluntar = utilizatori.findAll().stream()
                .filter(u -> u.getRol() == Rol.VOLUNTAR && u.getNume().equals(misiune.get("voluntarNume").asText()))
                .findFirst().orElseThrow().getEmail();
        String tokenVol = jwtUtil.genereaza(utilizatori.findByEmail(emailVoluntar).orElseThrow());

        mvc.perform(put("/api/misiuni/{id}/pornire", misiuneId).with(cuToken(tokenVol)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stareVerificare").value("CONFIRMATA_TEREN"));
        assertThat(cereri.findById(cerereNouaId).orElseThrow().getStareVerificare())
                .isEqualTo(StareVerificare.CONFIRMATA_TEREN);
        // Păstrăm referința la tokenVoluntarGl (evităm avertismente de câmp nefolosit).
        assertThat(tokenVoluntarGl).isNotBlank();
    }

    @Test
    void scopingPeJudeteEsteImplicitInchisSiIzoleazaCoordonatorii() throws Exception {
        // 1. Coordonator fără niciun județ atribuit -> implicit închis: 0 rezultate și 403 pe GL.
        mvc.perform(get("/api/cereri/coada").with(cuToken(tokenCoordFaraJudete)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/cereri/harta").with(cuToken(tokenCoordFaraJudete)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/adaposturi").with(cuToken(tokenCoordFaraJudete)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/incidente").with(cuToken(tokenCoordFaraJudete)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/cereri/coada").param("judet", "GL").with(cuToken(tokenCoordFaraJudete)))
                .andExpect(status().isForbidden());

        // 2. Coordonator cu CJ vede doar CJ, primește 403 pe GL (coadă, hartă, adăposturi, rapoarte, incidente).
        JsonNode hartaCj = json.readTree(mvc.perform(get("/api/cereri/harta").with(cuToken(tokenCoordCj)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        assertThat(hartaCj.size()).isGreaterThan(0);
        hartaCj.forEach(c -> assertThat(c.get("judetCod").asText()).isEqualTo("CJ"));

        mvc.perform(get("/api/cereri/coada").param("judet", "GL").with(cuToken(tokenCoordCj)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/adaposturi").param("judet", "GL").with(cuToken(tokenCoordCj)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/rapoarte").param("judet", "GL").with(cuToken(tokenCoordCj)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/incidente").param("judet", "GL").with(cuToken(tokenCoordCj)))
                .andExpect(status().isForbidden());

        // 3. ADMIN vede toate adăposturile și toate incidentele din toate județele.
        JsonNode adaposturiAdmin = json.readTree(mvc.perform(get("/api/adaposturi").with(cuToken(tokenAdmin)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        assertThat(adaposturiAdmin.size()).isGreaterThanOrEqualTo(9);

        // 4. ADMIN poate atribui județe unui coordonator prin API-ul de administrare.
        JsonNode creat = json.readTree(mvc.perform(post("/api/admin/utilizatori")
                        .with(cuToken(tokenAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nume":"Coord Timiș","email":"coord-tm@resq.ro","parola":"ParolaTm1!",
                                 "rol":"COORDONATOR","judeteCoduri":["TM","AR"]}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.judeteCoduri.length()").value(2))
                .andReturn().getResponse().getContentAsString());
        assertThat(creat.get("judeteCoduri").toString()).contains("TM", "AR");
    }
}
