package ro.upb.resq.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.exception.StocInsuficientException;
import ro.upb.resq.model.dto.MiscareStocDto;
import ro.upb.resq.model.dto.MiscareStocRequest;
import ro.upb.resq.model.entity.Adapost;
import ro.upb.resq.model.entity.Aliment;
import ro.upb.resq.model.entity.Apa;
import ro.upb.resq.model.entity.Judet;
import ro.upb.resq.model.entity.MiscareStoc;
import ro.upb.resq.model.entity.Resursa;
import ro.upb.resq.model.entity.Stoc;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.enums.Rol;
import ro.upb.resq.model.enums.TipMiscare;
import ro.upb.resq.repository.MiscareStocRepository;
import ro.upb.resq.repository.StocRepository;
import ro.upb.resq.security.UtilizatorCurent;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StocServiceTest {

    @Mock private StocRepository stocuri;
    @Mock private MiscareStocRepository miscari;
    @Mock private UtilizatorCurent utilizatorCurent;
    @Mock private AuditService audit;
    @Mock private AlertaService alerte;
    @InjectMocks private StocService stocService;

    private final Utilizator coordonator = new Utilizator("Ioana", "c@resq.ro", "hash", Rol.COORDONATOR);
    private final Adapost adapost = new Adapost("Sala", "Str. 1", 45.4, 28.0, 100, new Judet("GL", "Galați"));

    @BeforeEach
    void setUp() {
        // save() întoarce chiar obiectul primit, ca în JPA. Lenient: testele de eroare nu ajung la save.
        lenient().when(miscari.save(any(MiscareStoc.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private Stoc stoc(Resursa resursa, int cantitate) {
        Stoc stoc = new Stoc(adapost, resursa, cantitate);
        when(stocuri.findByIdPentruActualizare(1L)).thenReturn(Optional.of(stoc));
        when(utilizatorCurent.obtine()).thenReturn(coordonator);
        return stoc;
    }

    @Test
    void intrareaCresteStoculSiInregistreazaMiscarea() {
        Stoc stoc = stoc(new Apa("Apă", "litri"), 100);

        MiscareStocDto rezultat = stocService.inregistreazaMiscare(1L, new MiscareStocRequest(TipMiscare.INTRARE, 50));

        assertThat(stoc.getCantitate()).isEqualTo(150);
        assertThat(rezultat.getTip()).isEqualTo(TipMiscare.INTRARE);
        assertThat(rezultat.getCantitate()).isEqualTo(50);
        assertThat(rezultat.getResponsabil()).isEqualTo("Ioana");
    }

    @Test
    void iesireaScadeStoculIndiferentDeTipulResursei() {
        Stoc stoc = stoc(new Aliment("Conserve", "buc", LocalDate.now().plusYears(1)), 80);

        stocService.inregistreazaMiscare(1L, new MiscareStocRequest(TipMiscare.IESIRE, 30));

        assertThat(stoc.getCantitate()).isEqualTo(50);
    }

    @Test
    void iesireaExactCatStoculIlAduceLaZero() {
        Stoc stoc = stoc(new Apa("Apă", "litri"), 40);

        stocService.inregistreazaMiscare(1L, new MiscareStocRequest(TipMiscare.IESIRE, 40));

        assertThat(stoc.getCantitate()).isZero();
    }

    @Test
    void iesireaMaiMareDecatStoculAruncaExceptieSiNuModificaNimic() {
        Stoc stoc = stoc(new Apa("Apă", "litri"), 10);

        assertThatThrownBy(() -> stocService.inregistreazaMiscare(1L, new MiscareStocRequest(TipMiscare.IESIRE, 11)))
                .isInstanceOf(StocInsuficientException.class)
                .hasMessageContaining("disponibil 10, cerut 11");
        assertThat(stoc.getCantitate()).isEqualTo(10);
        verify(miscari, never()).save(any());
    }

    @Test
    void intrareaCareDepasesteLimitaIntNuDevineNegativa() {
        Stoc stoc = stoc(new Apa("Apă", "litri"), Integer.MAX_VALUE - 5);

        assertThatThrownBy(() -> stocService.inregistreazaMiscare(1L, new MiscareStocRequest(TipMiscare.INTRARE, 10)))
                .isInstanceOf(StocInsuficientException.class)
                .hasMessageContaining("limita maximă");
        assertThat(stoc.getCantitate()).isEqualTo(Integer.MAX_VALUE - 5);
    }

    @Test
    void stoculInexistentDa404() {
        when(stocuri.findByIdPentruActualizare(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> stocService.inregistreazaMiscare(99L, new MiscareStocRequest(TipMiscare.INTRARE, 1)))
                .isInstanceOf(ResursaInexistentaException.class);
    }

    @Test
    void istoriculUnuiStocInexistentDa404() {
        when(stocuri.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> stocService.istoric(99L)).isInstanceOf(ResursaInexistentaException.class);
    }
}
