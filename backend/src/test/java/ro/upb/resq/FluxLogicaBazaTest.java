package ro.upb.resq;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import ro.upb.resq.security.JwtUtil;
import org.springframework.transaction.support.TransactionTemplate;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.enums.Rol;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.JudetRepository;
import ro.upb.resq.repository.ResursaRepository;
import ro.upb.resq.repository.UtilizatorRepository;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integrare pe H2, cu migrările Flyway reale: adăpost → stocuri → mișcări → cerere → urmărire.
 * Dovedește că operațiile Etapei 2 funcționează cap-coadă, nu doar cu mock-uri.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FluxLogicaBazaTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private UtilizatorRepository utilizatori;
    @Autowired private JudetRepository judete;
    @Autowired private ResursaRepository resurse;
    @Autowired private CerereAjutorRepository cereri;
    @Autowired private PasswordEncoder encoder;
    @Autowired private TransactionTemplate tranzactie;

    @Autowired private JwtUtil jwtUtil;

    private String tokenCoordonator;

    @BeforeEach
    void coordonatorExista() {
        Utilizator coordonator = utilizatori.findByEmail("coord-test@resq.ro").orElseGet(() -> {
            Utilizator nou = new Utilizator("Coordonator Test", "coord-test@resq.ro", "hash", Rol.COORDONATOR);
            nou.inlocuiesteJudete(Set.of(judete.findByCod("GL").orElseThrow()));
            return utilizatori.save(nou);
        });
        tokenCoordonator = jwtUtil.genereaza(coordonator);
    }

    /** Atașează tokenul JWT al coordonatorului de test. */
    private RequestPostProcessor coordonator() {
        return cerere -> {
            cerere.addHeader("Authorization", "Bearer " + tokenCoordonator);
            return cerere;
        };
    }

    @Test
    void adapostStocuriSiMiscari() throws Exception {
        JsonNode adapost = citeste(mvc.perform(post("/api/adaposturi").with(coordonator()).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"nume":"Școala nr. 1","adresa":"Str. Gării 1, Tecuci","latitudine":45.85,
                         "longitudine":27.43,"capacitate":50,"ocupare":5,"judetCod":"GL"}"""))
                .andExpect(status().isCreated()));
        long adapostId = adapost.get("id").asLong();

        // Adăpostul nou are câte un stoc gol pentru fiecare resursă.
        JsonNode stocuri = citeste(mvc.perform(get("/api/adaposturi/{id}/stocuri", adapostId).with(coordonator())).andExpect(status().isOk()));
        assertThat(stocuri.size()).isEqualTo((int) resurse.count());
        long stocId = stocuri.get(0).get("id").asLong();
        assertThat(stocuri.get(0).get("cantitate").asInt()).isZero();

        miscare(stocId, "INTRARE", 100).andExpect(status().isCreated())
                .andExpect(jsonPath("$.responsabil").value("Coordonator Test"));
        miscare(stocId, "IESIRE", 150).andExpect(status().isConflict())
                .andExpect(jsonPath("$.eroare").value("StocInsuficient"));
        miscare(stocId, "IESIRE", 30).andExpect(status().isCreated());

        mvc.perform(get("/api/stocuri/{id}/miscari", stocId).with(coordonator()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].tip").value("IESIRE"));
        mvc.perform(get("/api/adaposturi/{id}/stocuri", adapostId).with(coordonator()))
                .andExpect(jsonPath("$[0].cantitate").value(70));

        // Editare peste capacitate → 409; editare validă → 200.
        String editare = """
                {"nume":"Școala nr. 1","adresa":"Str. Gării 1, Tecuci","latitudine":45.85,
                 "longitudine":27.43,"capacitate":50,"ocupare":%d,"judetCod":"GL"}""";
        mvc.perform(put("/api/adaposturi/{id}", adapostId).with(coordonator()).contentType(MediaType.APPLICATION_JSON)
                .content(editare.formatted(51))).andExpect(status().isConflict());
        mvc.perform(put("/api/adaposturi/{id}", adapostId).with(coordonator()).contentType(MediaType.APPLICATION_JSON)
                        .content(editare.formatted(50)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gradOcupare").value(1.0));

        mvc.perform(get("/api/adaposturi").with(coordonator()).param("judet", "GL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + adapostId + ")]").exists());
    }

    @Test
    void cerereTrimisaSiUrmarita() throws Exception {
        long apaId = resurse.findByNume("Apă potabilă").orElseThrow().getId();

        JsonNode creata = citeste(mvc.perform(post("/api/cereri").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"descriere":"Nu mai avem apă de două zile","adresa":"Str. Brăilei 150, Galați",
                         "latitudine":45.438,"longitudine":28.012,"nrPersoane":4,"areVulnerabili":true,
                         "nivelUrgenta":"RIDICAT","judetCod":"GL",
                         "resurse":[{"resursaId":%d,"cantitate":20},{"resursaId":%d,"cantitate":5}]}"""
                        .formatted(apaId, apaId)))
                .andExpect(status().isCreated()));
        String cod = creata.get("codUrmarire").asText();
        String confirmare = creata.get("codConfirmare").asText();

        mvc.perform(get("/api/cereri/{cod}", cod.toLowerCase()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("NOUA"))
                .andExpect(jsonPath("$.nivelUrgenta").value("RIDICAT"))
                .andExpect(jsonPath("$.codConfirmare").doesNotExist());

        tranzactie.executeWithoutResult(t -> {
            CerereAjutor salvata = cereri.findByCodUrmarire(cod).orElseThrow();
            assertThat(encoder.matches(confirmare, salvata.getCodConfirmare())).isTrue();
            assertThat(salvata.getResurseCerute()).singleElement()
                    .satisfies(rc -> assertThat(rc.getCantitate()).isEqualTo(25));
        });
    }

    @Test
    void judetNecunoscutDa404() throws Exception {
        mvc.perform(post("/api/adaposturi").with(coordonator()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"nume":"X","adresa":"Y","latitudine":45,"longitudine":28,"capacitate":5,"judetCod":"ZZ"}"""))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mesaj", containsString("ZZ")));
    }

    @Test
    void documentatiaSwaggerEsteDisponibila() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("ResQ API"))
                .andExpect(jsonPath("$.paths['/api/cereri']").exists())
                .andExpect(jsonPath("$.paths['/api/stocuri/{id}/miscari']").exists());
    }

    private ResultActions miscare(long stocId, String tip, int cantitate) throws Exception {
        return mvc.perform(post("/api/stocuri/{id}/miscari", stocId).with(coordonator()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"tip\":\"" + tip + "\",\"cantitate\":" + cantitate + "}"));
    }

    private JsonNode citeste(ResultActions rezultat) throws Exception {
        return json.readTree(rezultat.andReturn().getResponse().getContentAsString());
    }
}
