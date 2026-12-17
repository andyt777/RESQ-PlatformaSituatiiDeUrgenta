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

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:resq_etapa8;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
        "spring.task.scheduling.enabled=false"
})
class ReplayEtapa8Test {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;

    @Test
    void replayReturneazaCronologieOrdonataPeHarta() throws Exception {
        MvcResult loginRes = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "email", "coordonator@resq.ro", "parola", DataInitializer.PAROLA_COORDONATOR))))
                .andExpect(status().isOk())
                .andReturn();
        String token = json.readTree(loginRes.getResponse().getContentAsString()).get("token").asText();

        MvcResult replayRes = mvc.perform(get("/api/replay")
                        .header("Authorization", "Bearer " + token)
                        .param("judet", "GL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalEvenimente").isNumber())
                .andReturn();

        JsonNode body = json.readTree(replayRes.getResponse().getContentAsString());
        assertThat(body.get("totalEvenimente").asInt()).isGreaterThan(0);
        JsonNode evs = body.get("evenimente");
        assertThat(evs.size()).isEqualTo(body.get("totalEvenimente").asInt());
        for (int i = 1; i < evs.size(); i++) {
            String prev = evs.get(i - 1).get("moment").asText();
            String curr = evs.get(i).get("moment").asText();
            assertThat(curr).isGreaterThanOrEqualTo(prev);
        }
    }
}
