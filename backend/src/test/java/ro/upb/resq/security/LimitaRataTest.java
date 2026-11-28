package ro.upb.resq.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.net.URI;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Limita de rată pornită, cu praguri mici, ca s-o putem atinge într-un test. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "resq.protectie.limita-activa=true",
        "resq.protectie.limita-cereri=2",
        "resq.protectie.limita-urmarire=3",
        "resq.protectie.limita-login=2"})
class LimitaRataTest {

    @Autowired private MockMvc mvc;

    @Test
    void aTreiaCerereDePeAcelasiIpPrimeste429CuCorpulStandard() throws Exception {
        for (int i = 0; i < 2; i++) {
            // Corp invalid intenționat: limita se aplică înaintea validării, deci contează și cererile greșite.
            mvc.perform(post("/api/cereri").with(ip("10.0.0.1")).contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isBadRequest());
        }

        mvc.perform(post("/api/cereri").with(ip("10.0.0.1")).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.eroare").value("PreaMulteCereri"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void altIpNuEsteAfectat() throws Exception {
        for (int i = 0; i < 3; i++) {
            mvc.perform(post("/api/cereri").with(ip("10.0.0.2")).contentType(MediaType.APPLICATION_JSON).content("{}"));
        }

        mvc.perform(post("/api/cereri").with(ip("10.0.0.3")).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void urmarireaAreLimitaProprie() throws Exception {
        for (int i = 0; i < 3; i++) {
            mvc.perform(get("/api/cereri/RQ-22222").with(ip("10.0.0.4"))).andExpect(status().isNotFound());
        }

        mvc.perform(get("/api/cereri/RQ-22222").with(ip("10.0.0.4"))).andExpect(status().isTooManyRequests());
    }

    @Test
    void loginulAreLimitaProprie() throws Exception {
        String corp = "{\"email\":\"cineva@resq.ro\",\"parola\":\"gresita\"}";
        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/api/auth/login").with(ip("10.0.0.5")).contentType(MediaType.APPLICATION_JSON).content(corp))
                    .andExpect(status().isUnauthorized());
        }

        mvc.perform(post("/api/auth/login").with(ip("10.0.0.5")).contentType(MediaType.APPLICATION_JSON).content(corp))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void caleaCuLitereCodificateNuOcolesteLimita() throws Exception {
        String corp = "{\"email\":\"cineva@resq.ro\",\"parola\":\"gresita\"}";
        // „%69” este „i”: /api/auth/log%69n ajunge tot la login, deci trebuie numărat la login.
        for (int i = 0; i < 2; i++) {
            mvc.perform(post(URI.create("/api/auth/log%69n")).with(ip("10.0.0.7"))
                            .contentType(MediaType.APPLICATION_JSON).content(corp))
                    .andExpect(status().isUnauthorized());
        }

        mvc.perform(post(URI.create("/api/auth/log%69n")).with(ip("10.0.0.7"))
                        .contentType(MediaType.APPLICATION_JSON).content(corp))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void endpointurileCoordonatoruluiNuIntraInLimitaFormularului() throws Exception {
        for (int i = 0; i < 4; i++) {
            // /api/cereri/1/alocare nu e formularul public: fără token dă 401, niciodată 429.
            mvc.perform(post("/api/cereri/1/alocare").with(ip("10.0.0.6"))).andExpect(status().isUnauthorized());
        }
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor ip(String adresa) {
        return cerere -> {
            cerere.setRemoteAddr(adresa);
            return cerere;
        };
    }
}
