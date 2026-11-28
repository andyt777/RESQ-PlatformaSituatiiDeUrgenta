package ro.upb.resq.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import ro.upb.resq.exception.StocInsuficientException;
import ro.upb.resq.exception.TranzitieInvalidaException;
import ro.upb.resq.exception.VoluntarIndisponibilException;
import ro.upb.resq.model.dto.PropunereAlocareDto;
import ro.upb.resq.model.entity.Adapost;
import ro.upb.resq.model.entity.Aliment;
import ro.upb.resq.model.entity.Apa;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.Judet;
import ro.upb.resq.model.entity.Misiune;
import ro.upb.resq.model.entity.Resursa;
import ro.upb.resq.model.entity.Stoc;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.entity.Voluntar;
import ro.upb.resq.model.enums.Abilitate;
import ro.upb.resq.model.enums.NivelUrgenta;
import ro.upb.resq.model.enums.Rol;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.model.enums.TipActiune;
import ro.upb.resq.model.enums.TipMiscare;
import ro.upb.resq.repository.AdapostRepository;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.MisiuneRepository;
import ro.upb.resq.repository.StocRepository;
import ro.upb.resq.repository.VoluntarRepository;
import ro.upb.resq.security.UtilizatorCurent;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static ro.upb.resq.Fixturi.adapost;
import static ro.upb.resq.Fixturi.cerere;
import static ro.upb.resq.Fixturi.galati;
import static ro.upb.resq.Fixturi.resursa;
import static ro.upb.resq.Fixturi.voluntar;

@ExtendWith(MockitoExtension.class)
class AlocareServiceTest {

    @Mock private CerereAjutorRepository cereri;
    @Mock private AdapostRepository adaposturi;
    @Mock private StocRepository stocuri;
    @Mock private VoluntarRepository voluntari;
    @Mock private MisiuneRepository misiuni;
    @Mock private StocService stocService;
    @Mock private AuditService audit;
    @Mock private UtilizatorCurent utilizatorCurent;
    @InjectMocks private AlocareService alocare;

    private final Judet gl = galati();
    private final Resursa apa = resursa(new Apa("Apă", "litri"), 1L);
    // Cererea e în centrul Galațiului; adăposturile sunt la distanțe diferite.
    private final Adapost aproapeDarGol = adapost(1, 45.431, 28.031, gl);
    private final Adapost mediu = adapost(2, 45.45, 28.05, gl);
    private final Adapost departe = adapost(3, 45.85, 27.43, gl);
    private CerereAjutor cerere;

    @BeforeEach
    void setUp() {
        cerere = cerere(50, NivelUrgenta.RIDICAT, 3, false, false, LocalDateTime.now(), gl);
        cerere.adaugaResursaCeruta(apa, 10);
        lenient().when(cereri.findById(50L)).thenReturn(Optional.of(cerere));
        lenient().when(adaposturi.findByJudetId(gl.getId())).thenReturn(List.of(aproapeDarGol, mediu, departe));
        lenient().when(stocuri.findDinJudet(gl.getId())).thenReturn(List.of(
                new Stoc(aproapeDarGol, apa, 5), new Stoc(mediu, apa, 50), new Stoc(departe, apa, 500)));
    }

    // ---------------------------------------------------------------- propunere

    @Test
    void propuneCelMaiApropiatAdapostCuStocSuficient() {
        when(voluntari.findByJudetIdAndDisponibilTrue(gl.getId())).thenReturn(List.of(voluntar(7, gl)));

        PropunereAlocareDto propunere = alocare.propune(50L);

        assertThat(propunere.getAdapostId()).isEqualTo(2L); // cel mai apropiat (1) are doar 5 litri
        assertThat(propunere.getDistantaKm()).isGreaterThan(0).isLessThan(5);
        assertThat(propunere.getVoluntarId()).isEqualTo(7L);
    }

    @Test
    void judetulFaraAdaposturiDaStocInsuficientCuMesajSeparat() {
        when(adaposturi.findByJudetId(gl.getId())).thenReturn(List.of());

        assertThatThrownBy(() -> alocare.propune(50L))
                .isInstanceOf(StocInsuficientException.class)
                .hasMessageContaining("nu are niciun adăpost");
    }

    @Test
    void niciunAdapostCuStocSuficientDaStocInsuficient() {
        cerere = cerere(51, NivelUrgenta.RIDICAT, 3, false, false, LocalDateTime.now(), gl);
        cerere.adaugaResursaCeruta(apa, 1000);
        when(cereri.findById(51L)).thenReturn(Optional.of(cerere));

        assertThatThrownBy(() -> alocare.propune(51L))
                .isInstanceOf(StocInsuficientException.class)
                .hasMessageContaining("stoc suficient");
    }

    @Test
    void resursaExpirataNuSeAloca() {
        Resursa painExpirata = resursa(new Aliment("Pâine", "buc", LocalDate.now().minusDays(1)), 2L);
        cerere = cerere(52, NivelUrgenta.MEDIU, 1, false, false, LocalDateTime.now(), gl);
        cerere.adaugaResursaCeruta(painExpirata, 1);
        when(cereri.findById(52L)).thenReturn(Optional.of(cerere));

        assertThatThrownBy(() -> alocare.propune(52L))
                .isInstanceOf(StocInsuficientException.class)
                .hasMessageContaining("expirat");
    }

    @Test
    void cuRanitiVoluntarulTrebuieSaAibaPrimAjutor() {
        cerere.setAreRaniti(true);
        Voluntar sofer = voluntar(7, gl, Abilitate.SOFER);
        Voluntar medic = voluntar(8, gl, Abilitate.PRIM_AJUTOR);
        when(voluntari.findByJudetIdAndDisponibilTrue(gl.getId())).thenReturn(List.of(sofer, medic));

        assertThat(alocare.propune(50L).getVoluntarId()).isEqualTo(8L);
    }

    @Test
    void faraVoluntarCuPrimAjutorDaVoluntarIndisponibil() {
        cerere.setAreRaniti(true);
        when(voluntari.findByJudetIdAndDisponibilTrue(gl.getId())).thenReturn(List.of(voluntar(7, gl, Abilitate.SOFER)));

        assertThatThrownBy(() -> alocare.propune(50L))
                .isInstanceOf(VoluntarIndisponibilException.class)
                .hasMessageContaining("prim ajutor");
    }

    @Test
    void faraVoluntariDisponibiliDaVoluntarIndisponibil() {
        when(voluntari.findByJudetIdAndDisponibilTrue(gl.getId())).thenReturn(List.of());

        assertThatThrownBy(() -> alocare.propune(50L)).isInstanceOf(VoluntarIndisponibilException.class);
    }

    @Test
    void seAlegeVoluntarulCuCeleMaiPutineMisiuniActive() {
        Voluntar ocupat = voluntar(7, gl);
        Voluntar liber = voluntar(8, gl);
        List<Misiune> misiuniActive = new ArrayList<>(List.of(new Misiune(ocupat, cerere, mediu)));
        ReflectionTestUtils.setField(ocupat, "misiuni", misiuniActive);
        when(voluntari.findByJudetIdAndDisponibilTrue(gl.getId())).thenReturn(List.of(ocupat, liber));

        assertThat(alocare.propune(50L).getVoluntarId()).isEqualTo(8L);
    }

    @Test
    void doarCererileNoiPotFiAlocate() {
        cerere.setStatus(StatusCerere.ALOCATA);

        assertThatThrownBy(() -> alocare.propune(50L)).isInstanceOf(TranzitieInvalidaException.class);
    }

    // ---------------------------------------------------------------- confirmare

    private Stoc pregatesteConfirmarea(Voluntar voluntar) {
        Stoc stoc = new Stoc(mediu, apa, 50);
        when(cereri.findByIdPentruActualizare(50L)).thenReturn(Optional.of(cerere));
        when(adaposturi.findById(2L)).thenReturn(Optional.of(mediu));
        when(voluntari.findByIdPentruActualizare(voluntar.getId())).thenReturn(Optional.of(voluntar));
        lenient().when(stocuri.findPentruActualizare(eq(2L), any())).thenReturn(List.of(stoc));
        lenient().when(utilizatorCurent.obtine()).thenReturn(new Utilizator("Ioana", "c@resq.ro", "h", Rol.COORDONATOR));
        lenient().when(misiuni.save(any(Misiune.class))).thenAnswer(inv -> inv.getArgument(0));
        return stoc;
    }

    @Test
    void confirmareaPropuneriiCreeazaMisiuneaSiScadeStocul() {
        Voluntar voluntar = voluntar(7, gl);
        when(voluntari.findByJudetIdAndDisponibilTrue(gl.getId())).thenReturn(List.of(voluntar));
        Stoc stoc = pregatesteConfirmarea(voluntar);

        alocare.confirma(50L, 2L, 7L);

        verify(stocService).aplica(eq(stoc), eq(TipMiscare.IESIRE), eq(10), any());
        verify(misiuni).save(any(Misiune.class));
        assertThat(cerere.getStatus()).isEqualTo(StatusCerere.ALOCATA);
        assertThat(voluntar.isDisponibil()).isFalse();
        verify(audit).inregistreaza(eq(TipActiune.CONFIRMARE_ALOCARE), eq("CerereAjutor"), eq(50L), anyMap());
    }

    @Test
    void altVoluntarDecatCelPropusSeInregistreazaCaModificare() {
        Voluntar propus = voluntar(7, gl);
        Voluntar ales = voluntar(8, gl);
        when(voluntari.findByJudetIdAndDisponibilTrue(gl.getId())).thenReturn(List.of(propus, ales));
        pregatesteConfirmarea(ales);

        alocare.confirma(50L, 2L, 8L);

        verify(audit).inregistreaza(eq(TipActiune.MODIFICARE_ALOCARE), eq("CerereAjutor"), eq(50L), anyMap());
    }

    @Test
    void voluntarulIndisponibilEsteRespinsLaConfirmareFaraModificari() {
        Voluntar indisponibil = voluntar(8, gl);
        indisponibil.setDisponibil(false);
        when(voluntari.findByJudetIdAndDisponibilTrue(gl.getId())).thenReturn(List.of());
        pregatesteConfirmarea(indisponibil);

        assertThatThrownBy(() -> alocare.confirma(50L, 2L, 8L)).isInstanceOf(VoluntarIndisponibilException.class);
        verify(misiuni, never()).save(any());
        assertThat(cerere.getStatus()).isEqualTo(StatusCerere.NOUA);
    }

    @Test
    void adapostulDinAltJudetEsteRespins() {
        Adapost dinCluj = adapost(9, 46.77, 23.59, ro.upb.resq.Fixturi.cuId(new Judet("CJ", "Cluj"), 14L));
        when(cereri.findByIdPentruActualizare(50L)).thenReturn(Optional.of(cerere));
        when(adaposturi.findById(9L)).thenReturn(Optional.of(dinCluj));

        assertThatThrownBy(() -> alocare.confirma(50L, 9L, 7L))
                .isInstanceOf(StocInsuficientException.class)
                .hasMessageContaining("județul cererii");
    }

    @Test
    void stoculInsuficientLaConfirmareNuCreeazaMisiunea() {
        Voluntar voluntar = voluntar(7, gl);
        when(voluntari.findByJudetIdAndDisponibilTrue(gl.getId())).thenReturn(List.of(voluntar));
        Stoc stoc = pregatesteConfirmarea(voluntar);
        doThrow(new StocInsuficientException("Apă", 5, 10)).when(stocService)
                .aplica(eq(stoc), eq(TipMiscare.IESIRE), eq(10), any());

        assertThatThrownBy(() -> alocare.confirma(50L, 2L, 7L)).isInstanceOf(StocInsuficientException.class);
        verify(misiuni, never()).save(any());
        assertThat(voluntar.isDisponibil()).isTrue();
    }
}
