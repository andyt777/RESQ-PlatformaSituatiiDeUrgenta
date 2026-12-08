package ro.upb.resq.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ro.upb.resq.exception.CodConfirmareInvalidException;
import ro.upb.resq.model.dto.ActiuneOfflineRequest;
import ro.upb.resq.model.dto.MisiuneDto;
import ro.upb.resq.model.dto.RezultatActiuneOfflineDto;
import ro.upb.resq.model.entity.ActiuneOffline;
import ro.upb.resq.model.entity.Voluntar;
import ro.upb.resq.model.enums.Abilitate;
import ro.upb.resq.model.enums.TipActiuneOffline;
import ro.upb.resq.repository.ActiuneOfflineRepository;
import ro.upb.resq.repository.VoluntarRepository;
import ro.upb.resq.security.UtilizatorCurent;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static ro.upb.resq.Fixturi.galati;
import static ro.upb.resq.Fixturi.voluntar;

@ExtendWith(MockitoExtension.class)
class SincronizareServiceTest {

    private static final Clock CEAS = Clock.fixed(Instant.parse("2026-12-01T10:00:00Z"), ZoneOffset.UTC);

    @Mock private MisiuneService misiuneService;
    @Mock private ActiuneOfflineRepository actiuniOffline;
    @Mock private VoluntarRepository voluntari;
    @Mock private UtilizatorCurent utilizatorCurent;

    private SincronizareService service() {
        return new SincronizareService(misiuneService, actiuniOffline, voluntari, utilizatorCurent, CEAS);
    }

    @Test
    void executaActiunileInOrdineSiSalveazaEvidenta() {
        Voluntar v = voluntar(1, galati(), Abilitate.SOFER);
        when(utilizatorCurent.id()).thenReturn(v.getUtilizator().getId());
        when(voluntari.findByUtilizatorId(v.getUtilizator().getId())).thenReturn(Optional.of(v));
        when(actiuniOffline.findByVoluntarIdAndCodActiune(1L, "act-1")).thenReturn(Optional.empty());
        when(actiuniOffline.findByVoluntarIdAndCodActiune(1L, "act-2")).thenReturn(Optional.empty());

        MisiuneDto pornita = new MisiuneDto();
        pornita.setId(10L);
        MisiuneDto finalizata = new MisiuneDto();
        finalizata.setId(10L);
        when(misiuneService.porneste(10L)).thenReturn(pornita);
        when(misiuneService.finalizeaza(10L, "123456")).thenReturn(finalizata);

        List<RezultatActiuneOfflineDto> rezultate = service().sincronizeaza(List.of(
                new ActiuneOfflineRequest("act-1", TipActiuneOffline.PORNIRE, 10L, null, LocalDateTime.now(CEAS)),
                new ActiuneOfflineRequest("act-2", TipActiuneOffline.FINALIZARE, 10L, "123456", LocalDateTime.now(CEAS))
        ));

        assertThat(rezultate).hasSize(2);
        assertThat(rezultate.get(0).isSucces()).isTrue();
        assertThat(rezultate.get(0).isDuplicat()).isFalse();
        assertThat(rezultate.get(1).isSucces()).isTrue();
        verify(misiuneService).porneste(10L);
        verify(misiuneService).finalizeaza(10L, "123456");
    }

    @Test
    void ignoraActiuneaDejaProcesataPentruIdempotenta() {
        Voluntar v = voluntar(1, galati(), Abilitate.SOFER);
        when(utilizatorCurent.id()).thenReturn(v.getUtilizator().getId());
        when(voluntari.findByUtilizatorId(v.getUtilizator().getId())).thenReturn(Optional.of(v));
        ActiuneOffline existenta = new ActiuneOffline("act-1", v, 10L, TipActiuneOffline.PORNIRE,
                true, "Acțiune sincronizată.", null, LocalDateTime.now(CEAS));
        when(actiuniOffline.findByVoluntarIdAndCodActiune(1L, "act-1")).thenReturn(Optional.of(existenta));

        List<RezultatActiuneOfflineDto> rezultate = service().sincronizeaza(List.of(
                new ActiuneOfflineRequest("act-1", TipActiuneOffline.PORNIRE, 10L, null, null)
        ));

        assertThat(rezultate).hasSize(1);
        assertThat(rezultate.get(0).isDuplicat()).isTrue();
        assertThat(rezultate.get(0).isSucces()).isTrue();
        verify(misiuneService, never()).porneste(any());
        verify(actiuniOffline, never()).save(any());
    }

    @Test
    void codGresitReturneazaEroarePeActiuneFaraSaOpreascaLotul() {
        Voluntar v = voluntar(1, galati(), Abilitate.SOFER);
        when(utilizatorCurent.id()).thenReturn(v.getUtilizator().getId());
        when(voluntari.findByUtilizatorId(v.getUtilizator().getId())).thenReturn(Optional.of(v));
        when(actiuniOffline.findByVoluntarIdAndCodActiune(1L, "act-bad")).thenReturn(Optional.empty());
        when(actiuniOffline.findByVoluntarIdAndCodActiune(1L, "act-ok")).thenReturn(Optional.empty());
        when(misiuneService.finalizeaza(10L, "000000"))
                .thenThrow(new CodConfirmareInvalidException("Cod de confirmare greșit. Mai ai 4 încercări."));
        when(misiuneService.porneste(11L)).thenReturn(new MisiuneDto());

        List<RezultatActiuneOfflineDto> rezultate = service().sincronizeaza(List.of(
                new ActiuneOfflineRequest("act-bad", TipActiuneOffline.FINALIZARE, 10L, "000000", null),
                new ActiuneOfflineRequest("act-ok", TipActiuneOffline.PORNIRE, 11L, null, null)
        ));

        assertThat(rezultate.get(0).isSucces()).isFalse();
        assertThat(rezultate.get(0).getMesaj()).contains("Cod de confirmare greșit");
        assertThat(rezultate.get(1).isSucces()).isTrue();
    }
}
