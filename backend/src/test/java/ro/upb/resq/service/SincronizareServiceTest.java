package ro.upb.resq.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import ro.upb.resq.exception.CodConfirmareInvalidException;
import ro.upb.resq.exception.TranzitieInvalidaException;
import ro.upb.resq.model.dto.ActiuneOfflineRequest;
import ro.upb.resq.model.dto.MisiuneDto;
import ro.upb.resq.model.dto.RezultatActiuneOfflineDto;
import ro.upb.resq.model.entity.ActiuneOffline;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.Misiune;
import ro.upb.resq.model.entity.Voluntar;
import ro.upb.resq.model.enums.Abilitate;
import ro.upb.resq.model.enums.NivelUrgenta;
import ro.upb.resq.model.enums.StatusMisiune;
import ro.upb.resq.model.enums.TipActiuneOffline;
import ro.upb.resq.repository.ActiuneOfflineRepository;
import ro.upb.resq.repository.MisiuneRepository;
import ro.upb.resq.repository.VoluntarRepository;
import ro.upb.resq.security.UtilizatorCurent;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static ro.upb.resq.Fixturi.adapost;
import static ro.upb.resq.Fixturi.cerere;
import static ro.upb.resq.Fixturi.cuId;
import static ro.upb.resq.Fixturi.galati;
import static ro.upb.resq.Fixturi.voluntar;

@ExtendWith(MockitoExtension.class)
class SincronizareServiceTest {

    private static final Clock CEAS = Clock.fixed(Instant.parse("2026-12-01T10:00:00Z"), ZoneOffset.UTC);

    /** Manager de tranzacții fals: numără commit-urile și rollback-urile, fără bază de date. */
    static final class TranzactiiNumarate extends AbstractPlatformTransactionManager {
        final List<String> evenimente = new ArrayList<>();

        @Override
        protected Object doGetTransaction() {
            return new Object();
        }

        @Override
        protected void doBegin(Object transaction, TransactionDefinition definition) {
            evenimente.add("begin");
        }

        @Override
        protected void doCommit(DefaultTransactionStatus status) {
            evenimente.add("commit");
        }

        @Override
        protected void doRollback(DefaultTransactionStatus status) {
            evenimente.add("rollback");
        }
    }

    @Mock private MisiuneService misiuneService;
    @Mock private MisiuneRepository misiuni;
    @Mock private ActiuneOfflineRepository actiuniOffline;
    @Mock private VoluntarRepository voluntari;
    @Mock private UtilizatorCurent utilizatorCurent;

    private final TranzactiiNumarate tranzactii = new TranzactiiNumarate();
    private final Voluntar v = voluntar(1, galati(), Abilitate.SOFER);
    private final List<ActiuneOffline> salvate = new ArrayList<>();

    private SincronizareService service() {
        return new SincronizareService(misiuneService, misiuni, actiuniOffline, voluntari, utilizatorCurent,
                tranzactii, CEAS);
    }

    @BeforeEach
    void setUp() {
        lenient().when(utilizatorCurent.id()).thenReturn(v.getUtilizator().getId());
        lenient().when(voluntari.findByUtilizatorId(v.getUtilizator().getId())).thenReturn(Optional.of(v));
        lenient().when(voluntari.getReferenceById(1L)).thenReturn(v);
        lenient().when(actiuniOffline.findByVoluntarIdAndCodActiune(any(), any())).thenReturn(Optional.empty());
        lenient().when(actiuniOffline.saveAndFlush(any())).thenAnswer(inv -> {
            salvate.add(inv.getArgument(0));
            return inv.getArgument(0);
        });
    }

    private Misiune misiune(long id, StatusMisiune status) {
        CerereAjutor c = cerere(id, NivelUrgenta.MEDIU, 2, false, false, LocalDateTime.now(CEAS), galati());
        Misiune m = cuId(new Misiune(v, c, adapost(1, 45.43, 28.01, galati())), id);
        m.setStatus(status);
        lenient().when(misiuni.findByIdPentruActualizare(id)).thenReturn(Optional.of(m));
        return m;
    }

    private static MisiuneDto dto(long id) {
        MisiuneDto dto = new MisiuneDto();
        dto.setId(id);
        return dto;
    }

    @Test
    void executaActiunileInOrdineSiSalveazaEvidentaInAceeasiTranzactie() {
        misiune(10, StatusMisiune.ACTIVA);
        when(misiuneService.porneste(10L)).thenReturn(dto(10));
        when(misiuneService.finalizeaza(10L, "123456")).thenReturn(dto(10));

        List<RezultatActiuneOfflineDto> rezultate = service().sincronizeaza(List.of(
                new ActiuneOfflineRequest("act-1", TipActiuneOffline.PORNIRE, 10L, null, LocalDateTime.now(CEAS)),
                new ActiuneOfflineRequest("act-2", TipActiuneOffline.FINALIZARE, 10L, "123456", LocalDateTime.now(CEAS))
        ));

        assertThat(rezultate).extracting(RezultatActiuneOfflineDto::isSucces).containsExactly(true, true);
        assertThat(rezultate).extracting(RezultatActiuneOfflineDto::isDuplicat).containsExactly(false, false);
        verify(misiuneService).porneste(10L);
        verify(misiuneService).finalizeaza(10L, "123456");
        // Evidența e inserată înainte de acțiune și completată cu rezultatul, în aceeași tranzacție.
        assertThat(salvate).extracting(ActiuneOffline::getCodActiune).containsExactly("act-1", "act-2");
        assertThat(salvate).allMatch(ActiuneOffline::isSucces);
        assertThat(tranzactii.evenimente).containsExactly("begin", "commit", "begin", "commit");
    }

    @Test
    void ignoraActiuneaDejaProcesataPentruIdempotenta() {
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
        verify(actiuniOffline, never()).saveAndFlush(any());
    }

    @Test
    void codGresitSeMemoreazaFaraAnulareSiNuOpresteLotul() {
        misiune(10, StatusMisiune.IN_LIVRARE);
        misiune(11, StatusMisiune.ACTIVA);
        when(misiuneService.finalizeaza(10L, "000000"))
                .thenThrow(new CodConfirmareInvalidException("Cod de confirmare greșit. Mai ai 4 încercări."));
        when(misiuneService.porneste(11L)).thenReturn(dto(11));

        List<RezultatActiuneOfflineDto> rezultate = service().sincronizeaza(List.of(
                new ActiuneOfflineRequest("act-bad", TipActiuneOffline.FINALIZARE, 10L, "000000", null),
                new ActiuneOfflineRequest("act-ok", TipActiuneOffline.PORNIRE, 11L, null, null)
        ));

        assertThat(rezultate.get(0).isSucces()).isFalse();
        assertThat(rezultate.get(0).getMesaj()).contains("Cod de confirmare greșit");
        assertThat(rezultate.get(1).isSucces()).isTrue();
        // noRollbackFor: încercarea greșită și evidența ei se salvează împreună (commit, nu rollback).
        assertThat(tranzactii.evenimente).containsExactly("begin", "commit", "begin", "commit");
        assertThat(salvate.get(0).isSucces()).isFalse();
        assertThat(salvate.get(0).getMesaj()).contains("Cod de confirmare greșit");
    }

    @Test
    void pornireaUneiMisiuniDejaInLivrareEsteSuccesFaraSaMaiExecute() {
        misiune(10, StatusMisiune.IN_LIVRARE);

        List<RezultatActiuneOfflineDto> rezultate = service().sincronizeaza(List.of(
                new ActiuneOfflineRequest("act-1", TipActiuneOffline.PORNIRE, 10L, null, null)));

        assertThat(rezultate.get(0).isSucces()).isTrue();
        assertThat(rezultate.get(0).getMesaj()).isEqualTo(SincronizareService.MESAJ_DEJA_IN_STARE);
        assertThat(rezultate.get(0).getMisiune().getStatus()).isEqualTo(StatusMisiune.IN_LIVRARE);
        verify(misiuneService, never()).porneste(any());
    }

    @Test
    void finalizareaUneiMisiuniDejaFinalizateEsteSucces() {
        misiune(10, StatusMisiune.FINALIZATA);

        List<RezultatActiuneOfflineDto> rezultate = service().sincronizeaza(List.of(
                new ActiuneOfflineRequest("act-2", TipActiuneOffline.FINALIZARE, 10L, "123456", null)));

        assertThat(rezultate.get(0).isSucces()).isTrue();
        verify(misiuneService, never()).finalizeaza(any(), any());
    }

    @Test
    void finalizareaUneiMisiuniActiveNuEsteConsiderataDejaFacuta() {
        assertThat(SincronizareService.esteDejaInStareaCeruta(misiune(10, StatusMisiune.ACTIVA),
                TipActiuneOffline.FINALIZARE)).isFalse();
        assertThat(SincronizareService.esteDejaInStareaCeruta(misiune(11, StatusMisiune.FINALIZATA),
                TipActiuneOffline.PORNIRE)).isTrue();
    }

    @Test
    void misiuneInexistentaSauStrainaDaAcelasiMesajSiNuSeMemoreaza() {
        Voluntar altul = voluntar(2, galati());
        Misiune straina = cuId(new Misiune(altul, cerere(20, NivelUrgenta.MEDIU, 1, false, false,
                LocalDateTime.now(CEAS), galati()), adapost(1, 45.43, 28.01, galati())), 20L);
        when(misiuni.findByIdPentruActualizare(20L)).thenReturn(Optional.of(straina));
        when(misiuni.findByIdPentruActualizare(99L)).thenReturn(Optional.empty());

        List<RezultatActiuneOfflineDto> rezultate = service().sincronizeaza(List.of(
                new ActiuneOfflineRequest("a", TipActiuneOffline.PORNIRE, 20L, null, null),
                new ActiuneOfflineRequest("b", TipActiuneOffline.PORNIRE, 99L, null, null)));

        assertThat(rezultate).extracting(RezultatActiuneOfflineDto::getMesaj)
                .containsExactly(SincronizareService.MESAJ_INACCESIBILA, SincronizareService.MESAJ_INACCESIBILA);
        assertThat(rezultate).noneMatch(RezultatActiuneOfflineDto::isSucces);
        verify(actiuniOffline, never()).saveAndFlush(any());
        verify(misiuneService, never()).porneste(any());
    }

    @Test
    void tranzitiaInvalidaAnuleazaTranzactiaSiMemoreazaEseculSeparat() {
        misiune(12, StatusMisiune.ACTIVA);
        when(misiuneService.finalizeaza(12L, "123456"))
                .thenThrow(new TranzitieInvalidaException("Misiunea trebuie pornită înainte de finalizare."));

        List<RezultatActiuneOfflineDto> rezultate = service().sincronizeaza(List.of(
                new ActiuneOfflineRequest("act-3", TipActiuneOffline.FINALIZARE, 12L, "123456", null)));

        assertThat(rezultate.get(0).isSucces()).isFalse();
        assertThat(rezultate.get(0).getMesaj()).contains("trebuie pornită");
        assertThat(tranzactii.evenimente).containsExactly("begin", "rollback", "begin", "commit");
        assertThat(salvate).hasSize(2); // inserarea anulată + evidența eșecului
        assertThat(salvate.get(1).isSucces()).isFalse();
    }

    @Test
    void codulCuFormatGresitEsteRespinsFaraApelLaMisiuneService() {
        misiune(10, StatusMisiune.IN_LIVRARE);

        List<RezultatActiuneOfflineDto> rezultate = service().sincronizeaza(List.of(
                new ActiuneOfflineRequest("act-x", TipActiuneOffline.FINALIZARE, 10L, "12ab", null)));

        assertThat(rezultate.get(0).isSucces()).isFalse();
        assertThat(rezultate.get(0).getMesaj()).isEqualTo(SincronizareService.MESAJ_COD_INVALID);
        verify(misiuneService, never()).finalizeaza(any(), any());
    }

    @Test
    void retrimitereaSimultanaPrinsaDeCheiaUnicaIntoarceRezultatulSalvat() {
        misiune(10, StatusMisiune.ACTIVA);
        ActiuneOffline castigatoare = new ActiuneOffline("act-1", v, 10L, TipActiuneOffline.PORNIRE,
                true, "Acțiune sincronizată.", null, LocalDateTime.now(CEAS));
        when(actiuniOffline.findByVoluntarIdAndCodActiune(1L, "act-1"))
                .thenReturn(Optional.empty(), Optional.of(castigatoare));
        doThrow(new DataIntegrityViolationException("uk_actiune_offline")).when(actiuniOffline).saveAndFlush(any());

        List<RezultatActiuneOfflineDto> rezultate = service().sincronizeaza(List.of(
                new ActiuneOfflineRequest("act-1", TipActiuneOffline.PORNIRE, 10L, null, null)));

        assertThat(rezultate.get(0).isSucces()).isTrue();
        assertThat(rezultate.get(0).isDuplicat()).isTrue();
        verify(misiuneService, never()).porneste(any());
        verify(actiuniOffline, times(2)).findByVoluntarIdAndCodActiune(1L, "act-1");
    }

    @Test
    void conflictulDeBlocareNuSeMemoreazaCaClientulSaReincerce() {
        when(misiuni.findByIdPentruActualizare(10L)).thenThrow(new CannotAcquireLockException("lock timeout"));

        List<RezultatActiuneOfflineDto> rezultate = service().sincronizeaza(List.of(
                new ActiuneOfflineRequest("act-1", TipActiuneOffline.PORNIRE, 10L, null, null)));

        assertThat(rezultate.get(0).isSucces()).isFalse();
        assertThat(rezultate.get(0).isDuplicat()).isFalse();
        assertThat(rezultate.get(0).getMesaj()).isEqualTo(SincronizareService.MESAJ_CONFLICT);
        verify(actiuniOffline, never()).saveAndFlush(any());
        assertThat(tranzactii.evenimente).containsExactly("begin", "rollback");
    }
}
