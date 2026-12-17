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
import ro.upb.resq.model.entity.Adapost;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.Incident;
import ro.upb.resq.model.entity.Judet;
import ro.upb.resq.model.entity.LotStoc;
import ro.upb.resq.model.entity.Resursa;
import ro.upb.resq.model.entity.Stoc;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.entity.Voluntar;
import ro.upb.resq.model.entity.ZonaHarta;
import ro.upb.resq.model.enums.Abilitate;
import ro.upb.resq.model.enums.NivelUrgenta;
import ro.upb.resq.model.enums.Rol;
import ro.upb.resq.model.enums.TipAlerta;
import ro.upb.resq.model.enums.TipIncident;
import ro.upb.resq.model.enums.TipZonaHarta;
import ro.upb.resq.repository.AdapostRepository;
import ro.upb.resq.repository.AlertaRepository;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.IncidentRepository;
import ro.upb.resq.repository.JudetRepository;
import ro.upb.resq.repository.LotStocRepository;
import ro.upb.resq.repository.ResursaRepository;
import ro.upb.resq.repository.StocRepository;
import ro.upb.resq.repository.UtilizatorRepository;
import ro.upb.resq.repository.VoluntarRepository;
import ro.upb.resq.repository.ZonaHartaRepository;
import ro.upb.resq.security.JwtUtil;
import ro.upb.resq.service.AlocareService;
import ro.upb.resq.service.EvenimenteSseService;
import ro.upb.resq.service.LotStocService;
import ro.upb.resq.service.RuteService;
import ro.upb.resq.service.strategie.RegistruStrategiiAlocare;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Teste complete pentru Etapa 3 (IMPLEMENTARE.md — Coordonatorul inteligent):
 * descompunere scor („De ce e pe locul 1?”), Strategy per TipIncident,
 * Dijkstra cu ocolirea drumurilor blocate, Plan B (județ vecin + împărțire greedy pe 2 adăposturi),
 * FEFO pe loturi (PriorityQueue + Comparator + alertă LOT_EXPIRA_CURAND), estimare în ore fără ML,
 * SSE stream, notițe coordonator ↔ voluntar, predarea turei (8h) și căutare rapidă (Ctrl+K).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:resq_etapa3;MODE=PostgreSQL;"
        + "DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CoordonatorInteligentEtapa3Test {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private UtilizatorRepository utilizatori;
    @Autowired private JudetRepository judete;
    @Autowired private ResursaRepository resurse;
    @Autowired private AdapostRepository adaposturi;
    @Autowired private StocRepository stocuri;
    @Autowired private LotStocRepository loturi;
    @Autowired private VoluntarRepository voluntari;
    @Autowired private CerereAjutorRepository cereri;
    @Autowired private IncidentRepository incidente;
    @Autowired private ZonaHartaRepository zone;
    @Autowired private AlertaRepository alerte;
    @Autowired private RuteService ruteService;
    @Autowired private RegistruStrategiiAlocare strategii;
    @Autowired private LotStocService lotStocService;
    @Autowired private EvenimenteSseService sseService;
    @Autowired private PasswordEncoder encoder;
    @Autowired private JwtUtil jwtUtil;

    private String tokenCoord;
    private String tokenCoordVn;

    @BeforeAll
    void pregateste() {
        Utilizator coord = utilizatori.findByEmail("coordonator@resq.ro").orElseThrow();
        tokenCoord = jwtUtil.genereaza(coord);

        // Coordonator dedicat pe județul VN (vecin cu GL) + VS, folosit pentru teste izolate de Plan B.
        Utilizator coordVn = new Utilizator("Coordonator Vrancea", "coord-vn@resq.ro",
                encoder.encode("CoordVn1!"), Rol.COORDONATOR);
        coordVn.inlocuiesteJudete(Set.of(
                judete.findByCod("VN").orElseThrow(),
                judete.findByCod("BR").orElseThrow(),
                judete.findByCod("GL").orElseThrow()));
        coordVn = utilizatori.save(coordVn);
        tokenCoordVn = jwtUtil.genereaza(coordVn);
    }

    private RequestPostProcessor cuToken(String token) {
        return req -> {
            req.addHeader("Authorization", "Bearer " + token);
            return req;
        };
    }

    @Test
    void descompunereScorSiStrategiePerTipIncident() throws Exception {
        // Coada expune descompunerea completă a scorului și mesajul lui Grivei.
        JsonNode coada = json.readTree(mvc.perform(get("/api/cereri/coada").param("judet", "GL")
                        .with(cuToken(tokenCoord)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].descompunereScor.total").isNumber())
                .andExpect(jsonPath("$[0].descompunereScor.explicatieGrivei").isNotEmpty())
                .andReturn().getResponse().getContentAsString());
        assertThat(coada.get(0).get("descompunereScor").get("explicatieGrivei").asText())
                .contains("Grivei");

        // Strategia CUTREMUR preferă MEDIC și adaugă +20 pct la răniți; INUNDATIE preferă BARCA la evacuare.
        Judet gl = judete.findByCod("GL").orElseThrow();
        CerereAjutor cCutremur = new CerereAjutor("RQ-STR01", "h", "Clădire fisurată, rănit sub dărâmături",
                "Str. 1", 45.43, 28.01, 2, true, true, NivelUrgenta.CRITIC, gl);
        var stratCutremur = strategii.pentruTip(TipIncident.CUTREMUR);
        assertThat(stratCutremur.abilitatePreferata(cCutremur)).contains(Abilitate.MEDIC);
        assertThat(stratCutremur.ajustareScor(cCutremur)).isEqualTo(20.0);

        CerereAjutor cInundatie = new CerereAjutor("RQ-STR02", "h", "Evacuare urgentă, apa până la etaj",
                "Str. 2", 45.43, 28.01, 4, true, false, NivelUrgenta.CRITIC, gl);
        var stratInundatie = strategii.pentruTip(TipIncident.INUNDATIE);
        assertThat(stratInundatie.abilitatePreferata(cInundatie)).contains(Abilitate.BARCA);
        assertThat(stratInundatie.ajustareScor(cInundatie)).isEqualTo(15.0);
    }

    @Test
    void dijkstraOcolesteDrumulBlocatPeGrafulDemoSiRevineLaHaversineInAfara() {
        // Fără drum blocat: Galați -> Șendreni direct pe DN25 (~10.5 km).
        RuteService.RezultatRuta directa = ruteService.calculeazaRuta(45.4353, 28.0080, 45.4020, 27.9170, null);
        assertThat(directa.folositDijkstra()).isTrue();
        assertThat(directa.ocolireDrumBlocat()).isFalse();
        assertThat(directa.traseuLocalitati()).containsExactly("Galați", "Șendreni");

        // Incidentul demo din DataInitializer are DRUM_BLOCAT pe DN25 Șendreni – Galați -> Dijkstra ocolește prin Brăila!
        Incident incGl = incidente.findAllByOrderByInceputDesc().stream()
                .filter(i -> "GL".equals(i.getJudet().getCod()))
                .findFirst().orElseThrow();
        RuteService.RezultatRuta ocolita = ruteService.calculeazaRuta(45.4353, 28.0080, 45.4020, 27.9170, incGl.getId());
        assertThat(ocolita.folositDijkstra()).isTrue();
        assertThat(ocolita.ocolireDrumBlocat()).isTrue();
        assertThat(ocolita.traseuLocalitati()).hasSizeGreaterThan(2);
        assertThat(ocolita.distantaKm()).isGreaterThan(directa.distantaKm());

        // În afara grafului (Cluj -> Turda): revine la Haversine fără eroare.
        RuteService.RezultatRuta haversine = ruteService.calculeazaRuta(46.7712, 23.6236, 46.5667, 23.7833, null);
        assertThat(haversine.folositDijkstra()).isFalse();
        assertThat(haversine.distantaKm()).isGreaterThan(20.0);
    }

    @Test
    void planBJudetVecinSiImpartireGreedyPeDouaAdaposturi() throws Exception {
        Judet vn = judete.findByCod("VN").orElseThrow();
        Judet br = judete.findByCod("BR").orElseThrow();
        Resursa apa = resurse.findByNume("Apă potabilă").orElseThrow();
        Resursa patura = resurse.findByNume("Pătură").orElseThrow();

        // Voluntar disponibil în VN
        Utilizator uVolVn = utilizatori.save(new Utilizator("Voluntar Vrancea", "vol-vn@resq.ro",
                encoder.encode("Volunt123!"), Rol.VOLUNTAR));
        Voluntar volVn = voluntari.save(new Voluntar(uVolVn, vn, "0745111222", EnumSet.of(Abilitate.SOFER)));

        // 1. Plan B — județ vecin: în VN nu există stoc, dar în BR (vecin sau prin GL) există stoc complet.
        Adapost adapostBr = adaposturi.save(new Adapost("Depozit Brăila Nord", "Str. Portului 1, Brăila",
                45.2700, 27.9600, 200, 0, br));
        stocuri.save(new Stoc(adapostBr, apa, 500));
        stocuri.save(new Stoc(adapostBr, patura, 50));

        // Cerere în VN (vecin direct cu GL care are stoc complet de apă & pături) -> Plan B JUDET_VECIN!
        CerereAjutor cerereVecin = new CerereAjutor("RQ-PLB01", encoder.encode("123456"),
                "Lipsă totală de apă potabilă în Focșani", "Str. Unirii 1, Focșani",
                45.7000, 27.1833, 4, false, false, NivelUrgenta.RIDICAT, vn);
        cerereVecin.adaugaResursaCeruta(apa, 30);
        cerereVecin = cereri.save(cerereVecin);

        JsonNode propVecin = json.readTree(mvc.perform(post("/api/cereri/{id}/alocare", cerereVecin.getId())
                        .with(cuToken(tokenCoordVn)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.planB").value(AlocareService.PLAN_B_JUDET_VECIN))
                .andExpect(jsonPath("$.motive.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(2)))
                .andReturn().getResponse().getContentAsString());
        assertThat(propVecin.get("ridicari").size()).isEqualTo(1);

        // 2. Plan B — împărțire greedy între 2 adăposturi: creăm 2 adăposturi în VN cu stoc parțial,
        // cererea cere 180 pături (niciun singur adăpost din VN sau GL/BR nu are 180, dar 2 împreună au 100 + 100!).
        Adapost vn1 = adaposturi.save(new Adapost("Depozit Focșani Sud", "Str. Sudului 2, Focșani",
                45.6980, 27.1850, 100, 0, vn));
        Adapost vn2 = adaposturi.save(new Adapost("Depozit Focșani Vest", "Str. Vestului 4, Focșani",
                45.7040, 27.1790, 100, 0, vn));
        Stoc stocVn1 = stocuri.save(new Stoc(vn1, patura, 100));
        Stoc stocVn2 = stocuri.save(new Stoc(vn2, patura, 100));

        CerereAjutor cerereSplit = new CerereAjutor("RQ-PLB02", encoder.encode("123456"),
                "Evacuare mare, avem nevoie de 180 de pături", "Bd. Independenței 5, Focșani",
                45.7000, 27.1830, 15, true, false, NivelUrgenta.CRITIC, vn);
        cerereSplit.adaugaResursaCeruta(patura, 180);
        cerereSplit = cereri.save(cerereSplit);

        JsonNode propSplit = json.readTree(mvc.perform(post("/api/cereri/{id}/alocare", cerereSplit.getId())
                        .with(cuToken(tokenCoordVn)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.planB").value(AlocareService.PLAN_B_IMPARTIT))
                .andExpect(jsonPath("$.ridicari.length()").value(2))
                .andReturn().getResponse().getContentAsString());

        long a1 = propSplit.get("ridicari").get(0).get("adapostId").asLong();
        long a2 = propSplit.get("ridicari").get(1).get("adapostId").asLong();
        assertThat(a1).isNotEqualTo(a2);

        // Confirmăm alocarea împărțită -> ambele stocuri scad atomic (100 + 80 = 180), iar misiunea are 2 ridicări.
        JsonNode misiune = json.readTree(mvc.perform(put("/api/cereri/{id}/alocare", cerereSplit.getId())
                        .with(cuToken(tokenCoordVn))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"adapostId\":" + a1 + ",\"voluntarId\":" + volVn.getId()
                                + ",\"adapostSecundarId\":" + a2 + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ridicari.length()").value(2))
                .andReturn().getResponse().getContentAsString());

        assertThat(stocuri.findById(stocVn1.getId()).orElseThrow().getCantitate()
                + stocuri.findById(stocVn2.getId()).orElseThrow().getCantitate()).isEqualTo(20);

        // 3. Notițe între coordonator și voluntar pe cererea/misiunea nou creată.
        long misiuneId = misiune.get("id").asLong();
        mvc.perform(post("/api/cereri/{id}/notite", cerereSplit.getId())
                        .with(cuToken(tokenCoordVn))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mesaj\":\"Ridică mai întâi din Depozit Sud, apoi Vest.\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.autorRol").value("COORDONATOR"));

        String tokenVolVn = jwtUtil.genereaza(uVolVn);
        mvc.perform(post("/api/misiuni/{id}/notite", misiuneId)
                        .with(cuToken(tokenVolVn))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mesaj\":\"Am plecat spre primul depozit.\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.autorRol").value("VOLUNTAR"));

        mvc.perform(get("/api/misiuni/{id}/notite", misiuneId).with(cuToken(tokenVolVn)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void fefoConsumaIntaiLotulCareExpiraPrimulSiEstimeazaOreRamaseFaraMl() throws Exception {
        Judet gl = judete.findByCod("GL").orElseThrow();
        Resursa conserve = resurse.findByNume("Conserve").orElseThrow();
        Adapost adapost = adaposturi.save(new Adapost("Depozit FEFO Test", "Str. Test 9, Galați",
                45.44, 28.01, 50, 0, gl));
        Stoc stoc = stocuri.save(new Stoc(adapost, conserve, 0));

        LocalDate peste3Zile = LocalDate.now().plusDays(3);
        LocalDate peste40Zile = LocalDate.now().plusDays(40);

        // Intrăm mai întâi lotul cu expirare târzie, apoi pe cel cu expirare peste 3 zile (alertă LOT_EXPIRA_CURAND).
        mvc.perform(post("/api/stocuri/{id}/miscari", stoc.getId()).with(cuToken(tokenCoord))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tip\":\"INTRARE\",\"cantitate\":30,\"dataExpirare\":\"" + peste40Zile + "\"}"))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/stocuri/{id}/miscari", stoc.getId()).with(cuToken(tokenCoord))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tip\":\"INTRARE\",\"cantitate\":10,\"dataExpirare\":\"" + peste3Zile + "\"}"))
                .andExpect(status().isCreated());

        // Alertă LOT_EXPIRA_CURAND creată automat pentru lotul de 3 zile.
        assertThat(alerte.existsByStocIdAndTipAndCititaFalse(stoc.getId(), TipAlerta.LOT_EXPIRA_CURAND)).isTrue();

        // Ieșim 12 unități: FEFO trebuie să consume integral lotul de 10 (peste 3 zile) și 2 din cel de 30 (rămân 28).
        mvc.perform(post("/api/stocuri/{id}/miscari", stoc.getId()).with(cuToken(tokenCoord))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tip\":\"IESIRE\",\"cantitate\":12}"))
                .andExpect(status().isCreated());

        List<LotStoc> ramase = loturi.findByStocIdAndCantitateGreaterThanOrderByDataExpirareAscIdAsc(stoc.getId(), 0);
        assertThat(ramase).hasSize(1);
        assertThat(ramase.get(0).getDataExpirare()).isEqualTo(peste40Zile);
        assertThat(ramase.get(0).getCantitate()).isEqualTo(28);

        // Endpoint-ul de stocuri expune loturile FEFO și estimarea deterministă în ore (fără ML!).
        mvc.perform(get("/api/adaposturi/{id}/stocuri", adapost.getId()).with(cuToken(tokenCoord)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].cantitate").value(28))
                .andExpect(jsonPath("$[0].oreRamaseEstimat").isNumber())
                .andExpect(jsonPath("$[0].loturi.length()").value(1));

        // Jobul programat de verificare loturi rulează curat.
        assertThat(lotStocService.verificaLoturiCareExpira()).isGreaterThanOrEqualTo(0);
    }

    @Test
    void predareTuraCautareRapidaSiSseStreamFunctioneaza() throws Exception {
        // Predarea turei (ultimele 8 ore)
        mvc.perform(get("/api/predare-tura").param("ore", "8").with(cuToken(tokenCoord)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.oreAnalizate").value(8))
                .andExpect(jsonPath("$.incidenteActive").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.puncteAtentie").isArray());

        // Căutare rapidă Ctrl+K după localitate / adăpost / voluntar
        mvc.perform(get("/api/cautare").param("q", "Galați").with(cuToken(tokenCoord)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rezultate.length()").value(org.hamcrest.Matchers.greaterThan(0)));

        // SSE stream acceptă tokenul prin query param ?token= (pentru EventSource nativ din browser).
        mvc.perform(get("/api/evenimente/stream").param("token", tokenCoord))
                .andExpect(status().isOk());
        assertThat(sseService.numarAbonatiActivi()).isGreaterThanOrEqualTo(0);
    }
}
