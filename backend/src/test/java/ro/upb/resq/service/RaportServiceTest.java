package ro.upb.resq.service;

import jakarta.validation.ValidationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ro.upb.resq.model.dto.RaportDto;
import ro.upb.resq.model.entity.Adapost;
import ro.upb.resq.model.entity.Aliment;
import ro.upb.resq.model.entity.Apa;
import ro.upb.resq.model.entity.Judet;
import ro.upb.resq.model.enums.NivelUrgenta;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.model.enums.TipMiscare;
import ro.upb.resq.repository.AdapostRepository;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.JudetRepository;
import ro.upb.resq.repository.MiscareStocRepository;
import ro.upb.resq.repository.ResursaRepository;
import ro.upb.resq.repository.StocRepository;
import ro.upb.resq.repository.raport.CantitatePeResursa;
import ro.upb.resq.repository.raport.IntervalRezolvare;
import ro.upb.resq.repository.raport.NumarPeNivel;
import ro.upb.resq.repository.raport.StocPeJudet;

import java.nio.charset.StandardCharsets;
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
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static ro.upb.resq.Fixturi.adapost;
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
    @Mock private ResursaRepository resurse;

    private RaportService service() {
        return new RaportService(cereri, miscari, adaposturi, stocuri, judete, resurse, CEAS);
    }

    @Test
    void calculeazaIndicatoriiDinAgregariSiGenereazaCsvCuBufferedWriter() {
        Judet gl = galati();
        LocalDateTime acum = LocalDateTime.now(CEAS);
        Adapost a = adapost(1, 45.43, 28.01, gl);
        a.setOcupare(50); // 50 / 100 = 50%
        Apa apa = resursa(new Apa("Apă potabilă", "litri"), 1);
        Aliment conserve = resursa(new Aliment("Conserve", "bucăți", LocalDate.of(2028, 6, 30)), 2);

        when(judete.findByCod("GL")).thenReturn(Optional.of(gl));
        when(cereri.numarPeNivelPentruRaport(eq("GL"), any(), any())).thenReturn(List.of(
                new NumarPeNivel(NivelUrgenta.CRITIC, 2L), new NumarPeNivel(NivelUrgenta.MEDIU, 1L)));
        when(cereri.intervaleRezolvarePentruRaport(eq("GL"), eq(StatusCerere.REZOLVATA), any(), any())).thenReturn(List.of(
                new IntervalRezolvare(acum.minusHours(2), acum.minusHours(1)),   // 60 min
                new IntervalRezolvare(acum.minusHours(3), acum.minusHours(1)))); // 120 min -> media 90
        when(miscari.totalPeResursaPentruRaport(eq(TipMiscare.IESIRE), eq("GL"), any(), any())).thenReturn(List.of(
                new CantitatePeResursa(1L, 40L, 2L), new CantitatePeResursa(2L, 15L, 1L)));
        when(resurse.findAllById(anyIterable())).thenReturn(List.of(apa, conserve));
        when(adaposturi.findDinJudet("GL")).thenReturn(List.of(a));
        when(stocuri.totalPeJudetPentruRaport("GL")).thenReturn(List.of(new StocPeJudet("GL", 300L)));

        RaportDto raport = service().genereaza("gl", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 8));

        assertThat(raport.getJudetCod()).isEqualTo("GL");
        assertThat(raport.getCereriPrimite()).isEqualTo(3);
        assertThat(raport.getCereriRezolvate()).isEqualTo(2);
        assertThat(raport.getTimpMediuRezolvareMinute()).isEqualTo(90.0);
        assertThat(raport.getGradMediuOcupare()).isEqualTo(0.5);
        assertThat(raport.getCereriPeNivel()).containsEntry(NivelUrgenta.CRITIC, 2L).containsEntry(NivelUrgenta.SCAZUT, 0L);
        assertThat(raport.getResurseDistribuite()).hasSize(2);
        assertThat(raport.getResurseDistribuite().get(0).getTipResursa()).isEqualTo("ALIMENT"); // ordonate pe tip
        assertThat(raport.getResurseDistribuitePeTip()).containsEntry("APA", 40L).containsEntry("ALIMENT", 15L);
        assertThat(raport.getStocuriPeJudete()).containsEntry("GL", 300);
        assertThat(raport.getAdaposturi().get(0).getEticheta()).isEqualTo(a.etichetaRaport());
        assertThat(raport.getTotalElementeRaportate()).isEqualTo(3 + 3 + 1);

        String csv = RaportService.scrieCsv(raport, acum);
        assertThat(csv)
                .startsWith("﻿Sectiune,Indicator,Valoare,Detalii\r\n")
                .contains("01.12.2026 - 08.12.2026")
                .contains("Sumar,Cereri primite,3,\r\n")
                .contains("Cereri rezolvate,2")
                .contains("Resurse distribuite pe tip,APA,40")
                .contains("Apă potabilă,40")
                .contains(a.etichetaRaport());
        // Fiecare rând se termină cu CRLF; nu există LF singur.
        assertThat(csv.replace("\r\n", "")).doesNotContain("\n");
        assertThat(csv.getBytes(StandardCharsets.UTF_8)).startsWith((byte) 0xEF, (byte) 0xBB, (byte) 0xBF);
    }

    @Test
    void respingeIntervalulInvalid() {
        assertThatThrownBy(() -> service().genereaza("GL", LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 1)))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    void respingePerioadaMaiLungaDeUnAnFaraSaInterogheze() {
        assertThatThrownBy(() -> service().genereaza(null, LocalDate.of(2025, 1, 1), LocalDate.of(2026, 12, 1)))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("366");
        verifyNoInteractions(cereri, miscari, adaposturi, stocuri);
    }

    @Test
    void acceptaExactUnAnBisect() {
        RaportService.valideazaPerioada(LocalDate.of(2028, 1, 1), LocalDate.of(2029, 1, 1)); // 366 zile
    }

    @Test
    void escapeCsvNeutralizeazaFormulele() {
        assertThat(RaportService.escapeCsv("=HYPERLINK(\"http://x\")")).isEqualTo("\"'=HYPERLINK(\"\"http://x\"\")\"");
        assertThat(RaportService.escapeCsv("+1")).isEqualTo("\"'+1\"");
        assertThat(RaportService.escapeCsv("-2+3")).isEqualTo("\"'-2+3\"");
        assertThat(RaportService.escapeCsv("@SUM(A1)")).isEqualTo("\"'@SUM(A1)\"");
        assertThat(RaportService.escapeCsv("\tcmd")).isEqualTo("\"'\tcmd\"");
        assertThat(RaportService.escapeCsv("\rcmd")).isEqualTo("\"'\rcmd\"");
    }

    @Test
    void escapeCsvPuneGhilimeleDoarUndeTrebuie() {
        assertThat(RaportService.escapeCsv(null)).isEmpty();
        assertThat(RaportService.escapeCsv("")).isEmpty();
        assertThat(RaportService.escapeCsv("Sala Dunărea")).isEqualTo("Sala Dunărea");
        assertThat(RaportService.escapeCsv("a,b")).isEqualTo("\"a,b\"");
        assertThat(RaportService.escapeCsv("a;b")).isEqualTo("\"a;b\"");
        assertThat(RaportService.escapeCsv("spune \"da\"")).isEqualTo("\"spune \"\"da\"\"\"");
        assertThat(RaportService.escapeCsv("rand\nnou")).isEqualTo("\"rand\nnou\"");
        assertThat(RaportService.escapeCsv("a=b")).isEqualTo("a=b"); // doar la început contează
    }
}
