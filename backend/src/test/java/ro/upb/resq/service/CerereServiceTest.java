package ro.upb.resq.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.model.dto.CerereCreataDto;
import ro.upb.resq.model.dto.CerereRequest;
import ro.upb.resq.model.dto.ResursaCerutaRequest;
import ro.upb.resq.model.dto.StatusCerereDto;
import ro.upb.resq.model.entity.Apa;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.Judet;
import ro.upb.resq.model.enums.NivelUrgenta;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.JudetRepository;
import ro.upb.resq.repository.ResursaRepository;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CerereServiceTest {

    @Mock private CerereAjutorRepository cereri;
    @Mock private JudetRepository judete;
    @Mock private ResursaRepository resurse;

    // Implementări reale: vrem să verificăm formatul codurilor și hash-ul BCrypt.
    private final GeneratorCoduri generator = new GeneratorCoduri();
    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);

    private CerereService service() {
        return new CerereService(cereri, judete, resurse, generator, encoder);
    }

    private CerereRequest formular(List<ResursaCerutaRequest> resurseCerute) {
        CerereRequest f = new CerereRequest();
        f.setDescriere("Apa crește, suntem blocați la etaj");
        f.setAdresa("Str. Traian 10, Galați");
        f.setLatitudine(45.43);
        f.setLongitudine(28.03);
        f.setNrPersoane(3);
        f.setAreRaniti(true);
        f.setNivelUrgenta(NivelUrgenta.CRITIC);
        f.setJudetCod("gl");
        f.setResurse(resurseCerute);
        return f;
    }

    @Test
    void creeazaCerereaNouaCuCoduriSiConfirmareCriptata() {
        when(judete.findByCod("GL")).thenReturn(Optional.of(new Judet("GL", "Galați")));
        when(resurse.findById(1L)).thenReturn(Optional.of(new Apa("Apă", "litri")));
        when(cereri.existsByCodUrmarire(anyString())).thenReturn(false);
        when(cereri.save(any(CerereAjutor.class))).thenAnswer(inv -> inv.getArgument(0));

        CerereCreataDto rezultat = service().creeaza(formular(List.of(new ResursaCerutaRequest(1L, 20))));

        ArgumentCaptor<CerereAjutor> salvata = ArgumentCaptor.forClass(CerereAjutor.class);
        verify(cereri).save(salvata.capture());
        CerereAjutor cerere = salvata.getValue();

        assertThat(rezultat.getCodUrmarire()).matches("RQ-[2-9A-HJ-NP-Z]{5}").isEqualTo(cerere.getCodUrmarire());
        assertThat(rezultat.getCodConfirmare()).matches("\\d{6}");
        // În bază ajunge doar hash-ul, care se potrivește cu codul dat cetățeanului.
        assertThat(cerere.getCodConfirmare()).isNotEqualTo(rezultat.getCodConfirmare());
        assertThat(encoder.matches(rezultat.getCodConfirmare(), cerere.getCodConfirmare())).isTrue();
        assertThat(cerere.getStatus()).isEqualTo(StatusCerere.NOUA);
        assertThat(cerere.getIncercariConfirmare()).isZero();
        assertThat(cerere.getResurseCerute()).hasSize(1);
        assertThat(cerere.getResurseCerute().get(0).getCantitate()).isEqualTo(20);
        assertThat(cerere.getNivelSugeratMl()).isNull();
    }

    @Test
    void aceeasiResursaCerutaDeDouaOriSeCumuleaza() {
        Map<Long, Integer> cumulate = CerereService.cumuleazaResurse(List.of(
                new ResursaCerutaRequest(1L, 5), new ResursaCerutaRequest(2L, 1), new ResursaCerutaRequest(1L, 3)));

        assertThat(cumulate).containsExactly(Map.entry(1L, 8), Map.entry(2L, 1));
    }

    @Test
    void judetulInexistentDa404FaraSalvare() {
        when(judete.findByCod("GL")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service().creeaza(formular(List.of(new ResursaCerutaRequest(1L, 1)))))
                .isInstanceOf(ResursaInexistentaException.class);
        verify(cereri, never()).save(any());
    }

    @Test
    void resursaInexistentaDa404FaraSalvare() {
        when(judete.findByCod("GL")).thenReturn(Optional.of(new Judet("GL", "Galați")));
        when(cereri.existsByCodUrmarire(anyString())).thenReturn(false);
        when(resurse.findById(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service().creeaza(formular(List.of(new ResursaCerutaRequest(42L, 1)))))
                .isInstanceOf(ResursaInexistentaException.class)
                .hasMessageContaining("42");
        verify(cereri, never()).save(any());
    }

    @Test
    void statusulSeCautaDupaCodNormalizat() {
        CerereAjutor cerere = new CerereAjutor("RQ-7K3P9", "hash", "descriere", "adresă", 45.0, 28.0,
                NivelUrgenta.MEDIU, new Judet("GL", "Galați"));
        when(cereri.findByCodUrmarire("RQ-7K3P9")).thenReturn(Optional.of(cerere));

        StatusCerereDto status = service().statusDupaCod(" rq-7k3p9 ");

        assertThat(status.getStatus()).isEqualTo(StatusCerere.NOUA);
        assertThat(status.getCodUrmarire()).isEqualTo("RQ-7K3P9");
    }

    @Test
    void codulNecunoscutDa404() {
        when(cereri.findByCodUrmarire("RQ-22222")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service().statusDupaCod("RQ-22222"))
                .isInstanceOf(ResursaInexistentaException.class);
    }
}
