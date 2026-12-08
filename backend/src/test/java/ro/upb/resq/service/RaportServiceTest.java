package ro.upb.resq.service;

import jakarta.validation.ValidationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ro.upb.resq.model.dto.RaportDto;
import ro.upb.resq.model.entity.Adapost;
import ro.upb.resq.model.entity.Apa;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.Judet;
import ro.upb.resq.model.entity.MiscareStoc;
import ro.upb.resq.model.entity.Stoc;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.enums.NivelUrgenta;
import ro.upb.resq.model.enums.Rol;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.model.enums.TipMiscare;
import ro.upb.resq.repository.AdapostRepository;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.JudetRepository;
import ro.upb.resq.repository.MiscareStocRepository;
import ro.upb.resq.repository.StocRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static ro.upb.resq.Fixturi.adapost;
import static ro.upb.resq.Fixturi.cerere;
import static ro.upb.resq.Fixturi.cuId;
import static ro.upb.resq.Fixturi.galati;
import static ro.upb.resq.Fixturi.resursa;

@ExtendWith(MockitoExtension.class)
class RaportServiceTest {

    private static final Clock CEAS = Clock.fixed(Instant.parse("2026-12-08T12:00:00Z"), ZoneOffset.UTC);

    @Mock private CerereAjutorRepository cereri;
    @Mock private MiscareStocRepository miscari;
    @Mock private AdapostRepository adaposturi;
    @Mock private StocRepository stocuri;
    @Mock private JudetRepository judete;

    private RaportService service() {
        return new RaportService(cereri, miscari, adaposturi, stocuri, judete, CEAS);
    }

    @Test
    void calculeazaIndicatoriiSiGenereazaCsvCuBufferedWriter() {
        Judet gl = galati();
        LocalDateTime acum = LocalDateTime.now(CEAS);
        CerereAjutor c1 = cerere(1, NivelUrgenta.CRITIC, 3, true, false, acum.minusHours(2), gl);
        c1.setStatus(StatusCerere.REZOLVATA);
        c1.setDataRezolvare(acum.minusHours(1)); // 60 min

        CerereAjutor c2 = cerere(2, NivelUrgenta.MEDIU, 2, false, false, acum.minusHours(3), gl);
        c2.setStatus(StatusCerere.REZOLVATA);
        c2.setDataRezolvare(acum.minusHours(1)); // 120 min -> media = 90 min

        CerereAjutor c3 = cerere(3, NivelUrgenta.CRITIC, 1, false, false, acum.minusMinutes(20), gl);

        Adapost a = adapost(1, 45.43, 28.01, gl);
        a.setOcupare(50); // 50 / 100 = 50%
        Apa apa = resursa(new Apa("Apă potabilă", "litri"), 1);
        Stoc s = cuId(new Stoc(a, apa, 300), 10L);
        Utilizator coord = new Utilizator("Coord", "c@resq.ro", "hash", Rol.COORDONATOR);
        MiscareStoc iesire = new MiscareStoc(s, TipMiscare.IESIRE, 40, coord);

        when(judete.findByCod("GL")).thenReturn(Optional.of(gl));
        when(cereri.findPentruRaport(eq("GL"), any(), any())).thenReturn(List.of(c1, c2, c3));
        when(miscari.findIesiriPentruRaport(eq(TipMiscare.IESIRE), eq("GL"), any(), any())).thenReturn(List.of(iesire));
        when(adaposturi.findDinJudet("GL")).thenReturn(List.of(a));
        when(stocuri.findToateCuDetalii()).thenReturn(List.of(s));

        RaportDto raport = service().genereaza("gl", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 8));

        assertThat(raport.getJudetCod()).isEqualTo("GL");
        assertThat(raport.getCereriPrimite()).isEqualTo(3);
        assertThat(raport.getCereriRezolvate()).isEqualTo(2);
        assertThat(raport.getTimpMediuRezolvareMinute()).isEqualTo(90.0);
        assertThat(raport.getGradMediuOcupare()).isEqualTo(0.5);
        assertThat(raport.getCereriPeNivel().get(NivelUrgenta.CRITIC)).isEqualTo(2L);
        assertThat(raport.getResurseDistribuite()).hasSize(1);
        assertThat(raport.getResurseDistribuite().get(0).getCantitateDistribuita()).isEqualTo(40);
        assertThat(raport.getStocuriPeJudete()).containsEntry("GL", 300);

        String csv = RaportService.scrieCsv(raport, acum);
        assertThat(csv)
                .contains("Sectiune,Indicator,Valoare,Detalii")
                .contains("01.12.2026 - 08.12.2026")
                .contains("Cereri primite,3")
                .contains("Cereri rezolvate,2")
                .contains("Apă potabilă,40");
    }

    @Test
    void respingeIntervalulInvalid() {
        assertThatThrownBy(() -> service().genereaza("GL", LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 1)))
                .isInstanceOf(ValidationException.class);
    }
}
