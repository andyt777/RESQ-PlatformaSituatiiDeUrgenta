package ro.upb.resq.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ro.upb.resq.exception.AdapostPlinException;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.model.dto.AdapostDto;
import ro.upb.resq.model.dto.AdapostRequest;
import ro.upb.resq.service.AdapostService;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdapostController.class)
// Testăm doar logica controllerului; securitatea are teste dedicate (SecuritateAccesTest).
@AutoConfigureMockMvc(addFilters = false)
class AdapostControllerTest {

    private static final String ADAPOST_VALID = """
            {"nume":"Sala Dunărea","adresa":"Str. Brăilei 1","latitudine":45.43,"longitudine":28.0,
             "capacitate":100,"ocupare":10,"judetCod":"GL"}""";

    @Autowired private MockMvc mvc;
    @MockitoBean private AdapostService adapostService;

    private static AdapostDto dto() {
        AdapostDto dto = new AdapostDto();
        dto.setId(1L);
        dto.setNume("Sala Dunărea");
        dto.setJudetCod("GL");
        return dto;
    }

    @Test
    void listeazaFiltratDupaJudet() throws Exception {
        when(adapostService.listeaza("GL")).thenReturn(List.of(dto()));

        mvc.perform(get("/api/adaposturi").param("judet", "GL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nume").value("Sala Dunărea"));
    }

    @Test
    void creeazaIntoarce201() throws Exception {
        when(adapostService.creeaza(any(AdapostRequest.class))).thenReturn(dto());

        mvc.perform(post("/api/adaposturi").contentType(MediaType.APPLICATION_JSON).content(ADAPOST_VALID))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void campurileInvalideDau400CuCorpulStandard() throws Exception {
        String invalid = """
                {"nume":"","adresa":"Str. 1","latitudine":95,"longitudine":28.0,"capacitate":0,"judetCod":"GL"}""";

        mvc.perform(post("/api/adaposturi").contentType(MediaType.APPLICATION_JSON).content(invalid))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.eroare").value("ValidareEsuata"))
                .andExpect(jsonPath("$.mesaj", containsString("nume")))
                .andExpect(jsonPath("$.mesaj", containsString("latitudine")))
                .andExpect(jsonPath("$.mesaj", containsString("capacitate")))
                .andExpect(jsonPath("$.timestamp").exists());
        verifyNoInteractions(adapostService);
    }

    @Test
    void jsonInvalidDa400() throws Exception {
        mvc.perform(post("/api/adaposturi").contentType(MediaType.APPLICATION_JSON).content("{nu e json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.eroare").value("FormatInvalid"));
    }

    @Test
    void ocupareaPesteCapacitateDa409() throws Exception {
        when(adapostService.editeaza(eq(1L), any(AdapostRequest.class)))
                .thenThrow(new AdapostPlinException("Ocuparea depășește capacitatea."));

        mvc.perform(put("/api/adaposturi/1").contentType(MediaType.APPLICATION_JSON).content(ADAPOST_VALID))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.eroare").value("AdapostPlin"));
    }

    @Test
    void adapostulInexistentDa404() throws Exception {
        when(adapostService.stocuri(9L)).thenThrow(new ResursaInexistentaException("Adăpost", 9L));

        mvc.perform(get("/api/adaposturi/9/stocuri"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.eroare").value("ResursaInexistenta"));
    }

    @Test
    void idNenumericDa400() throws Exception {
        mvc.perform(get("/api/adaposturi/abc"))
                .andExpect(status().isBadRequest());
    }
}
