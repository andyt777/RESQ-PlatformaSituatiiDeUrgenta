package ro.upb.resq.service;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.transaction.PlatformTransactionManager;
import ro.upb.resq.ml.GrupDuplicatMlDto;
import ro.upb.resq.ml.MlClient;
import ro.upb.resq.model.dto.DuplicatRequest;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.DuplicatRespins;
import ro.upb.resq.model.entity.GrupDuplicat;
import ro.upb.resq.model.enums.NivelUrgenta;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.DuplicatRespinsRepository;
import ro.upb.resq.repository.GrupDuplicatRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static ro.upb.resq.Fixturi.cerere;
import static ro.upb.resq.Fixturi.cuId;
import static ro.upb.resq.Fixturi.galati;

/** Detectarea duplicatelor: limita trimisă la ML și respingerile definitive (SPEC 8.5). */
@ExtendWith(MockitoExtension.class)
class DuplicatServiceTest {

    private static final Clock CEAS = Clock.fixed(Instant.parse("2026-12-08T12:00:00Z"), ZoneOffset.UTC);

    @Mock private GrupDuplicatRepository grupuri;
    @Mock private CerereAjutorRepository cereri;
    @Mock private DuplicatRespinsRepository respinse;
    @Mock private MlClient mlClient;
    @Mock private EntityManager entityManager;
    @Mock private AuditService audit;
    @Mock private PlatformTransactionManager transactionManager;

    private DuplicatService service() {
        return new DuplicatService(grupuri, cereri, respinse, mlClient, entityManager,
                new PrioritateService(cereri, CEAS), audit, transactionManager, CEAS);
    }

    private CerereAjutor noua(long id) {
        return cerere(id, NivelUrgenta.MEDIU, 1, false, false, LocalDateTime.now(CEAS).minusMinutes(id), galati());
    }

    @SuppressWarnings("unchecked")
    private void cereriRecente(List<CerereAjutor> lista) {
        when(cereri.findAll(any(Specification.class), any(Pageable.class))).thenReturn(new PageImpl<>(lista));
    }

    @Test
    void laMlSeTrimitCelMultCeleMaiRecente200DeCereri() {
        cereriRecente(List.of(noua(1), noua(2)));

        service().detecteazaPentruJudet(19L);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Specification<CerereAjutor>> spec = ArgumentCaptor.forClass(Specification.class);
        ArgumentCaptor<Pageable> pagina = ArgumentCaptor.forClass(Pageable.class);
        verify(cereri).findAll(spec.capture(), pagina.capture());
        assertThat(pagina.getValue().getPageSize()).isEqualTo(DuplicatService.MAX_CERERI_DETECTIE).isEqualTo(200);
        assertThat(pagina.getValue().getSort().getOrderFor("dataCreare")).isNotNull()
                .satisfies(o -> assertThat(o.isDescending()).isTrue());
        verify(mlClient).detecteazaDuplicate(any());
    }

    @Test
    void oSinguraCerereRecentaNuAjungeLaMl() {
        cereriRecente(List.of(noua(1)));

        service().detecteazaPentruJudet(19L);

        verify(mlClient, never()).detecteazaDuplicate(any());
    }

    @Test
    void unGrupCuToatePerechileRespinseNuSeMaiPropune() {
        CerereAjutor c1 = noua(1);
        CerereAjutor c2 = noua(2);
        cereriRecente(List.of(c1, c2));
        when(mlClient.detecteazaDuplicate(any())).thenReturn(List.of(new GrupDuplicatMlDto(List.of(1L, 2L), 0.9)));
        when(cereri.findAllById(any())).thenReturn(List.of(c1, c2));
        when(respinse.findIntre(any())).thenReturn(List.of(new DuplicatRespins(2L, 1L, LocalDateTime.now(CEAS))));

        service().detecteazaPentruJudet(19L);

        verify(grupuri, never()).save(any());
        assertThat(c1.getGrupDuplicat()).isNull();
        assertThat(c2.getGrupDuplicat()).isNull();
    }

    @Test
    void dintrUnGrupMixtDisparDoarPerechileRespinse() {
        CerereAjutor c1 = noua(1);
        CerereAjutor c2 = noua(2);
        CerereAjutor c3 = noua(3);
        cereriRecente(List.of(c1, c2, c3));
        when(mlClient.detecteazaDuplicate(any())).thenReturn(List.of(new GrupDuplicatMlDto(List.of(1L, 2L, 3L), 0.8)));
        when(cereri.findAllById(any())).thenReturn(List.of(c1, c2, c3));
        when(respinse.findIntre(any())).thenReturn(List.of(new DuplicatRespins(1L, 2L, LocalDateTime.now(CEAS))));

        service().detecteazaPentruJudet(19L);

        ArgumentCaptor<GrupDuplicat> salvat = ArgumentCaptor.forClass(GrupDuplicat.class);
        verify(grupuri).save(salvat.capture());
        assertThat(salvat.getValue().getCereri()).extracting(CerereAjutor::getId).containsExactly(1L, 3L);
        assertThat(c2.getGrupDuplicat()).isNull();
    }

    @Test
    void respingereaSalveazaToatePerechileOrdonate() {
        CerereAjutor c1 = noua(5);
        CerereAjutor c2 = noua(9);
        CerereAjutor c3 = noua(7);
        GrupDuplicat grup = cuId(new GrupDuplicat(), 40L);
        grup.adaugaCerere(c1);
        grup.adaugaCerere(c2);
        grup.adaugaCerere(c3);
        when(grupuri.findById(40L)).thenReturn(Optional.of(grup));
        // Perechea (5, 7) era deja respinsă dintr-o grupare anterioară: nu se dublează.
        when(respinse.findIntre(any())).thenReturn(List.of(new DuplicatRespins(7L, 5L, LocalDateTime.now(CEAS))));

        service().rezolva(40L, new DuplicatRequest(null, true));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<DuplicatRespins>> salvate = ArgumentCaptor.forClass(List.class);
        verify(respinse).saveAll(salvate.capture());
        assertThat(salvate.getValue())
                .extracting(r -> r.getCerereAId() + "-" + r.getCerereBId())
                .containsExactlyInAnyOrder("5-9", "7-9");
        verify(grupuri).delete(grup);
        assertThat(c1.getGrupDuplicat()).isNull();
        verify(audit).inregistreaza(eq(ro.upb.resq.model.enums.TipActiune.UNIRE_DUPLICATE), eq("GrupDuplicat"),
                eq(40L), anyMap());
    }

    @Test
    void perecheaRespinsaEsteOrdonataIndiferentDeOrdine() {
        DuplicatRespins r = new DuplicatRespins(9L, 3L, LocalDateTime.now(CEAS));

        assertThat(r.getCerereAId()).isEqualTo(3L);
        assertThat(r.getCerereBId()).isEqualTo(9L);
        assertThat(r.cheie()).isEqualTo(DuplicatRespins.cheie(3L, 9L)).isEqualTo(DuplicatRespins.cheie(9L, 3L));
    }
}
