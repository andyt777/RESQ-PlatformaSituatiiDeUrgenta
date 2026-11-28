package ro.upb.resq.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ro.upb.resq.model.entity.JurnalAudit;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.enums.Rol;
import ro.upb.resq.model.enums.TipActiune;
import ro.upb.resq.repository.JurnalAuditRepository;
import ro.upb.resq.security.UtilizatorCurent;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuditServiceTest {

    @Mock private JurnalAuditRepository jurnal;
    @Mock private UtilizatorCurent utilizatorCurent;

    private AuditService service() {
        when(jurnal.save(any(JurnalAudit.class))).thenAnswer(inv -> inv.getArgument(0));
        return new AuditService(jurnal, utilizatorCurent, new ObjectMapper());
    }

    @Test
    void intrareaAreUtilizatorulDinContextSiDetaliiJson() {
        Utilizator coordonator = new Utilizator("Ioana", "c@resq.ro", "hash", Rol.COORDONATOR);
        when(utilizatorCurent.obtineOptional()).thenReturn(Optional.of(coordonator));

        JurnalAudit intrare = service().inregistreaza(TipActiune.MISCARE_STOC, "Stoc", 7L,
                AuditService.detalii("inainte", 10, "dupa", 4));

        assertThat(intrare.getActiune()).isEqualTo(TipActiune.MISCARE_STOC);
        assertThat(intrare.getEntitate()).isEqualTo("Stoc");
        assertThat(intrare.getEntitateId()).isEqualTo(7L);
        assertThat(intrare.getUtilizator()).isSameAs(coordonator);
        assertThat(intrare.getDetalii()).isEqualTo("{\"inainte\":10,\"dupa\":4}");
        assertThat(intrare.getData()).isNotNull();
    }

    @Test
    void actiunileDeSistemNuAuUtilizator() {
        when(utilizatorCurent.obtineOptional()).thenReturn(Optional.empty());

        JurnalAudit intrare = service().inregistreaza(TipActiune.MISCARE_STOC, "Stoc", 1L, Map.of());

        assertThat(intrare.getUtilizator()).isNull();
    }

    @Test
    void detaliilePreaLungiSuntMarcateCaTrunchiate() {
        when(utilizatorCurent.obtineOptional()).thenReturn(Optional.empty());

        JurnalAudit intrare = service().inregistreaza(TipActiune.MISCARE_STOC, "Stoc", 1L,
                Map.of("text", "x".repeat(AuditService.LUNGIME_MAXIMA_DETALII)));

        assertThat(intrare.getDetalii()).isEqualTo("{\"trunchiat\":true}");
    }

    @Test
    void detaliileAcceptaValoriNullSiPastreazaOrdinea() {
        Map<String, Object> detalii = AuditService.detalii("b", null, "a", 1);

        assertThat(detalii.keySet()).containsExactly("b", "a");
        assertThat(detalii.get("b")).isNull();
        assertThat(detalii.get("a")).isEqualTo(1);
        assertThatThrownBy(() -> AuditService.detalii("singur")).isInstanceOf(IllegalArgumentException.class);
    }
}
