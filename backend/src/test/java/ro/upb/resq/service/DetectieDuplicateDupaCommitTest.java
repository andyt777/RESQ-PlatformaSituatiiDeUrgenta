package ro.upb.resq.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import ro.upb.resq.model.dto.CerereCreataDto;
import ro.upb.resq.model.dto.CerereRequest;
import ro.upb.resq.model.dto.ResursaCerutaRequest;
import ro.upb.resq.model.enums.NivelUrgenta;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.ResursaRepository;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

/**
 * Detectarea duplicatelor rulează DUPĂ commit-ul cererii (SPEC 8.5, 8.8): orice excepție a ei
 * (ML căzut, eroare de bază de date) nu mai poate anula cererea cetățeanului.
 * Testul NU e @Transactional, altfel commit-ul (și deci ascultătorul AFTER_COMMIT) n-ar avea loc.
 */
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties =
        "spring.datasource.url=jdbc:h2:mem:resq_duplicate_commit;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1")
class DetectieDuplicateDupaCommitTest {

    @Autowired private CerereService cerereService;
    @Autowired private CerereAjutorRepository cereri;
    @Autowired private ResursaRepository resurse;

    @MockitoBean private DuplicatService duplicatService;

    @Test
    void cerereaRamaneSalvataChiarDacaDetectareaDuplicatelorArunca() {
        doThrow(new IllegalStateException("Detectarea a eșuat")).when(duplicatService).detecteazaPentruJudet(anyLong());

        CerereCreataDto creata = cerereService.creeaza(formular());

        assertThat(cereri.findByCodUrmarire(creata.getCodUrmarire()))
                .hasValueSatisfying(c -> assertThat(c.getStatus()).isEqualTo(StatusCerere.NOUA));
        // Ascultătorul chiar a rulat (și a înghițit excepția), nu doar a fost ocolit.
        verify(duplicatService).detecteazaPentruJudet(anyLong());
    }

    private CerereRequest formular() {
        long apaId = resurse.findByNume("Apă potabilă").orElseThrow().getId();
        CerereRequest f = new CerereRequest();
        f.setDescriere("Apa a intrat în casă, avem nevoie de apă potabilă.");
        f.setAdresa("Str. Brăilei 7, Galați");
        f.setLatitudine(45.437);
        f.setLongitudine(28.009);
        f.setNrPersoane(2);
        f.setNivelUrgenta(NivelUrgenta.RIDICAT);
        f.setJudetCod("GL");
        f.setResurse(List.of(new ResursaCerutaRequest(apaId, 5)));
        return f;
    }
}
