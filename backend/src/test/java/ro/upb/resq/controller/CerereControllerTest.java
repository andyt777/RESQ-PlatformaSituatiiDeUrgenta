package ro.upb.resq.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.model.dto.CerereCreataDto;
import ro.upb.resq.model.dto.CerereRequest;
import ro.upb.resq.model.dto.StatusCerereDto;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.service.AlocareService;
import ro.upb.resq.service.CerereService;
import ro.upb.resq.service.DuplicatService;
import ro.upb.resq.service.PrioritateService;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CerereController.class)
// Testăm doar logica controllerului; securitatea are teste dedicate (SecuritateAccesTest).
@AutoConfigureMockMvc(addFilters = false)
class CerereControllerTest {

    private static final String CERERE_VALIDA = """
            {"descriere":"Apa crește, suntem blocați","adresa":"Str. Traian 10","latitudine":45.43,
             "longitudine":28.03,"nrPersoane":3,"areVulnerabili":true,"areRaniti":false,
             "nivelUrgenta":"CRITIC","judetCod":"GL","resurse":[{"resursaId":1,"cantitate":20}]}""";

    @Autowired private MockMvc mvc;
    @MockitoBean private CerereService cerereService;
    @MockitoBean private PrioritateService prioritateService;
    @MockitoBean private AlocareService alocareService;
    @MockitoBean private DuplicatService duplicatService;

    @Test
    void trimitereaIntoarceAmbeleCoduriSiExplicatiile() throws Exception {
        when(cerereService.creeaza(any(CerereRequest.class)))
                .thenReturn(new CerereCreataDto("RQ-7K3P9", "123456", null));

        mvc.perform(post("/api/cereri").contentType(MediaType.APPLICATION_JSON).content(CERERE_VALIDA))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codUrmarire").value("RQ-7K3P9"))
                .andExpect(jsonPath("$.codConfirmare").value("123456"))
                .andExpect(jsonPath("$.explicatieConfirmare", containsString("voluntarului")));
    }

    @Test
    void cerereaFaraResurseDa400() throws Exception {
        String faraResurse = CERERE_VALIDA.replace("[{\"resursaId\":1,\"cantitate\":20}]", "[]");

        mvc.perform(post("/api/cereri").contentType(MediaType.APPLICATION_JSON).content(faraResurse))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mesaj", containsString("resurse")));
        verifyNoInteractions(cerereService);
    }

    @Test
    void resursaCuCantitateInvalidaDa400() throws Exception {
        String invalid = CERERE_VALIDA.replace("\"cantitate\":20", "\"cantitate\":0");

        mvc.perform(post("/api/cereri").contentType(MediaType.APPLICATION_JSON).content(invalid))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mesaj", containsString("resurse[0].cantitate")));
    }

    @Test
    void nivelLipsaSiNrPersoaneZeroDau400() throws Exception {
        String invalid = CERERE_VALIDA.replace("\"nivelUrgenta\":\"CRITIC\",", "").replace("\"nrPersoane\":3", "\"nrPersoane\":0");

        mvc.perform(post("/api/cereri").contentType(MediaType.APPLICATION_JSON).content(invalid))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mesaj", containsString("nivelUrgenta")))
                .andExpect(jsonPath("$.mesaj", containsString("nrPersoane")));
    }

    @Test
    void descriereaDoarDinSpatiiDa400() throws Exception {
        String invalid = CERERE_VALIDA.replace("Apa crește, suntem blocați", "            x");

        mvc.perform(post("/api/cereri").contentType(MediaType.APPLICATION_JSON).content(invalid))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mesaj", containsString("descriere")));
        verifyNoInteractions(cerereService);
    }

    @Test
    void contentTypeGresitDa415NuEroareInterna() throws Exception {
        mvc.perform(post("/api/cereri").contentType(MediaType.TEXT_PLAIN).content("text"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.eroare").value("CerereInvalida"));
    }

    @Test
    void statusulDupaCod() throws Exception {
        StatusCerereDto dto = new StatusCerereDto();
        dto.setCodUrmarire("RQ-7K3P9");
        dto.setStatus(StatusCerere.NOUA);
        when(cerereService.statusDupaCod("RQ-7K3P9")).thenReturn(dto);

        mvc.perform(get("/api/cereri/RQ-7K3P9"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("NOUA"))
                .andExpect(jsonPath("$.adresa").doesNotExist());
    }

    @Test
    void codulCuFormatGresitDa400() throws Exception {
        mvc.perform(get("/api/cereri/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.eroare").value("ValidareEsuata"))
                .andExpect(jsonPath("$.mesaj").value("codul de urmărire are forma RQ-XXXXX"));
        verifyNoInteractions(cerereService);
    }

    @Test
    void codulNecunoscutDa404() throws Exception {
        when(cerereService.statusDupaCod("RQ-22222")).thenThrow(new ResursaInexistentaException("Cerere", "RQ-22222"));

        mvc.perform(get("/api/cereri/RQ-22222"))
                .andExpect(status().isNotFound());
    }
}
