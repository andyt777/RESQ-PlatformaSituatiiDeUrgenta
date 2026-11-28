package ro.upb.resq.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ro.upb.resq.exception.StocInsuficientException;
import ro.upb.resq.model.dto.MiscareStocDto;
import ro.upb.resq.model.dto.MiscareStocRequest;
import ro.upb.resq.model.enums.TipMiscare;
import ro.upb.resq.service.StocService;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(StocController.class)
// Testăm doar logica controllerului; securitatea are teste dedicate (SecuritateAccesTest).
@AutoConfigureMockMvc(addFilters = false)
class StocControllerTest {

    @Autowired private MockMvc mvc;
    @MockitoBean private StocService stocService;

    @Test
    void inregistreazaDonatia() throws Exception {
        MiscareStocDto dto = new MiscareStocDto();
        dto.setTip(TipMiscare.INTRARE);
        dto.setCantitate(50);
        when(stocService.inregistreazaMiscare(eq(3L), any(MiscareStocRequest.class))).thenReturn(dto);

        mvc.perform(post("/api/stocuri/3/miscari").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tip\":\"INTRARE\",\"cantitate\":50}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tip").value("INTRARE"))
                .andExpect(jsonPath("$.cantitate").value(50));
    }

    @Test
    void iesireaPreaMareDa409() throws Exception {
        when(stocService.inregistreazaMiscare(eq(3L), any(MiscareStocRequest.class)))
                .thenThrow(new StocInsuficientException("Apă", 10, 20));

        mvc.perform(post("/api/stocuri/3/miscari").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tip\":\"IESIRE\",\"cantitate\":20}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.eroare").value("StocInsuficient"));
    }

    @Test
    void cantitateaZeroSauTipLipsaDau400() throws Exception {
        mvc.perform(post("/api/stocuri/3/miscari").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cantitate\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.eroare").value("ValidareEsuata"));
        verifyNoInteractions(stocService);
    }

    @Test
    void tipNecunoscutDa400() throws Exception {
        mvc.perform(post("/api/stocuri/3/miscari").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tip\":\"FURT\",\"cantitate\":5}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.eroare").value("FormatInvalid"));
    }

    @Test
    void istoricul() throws Exception {
        when(stocService.istoric(3L)).thenReturn(List.of(new MiscareStocDto(), new MiscareStocDto()));

        mvc.perform(get("/api/stocuri/3/miscari"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }
}
