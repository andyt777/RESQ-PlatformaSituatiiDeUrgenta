package ro.upb.resq;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import ro.upb.resq.model.dto.CerereCreataDto;
import ro.upb.resq.model.dto.CerereRequest;
import ro.upb.resq.model.dto.ResursaCerutaRequest;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.CerereIdempotenta;
import ro.upb.resq.model.enums.NivelUrgenta;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.CerereIdempotentaRepository;
import ro.upb.resq.repository.ResursaRepository;
import ro.upb.resq.service.CerereService;
import ro.upb.resq.service.IdempotentaCerereService;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Teste Etapa 1 (IMPLEMENTARE.md): idempotență și concurență pe POST /api/cereri,
 * expirare și curățare chei, raportare pentru altcineva, consimțământ GDPR și i18n server.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class IdempotentaCerereConcurentaTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private CerereService cerereService;

    @Autowired
    private IdempotentaCerereService idempotentaService;

    @Autowired
    private CerereAjutorRepository cereri;

    @Autowired
    private CerereIdempotentaRepository idempotente;

    @Autowired
    private ResursaRepository resurse;

    private CerereRequest formularValid() {
        Long resursaId = resurse.findAll().get(0).getId();
        CerereRequest req = new CerereRequest();
        req.setDescriere("Apa a intrat în curte, avem nevoie urgentă de apă potabilă și alimente.");
        req.setAdresa("Str. Dunării nr. 22, Galați");
        req.setLatitudine(45.435);
        req.setLongitudine(28.055);
        req.setNrPersoane(3);
        req.setAreVulnerabili(true);
        req.setAreRaniti(false);
        req.setNivelUrgenta(NivelUrgenta.RIDICAT);
        req.setJudetCod("GL");
        req.setResurse(List.of(new ResursaCerutaRequest(resursaId, 4)));
        req.setConsimtamantGdpr(true);
        return req;
    }

    @Test
    void retrimitereaCuAceeasiCheieIdempotentaNuCreeazaADouaCerere() throws Exception {
        long inainte = cereri.count();
        String cheie = "idem-seq-" + UUID.randomUUID();
        String body = json.writeValueAsString(formularValid());

        String raspuns1 = mvc.perform(post("/api/cereri")
                        .header("Idempotency-Key", cheie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        String raspuns2 = mvc.perform(post("/api/cereri")
                        .header("Idempotency-Key", cheie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        CerereCreataDto dto1 = json.readValue(raspuns1, CerereCreataDto.class);
        CerereCreataDto dto2 = json.readValue(raspuns2, CerereCreataDto.class);

        assertThat(dto2.getCodUrmarire()).isEqualTo(dto1.getCodUrmarire());
        assertThat(dto2.getCodConfirmare()).isEqualTo(dto1.getCodConfirmare());
        assertThat(cereri.count()).isEqualTo(inainte + 1);
    }

    @Test
    void trimiteriConcurenteCuAceeasiCheieCreeazaOSinguraCerereSiReturneazaAcelasiRezultat() throws Exception {
        long inainte = cereri.count();
        String cheie = "idem-conc-" + UUID.randomUUID();
        int numarFire = 5;

        ExecutorService pool = Executors.newFixedThreadPool(numarFire);
        CountDownLatch gata = new CountDownLatch(numarFire);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<CerereCreataDto>> rezultate = new ArrayList<>();

        try {
            for (int i = 0; i < numarFire; i++) {
                rezultate.add(pool.submit(() -> {
                    gata.countDown();
                    start.await();
                    return cerereService.creeaza(formularValid(), cheie);
                }));
            }
            gata.await();
            start.countDown();

            List<CerereCreataDto> raspunsuri = new ArrayList<>();
            for (Future<CerereCreataDto> f : rezultate) {
                raspunsuri.add(f.get());
            }

            Set<String> coduriUrmarire = raspunsuri.stream()
                    .map(CerereCreataDto::getCodUrmarire)
                    .collect(Collectors.toSet());
            Set<String> coduriConfirmare = raspunsuri.stream()
                    .map(CerereCreataDto::getCodConfirmare)
                    .collect(Collectors.toSet());

            assertThat(coduriUrmarire).hasSize(1);
            assertThat(coduriConfirmare).hasSize(1);
            assertThat(cereri.count()).isEqualTo(inainte + 1);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void cheileExpirateNuSeMaiReturneazaSiSuntCuratate() {
        CerereCreataDto creata = cerereService.creeaza(formularValid());
        CerereAjutor entitate = cereri.findByCodUrmarire(creata.getCodUrmarire()).orElseThrow();
        String cheieExpirata = "idem-exp-" + UUID.randomUUID();

        idempotente.save(new CerereIdempotenta(
                cheieExpirata,
                entitate,
                "{\"codUrmarire\":\"" + creata.getCodUrmarire() + "\",\"codConfirmare\":\"123456\"}",
                LocalDateTime.now().minusHours(30),
                LocalDateTime.now().minusHours(6)));

        assertThat(idempotentaService.gasesteValida(cheieExpirata)).isEmpty();
        assertThat(idempotentaService.curataExpirate()).isGreaterThanOrEqualTo(1);
        assertThat(idempotente.findByCheieIdempotenta(cheieExpirata)).isEmpty();
    }

    @Test
    void raportarePentruAltcinevaSiConsimtamantGdprSuntValidateSiSalvate() throws Exception {
        CerereRequest faraGdpr = formularValid();
        faraGdpr.setConsimtamantGdpr(false);
        mvc.perform(post("/api/cereri")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(faraGdpr)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.eroare").value("ValidareEsuata"));

        CerereRequest faraRaportor = formularValid();
        faraRaportor.setRaportatPentruAltcineva(true);
        mvc.perform(post("/api/cereri")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(faraRaportor)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.eroare").value("ValidareEsuata"));

        CerereRequest complet = formularValid();
        complet.setRaportatPentruAltcineva(true);
        complet.setRaportorNume("Ion Popescu (vecin)");
        complet.setRaportorContact("0722111222");
        complet.setBeneficiarNume("Maria Ionescu");

        String raspuns = mvc.perform(post("/api/cereri")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(complet)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        CerereCreataDto dto = json.readValue(raspuns, CerereCreataDto.class);

        CerereAjutor salvata = cereri.findByCodUrmarire(dto.getCodUrmarire()).orElseThrow();
        assertThat(salvata.isConsimtamantGdpr()).isTrue();
        assertThat(salvata.getDataConsimtamant()).isNotNull();
        assertThat(salvata.isRaportatPentruAltcineva()).isTrue();
        assertThat(salvata.getRaportorNume()).isEqualTo("Ion Popescu (vecin)");
        assertThat(salvata.getRaportorContact()).isEqualTo("0722111222");
        assertThat(salvata.getBeneficiarNume()).isEqualTo("Maria Ionescu");
    }

    @Test
    void mesajeleDeEroareSuntLocalizateInEnUaSiHuDupaAcceptLanguage() throws Exception {
        mvc.perform(get("/api/cereri/RQ-99999").header("Accept-Language", "en"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mesaj", containsString("not found")));

        mvc.perform(get("/api/cereri/RQ-99999").header("Accept-Language", "ua"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mesaj", containsString("не знайдено")));

        mvc.perform(get("/api/cereri/RQ-99999").header("Accept-Language", "hu"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mesaj", containsString("nem található")));

        mvc.perform(post("/api/cereri")
                        .header("Accept-Language", "en")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{invalid-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mesaj", containsString("format is invalid")));
    }
}
