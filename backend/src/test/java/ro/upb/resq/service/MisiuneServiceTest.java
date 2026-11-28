package ro.upb.resq.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import ro.upb.resq.exception.CodConfirmareInvalidException;
import ro.upb.resq.exception.TranzitieInvalidaException;
import ro.upb.resq.model.dto.MisiuneDto;
import ro.upb.resq.model.entity.Adapost;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.Judet;
import ro.upb.resq.model.entity.Misiune;
import ro.upb.resq.model.entity.Voluntar;
import ro.upb.resq.model.enums.NivelUrgenta;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.model.enums.StatusMisiune;
import ro.upb.resq.model.enums.TipActiune;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.MisiuneRepository;
import ro.upb.resq.repository.VoluntarRepository;
import ro.upb.resq.security.UtilizatorCurent;

import java.time.Clock;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static ro.upb.resq.Fixturi.adapost;
import static ro.upb.resq.Fixturi.cuId;
import static ro.upb.resq.Fixturi.galati;
import static ro.upb.resq.Fixturi.voluntar;

/** Confirmarea livrării cu cod (SPEC 6.13): corect, greșit, blocare după 5 încercări. */
@ExtendWith(MockitoExtension.class)
class MisiuneServiceTest {

    private static final String COD_CORECT = "123456";

    @Mock private MisiuneRepository misiuni;
    @Mock private VoluntarRepository voluntari;
    @Mock private CerereAjutorRepository cereri;
    @Mock private UtilizatorCurent utilizatorCurent;
    @Mock private AlertaService alerte;
    @Mock private AuditService audit;

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private MisiuneService service;
    private Misiune misiune;
    private Voluntar voluntar;
    private CerereAjutor cerere;

    @BeforeEach
    void setUp() {
        service = new MisiuneService(misiuni, cereri, voluntari, utilizatorCurent, encoder, alerte, audit,
                Clock.systemDefaultZone());
        Judet gl = galati();
        Adapost adapost = adapost(2, 45.45, 28.05, gl);
        voluntar = voluntar(7, gl);
        voluntar.setDisponibil(false);
        cerere = cuId(new CerereAjutor("RQ-7K3P9", encoder.encode(COD_CORECT), "descriere", "adresă",
                45.43, 28.03, NivelUrgenta.RIDICAT, gl), 50L);
        cerere.setStatus(StatusCerere.IN_LIVRARE);
        misiune = cuId(new Misiune(voluntar, cerere, adapost), 9L);
        misiune.setStatus(StatusMisiune.IN_LIVRARE);
        lenient().when(misiuni.findByIdPentruActualizare(9L)).thenReturn(Optional.of(misiune));
        lenient().when(cereri.findByIdPentruActualizare(50L)).thenReturn(Optional.of(cerere));
        lenient().when(voluntari.findByIdPentruActualizare(7L)).thenReturn(Optional.of(voluntar));
        // Voluntarul logat este proprietarul misiunii (utilizatorul lui are id 107).
        lenient().when(utilizatorCurent.id()).thenReturn(voluntar.getUtilizator().getId());
    }

    @Test
    void codulCorectFinalizeazaMisiuneaSiCererea() {
        MisiuneDto dto = service.finalizeaza(9L, COD_CORECT);

        assertThat(dto.getStatus()).isEqualTo(StatusMisiune.FINALIZATA);
        assertThat(misiune.getDataFinalizare()).isNotNull();
        assertThat(cerere.getStatus()).isEqualTo(StatusCerere.REZOLVATA);
        assertThat(cerere.getDataRezolvare()).isNotNull();
        assertThat(voluntar.isDisponibil()).isTrue();
        verify(audit).inregistreaza(eq(TipActiune.FINALIZARE_MISIUNE), eq("Misiune"), eq(9L), anyMap());
    }

    @Test
    void codulGresitCresteIncercarileSiNuFinalizeaza() {
        assertThatThrownBy(() -> service.finalizeaza(9L, "000000"))
                .isInstanceOf(CodConfirmareInvalidException.class)
                .hasMessageContaining("Mai ai 4 încercări");

        assertThat(cerere.getIncercariConfirmare()).isEqualTo(1);
        assertThat(misiune.getStatus()).isEqualTo(StatusMisiune.IN_LIVRARE);
        assertThat(misiune.isBlocata()).isFalse();
        verify(audit, never()).inregistreaza(eq(TipActiune.FINALIZARE_MISIUNE), eq("Misiune"), eq(9L), anyMap());
        verify(audit).inregistreaza(eq(TipActiune.COD_CONFIRMARE_GRESIT), eq("Misiune"), eq(9L),
                argThat((Map<String, ?> d) -> Integer.valueOf(1).equals(d.get("incercare"))));
    }

    @Test
    void dupaCinciCoduriGresiteMisiuneaSeBlocheazaSiCoordonatorulPrimesteAlerta() {
        for (int i = 1; i <= 4; i++) {
            assertThatThrownBy(() -> service.finalizeaza(9L, "000000")).isInstanceOf(CodConfirmareInvalidException.class);
        }
        verify(alerte, never()).misiuneBlocata(misiune);

        assertThatThrownBy(() -> service.finalizeaza(9L, "000000"))
                .isInstanceOf(CodConfirmareInvalidException.class)
                .hasMessageContaining("blocată");

        assertThat(misiune.isBlocata()).isTrue();
        assertThat(cerere.getIncercariConfirmare()).isEqualTo(MisiuneService.MAXIM_INCERCARI_CONFIRMARE);
        verify(alerte).misiuneBlocata(misiune);
    }

    @Test
    void misiuneaBlocataNuSeMaiPoateFinalizaNiciCuCodulCorect() {
        misiune.setBlocata(true);

        assertThatThrownBy(() -> service.finalizeaza(9L, COD_CORECT)).isInstanceOf(TranzitieInvalidaException.class);
        assertThat(cerere.getStatus()).isEqualTo(StatusCerere.IN_LIVRARE);
    }

    @Test
    void misiuneaNepornitaNuSePoateFinaliza() {
        misiune.setStatus(StatusMisiune.ACTIVA);

        assertThatThrownBy(() -> service.finalizeaza(9L, COD_CORECT)).isInstanceOf(TranzitieInvalidaException.class);
    }

    @Test
    void unVoluntarNuPoateActionaPeMisiuneaAltuia() {
        when(utilizatorCurent.id()).thenReturn(999L);

        assertThatThrownBy(() -> service.finalizeaza(9L, COD_CORECT)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.porneste(9L)).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void pornireaTreceMisiuneaSiCerereaInLivrareDoarOData() {
        misiune.setStatus(StatusMisiune.ACTIVA);
        cerere.setStatus(StatusCerere.ALOCATA);

        service.porneste(9L);

        assertThat(misiune.getStatus()).isEqualTo(StatusMisiune.IN_LIVRARE);
        assertThat(cerere.getStatus()).isEqualTo(StatusCerere.IN_LIVRARE);
        verify(audit).inregistreaza(eq(TipActiune.PORNIRE_MISIUNE), eq("Misiune"), eq(9L), anyMap());
        assertThatThrownBy(() -> service.porneste(9L)).isInstanceOf(TranzitieInvalidaException.class);
    }

    @Test
    void deblocareaReseteazaIncercarileSiPermiteFinalizarea() {
        misiune.setBlocata(true);
        cerere.setIncercariConfirmare(5);

        service.deblocheaza(9L);

        assertThat(misiune.isBlocata()).isFalse();
        assertThat(cerere.getIncercariConfirmare()).isZero();
        verify(alerte).marcheazaCititeAleMisiunii(9L);
        verify(audit).inregistreaza(eq(TipActiune.DEBLOCARE_MISIUNE), eq("Misiune"), eq(9L), anyMap());
        assertThat(service.finalizeaza(9L, COD_CORECT).getStatus()).isEqualTo(StatusMisiune.FINALIZATA);
    }

    @Test
    void deblocareaUneiMisiuniNeblocateEsteTranzitieInvalida() {
        assertThatThrownBy(() -> service.deblocheaza(9L)).isInstanceOf(TranzitieInvalidaException.class);
    }

    @Test
    void finalizareaManualaInchideMisiuneaBlocataSiTreceMotivulInJurnal() {
        misiune.setBlocata(true);

        service.finalizeazaManual(9L, "Cetățeanul a pierdut codul; confirmat telefonic.");

        assertThat(misiune.getStatus()).isEqualTo(StatusMisiune.FINALIZATA);
        assertThat(cerere.getStatus()).isEqualTo(StatusCerere.REZOLVATA);
        verify(audit).inregistreaza(eq(TipActiune.FINALIZARE_MISIUNE), eq("Misiune"), eq(9L),
                argThat((Map<String, ?> d) -> Boolean.TRUE.equals(d.get("manual"))
                        && String.valueOf(d.get("motiv")).contains("pierdut codul")));
    }

    @Test
    void finalizareaManualaNuSarePesteLivrare() {
        misiune.setStatus(StatusMisiune.ACTIVA);

        assertThatThrownBy(() -> service.finalizeazaManual(9L, "motiv oarecare"))
                .isInstanceOf(TranzitieInvalidaException.class);
    }

    @Test
    void voluntarulCuAltaMisiuneInCursRamaneIndisponibilDupaFinalizare() {
        when(misiuni.countByVoluntarIdAndStatusIn(7L, MisiuneService.IN_CURS)).thenReturn(1L);

        service.finalizeaza(9L, COD_CORECT);

        assertThat(voluntar.isDisponibil()).isFalse();
    }

    @Test
    void finalizareaManualaAUneiMisiuniTerminateEsteTranzitieInvalida() {
        misiune.setStatus(StatusMisiune.FINALIZATA);

        assertThatThrownBy(() -> service.finalizeazaManual(9L, "motiv oarecare"))
                .isInstanceOf(TranzitieInvalidaException.class);
    }
}
