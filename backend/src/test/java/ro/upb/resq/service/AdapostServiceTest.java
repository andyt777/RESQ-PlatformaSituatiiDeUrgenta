package ro.upb.resq.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ro.upb.resq.exception.AdapostPlinException;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.model.dto.AdapostDto;
import ro.upb.resq.model.dto.AdapostRequest;
import ro.upb.resq.model.entity.Adapost;
import ro.upb.resq.model.entity.Apa;
import ro.upb.resq.model.entity.ArticolIgiena;
import ro.upb.resq.model.entity.Judet;
import ro.upb.resq.model.entity.Stoc;
import ro.upb.resq.repository.AdapostRepository;
import ro.upb.resq.repository.JudetRepository;
import ro.upb.resq.repository.ResursaRepository;
import ro.upb.resq.repository.StocRepository;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdapostServiceTest {

    @Mock private AdapostRepository adaposturi;
    @Mock private JudetRepository judete;
    @Mock private StocRepository stocuri;
    @Mock private ResursaRepository resurse;
    @Mock private AuditService audit;
    @Mock private PrognozaStocService prognozaStoc;
    @InjectMocks private AdapostService adapostService;

    private final Judet galati = new Judet("GL", "Galați");

    private AdapostRequest cerere(int capacitate, int ocupare) {
        return new AdapostRequest(" Sala Dunărea ", "Str. Brăilei 1", 45.43, 28.0, capacitate, ocupare, "gl");
    }

    @Test
    void creeazaAdapostulCuStocuriGoalePentruFiecareResursa() {
        when(judete.findByCod("GL")).thenReturn(Optional.of(galati));
        when(adaposturi.save(any(Adapost.class))).thenAnswer(inv -> inv.getArgument(0));
        when(resurse.findAll()).thenReturn(List.of(new Apa("Apă", "litri"), new ArticolIgiena("Pătură", "buc")));

        AdapostDto dto = adapostService.creeaza(cerere(100, 20));

        assertThat(dto.getNume()).isEqualTo("Sala Dunărea");
        assertThat(dto.getJudetCod()).isEqualTo("GL");
        assertThat(dto.getGradOcupare()).isEqualTo(0.2);
        verify(stocuri, times(2)).save(any(Stoc.class));
    }

    @Test
    void ocupareaPesteCapacitateAruncaAdapostPlin() {
        assertThatThrownBy(() -> adapostService.creeaza(cerere(50, 51)))
                .isInstanceOf(AdapostPlinException.class);
        verify(adaposturi, never()).save(any());
    }

    @Test
    void judetulInexistentDa404() {
        when(judete.findByCod("GL")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> adapostService.creeaza(cerere(50, 0)))
                .isInstanceOf(ResursaInexistentaException.class)
                .hasMessageContaining("Județ");
    }

    @Test
    void editareaActualizeazaCampurile() {
        Adapost existent = new Adapost("Vechi", "Adresă veche", 45.0, 28.0, 10, galati);
        when(adaposturi.findById(7L)).thenReturn(Optional.of(existent));
        when(judete.findByCod("GL")).thenReturn(Optional.of(galati));

        AdapostDto dto = adapostService.editeaza(7L, cerere(200, 150));

        assertThat(existent.getCapacitate()).isEqualTo(200);
        assertThat(existent.getOcupare()).isEqualTo(150);
        assertThat(dto.getNume()).isEqualTo("Sala Dunărea");
    }

    @Test
    void editareaPesteCapacitateAruncaAdapostPlin() {
        assertThatThrownBy(() -> adapostService.editeaza(7L, cerere(10, 11)))
                .isInstanceOf(AdapostPlinException.class);
    }

    @Test
    void editareaUnuiAdapostInexistentDa404() {
        when(adaposturi.findById(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> adapostService.editeaza(7L, cerere(10, 0)))
                .isInstanceOf(ResursaInexistentaException.class);
    }
}
