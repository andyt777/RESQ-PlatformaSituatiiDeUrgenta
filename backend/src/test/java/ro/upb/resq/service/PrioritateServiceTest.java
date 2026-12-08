package ro.upb.resq.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.jpa.domain.Specification;
import ro.upb.resq.model.dto.CerereCoadaDto;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.Judet;
import ro.upb.resq.model.enums.NivelUrgenta;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.repository.CerereAjutorRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.PriorityQueue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static ro.upb.resq.Fixturi.cerere;
import static ro.upb.resq.Fixturi.galati;

@ExtendWith(MockitoExtension.class)
class PrioritateServiceTest {

    private static final Clock CEAS = Clock.fixed(Instant.parse("2026-11-28T12:00:00Z"), ZoneOffset.UTC);
    private static final LocalDateTime ACUM = LocalDateTime.now(CEAS);

    @Mock private CerereAjutorRepository cereri;

    private final Judet gl = galati();

    private PrioritateService service() {
        return new PrioritateService(cereri, CEAS);
    }

    @Test
    void formulaScorului() {
        // 100·4 + 5·3 + 30·1 + 60/10 = 400 + 15 + 30 + 6
        CerereAjutor c = cerere(1, NivelUrgenta.CRITIC, 3, true, false, ACUM.minusMinutes(60), gl);

        assertThat(service().scor(c, ACUM)).isEqualTo(451.0);
    }

    @Test
    void persoaneleSeNumaraCelMult20() {
        CerereAjutor douazeci = cerere(1, NivelUrgenta.MEDIU, 20, false, false, ACUM, gl);
        CerereAjutor osuta = cerere(2, NivelUrgenta.MEDIU, 100, false, false, ACUM, gl);

        assertThat(service().scor(osuta, ACUM)).isEqualTo(service().scor(douazeci, ACUM)).isEqualTo(300.0);
    }

    @Test
    void vulnerabiliiSauRanitiiDauAcelasiBonusO_singuraData() {
        CerereAjutor ambele = cerere(1, NivelUrgenta.SCAZUT, 1, true, true, ACUM, gl);
        CerereAjutor doarRaniti = cerere(2, NivelUrgenta.SCAZUT, 1, false, true, ACUM, gl);

        assertThat(service().scor(ambele, ACUM)).isEqualTo(service().scor(doarRaniti, ACUM)).isEqualTo(135.0);
    }

    @Test
    void oCerereScazutaDepasesteUnaCriticaNouaAbiaDupaAproximativ3000DeMinute() {
        CerereAjutor criticaNoua = cerere(1, NivelUrgenta.CRITIC, 1, false, false, ACUM, gl);
        CerereAjutor scazuta2990 = cerere(2, NivelUrgenta.SCAZUT, 1, false, false, ACUM.minusMinutes(2990), gl);
        CerereAjutor scazuta3010 = cerere(3, NivelUrgenta.SCAZUT, 1, false, false, ACUM.minusMinutes(3010), gl);

        assertThat(service().scor(scazuta2990, ACUM)).isLessThan(service().scor(criticaNoua, ACUM));
        assertThat(service().scor(scazuta3010, ACUM)).isGreaterThan(service().scor(criticaNoua, ACUM));
    }

    @Test
    void coadaEsteOrdonataDescrescatorDupaScorSiContineDoarStatusulCerut() {
        CerereAjutor medie = cerere(1, NivelUrgenta.MEDIU, 1, false, false, ACUM, gl);
        CerereAjutor critica = cerere(2, NivelUrgenta.CRITIC, 1, false, false, ACUM, gl);
        CerereAjutor ridicata = cerere(3, NivelUrgenta.RIDICAT, 1, false, false, ACUM, gl);
        CerereAjutor alocata = cerere(4, NivelUrgenta.CRITIC, 10, true, true, ACUM, gl);
        alocata.setStatus(StatusCerere.ALOCATA);
        when(cereri.findAll(ArgumentMatchers.<Specification<CerereAjutor>>any()))
                .thenReturn(List.of(medie, critica, alocata, ridicata));

        List<CerereCoadaDto> coada = service().coada(null, null, null);

        assertThat(coada).extracting(CerereCoadaDto::getId).containsExactly(2L, 3L, 1L);
        assertThat(coada).extracting(CerereCoadaDto::getScor).isSortedAccordingTo((a, b) -> Double.compare(b, a));
    }

    @Test
    void iteratorulEliminaInTimpulParcurgeriiCererileCuAltStatus() {
        PriorityQueue<CerereAjutor> coada = new PriorityQueue<>((a, b) -> Long.compare(a.getId(), b.getId()));
        CerereAjutor noua = cerere(1, NivelUrgenta.MEDIU, 1, false, false, ACUM, gl);
        CerereAjutor rezolvata = cerere(2, NivelUrgenta.MEDIU, 1, false, false, ACUM, gl);
        rezolvata.setStatus(StatusCerere.REZOLVATA);
        coada.addAll(List.of(noua, rezolvata));

        PrioritateService.eliminaCuAltStatus(coada, StatusCerere.NOUA);

        assertThat(coada).containsExactly(noua);
    }
}
