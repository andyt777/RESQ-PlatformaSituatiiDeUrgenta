package ro.upb.resq.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ro.upb.resq.exception.TranzitieInvalidaException;
import ro.upb.resq.model.entity.Voluntar;
import ro.upb.resq.repository.MisiuneRepository;
import ro.upb.resq.repository.VoluntarRepository;
import ro.upb.resq.security.UtilizatorCurent;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;
import static ro.upb.resq.Fixturi.galati;
import static ro.upb.resq.Fixturi.voluntar;

@ExtendWith(MockitoExtension.class)
class VoluntarServiceTest {

    @Mock private VoluntarRepository voluntari;
    @Mock private MisiuneRepository misiuni;
    @Mock private UtilizatorCurent utilizatorCurent;
    @InjectMocks private VoluntarService service;

    private final Voluntar voluntar = voluntar(7, galati());

    @BeforeEach
    void setUp() {
        voluntar.setDisponibil(false);
        when(utilizatorCurent.id()).thenReturn(107L);
        when(voluntari.findByUtilizatorIdPentruActualizare(107L)).thenReturn(Optional.of(voluntar));
    }

    @Test
    void voluntarulFaraMisiuniInCursDevineDisponibil() {
        assertThat(service.schimbaDisponibilitatea(true).getDisponibil()).isTrue();
    }

    @Test
    void cuOMisiuneInCursNuSePoateDeclaraDisponibil() {
        when(misiuni.countByVoluntarIdAndStatusIn(7L, MisiuneService.IN_CURS)).thenReturn(1L);

        assertThatThrownBy(() -> service.schimbaDisponibilitatea(true)).isInstanceOf(TranzitieInvalidaException.class);
        assertThat(voluntar.isDisponibil()).isFalse();
    }

    @Test
    void sePoateDeclaraIndisponibilOricand() {
        voluntar.setDisponibil(true);

        assertThat(service.schimbaDisponibilitatea(false).getDisponibil()).isFalse();
    }
}
