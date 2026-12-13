package ro.upb.resq.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import ro.upb.resq.exception.CaptchaInvalidException;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.exception.TranzitieInvalidaException;
import ro.upb.resq.ml.MlClient;
import ro.upb.resq.model.dto.CerereCoadaDto;
import ro.upb.resq.model.entity.CorecturaUrgenta;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.enums.Rol;
import ro.upb.resq.model.enums.TipActiune;
import ro.upb.resq.repository.CorecturaUrgentaRepository;
import ro.upb.resq.repository.VoluntarRepository;
import ro.upb.resq.security.UtilizatorCurent;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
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
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static ro.upb.resq.Fixturi.cuId;

@ExtendWith(MockitoExtension.class)
class CerereServiceTest {

    @Mock private CerereAjutorRepository cereri;
    @Mock private JudetRepository judete;
    @Mock private ResursaRepository resurse;
    @Mock private CorecturaUrgentaRepository corecturi;
    @Mock private VoluntarRepository voluntari;
    @Mock private CaptchaService captcha;
    @Mock private AuditService audit;
    @Mock private UtilizatorCurent utilizatorCurent;
    @Mock private MlClient mlClient;
    @Mock private ApplicationEventPublisher evenimente;
    @Mock private PlatformTransactionManager transactionManager;

    // Implementări reale: vrem să verificăm formatul codurilor și hash-ul BCrypt.
    private final GeneratorCoduri generator = new GeneratorCoduri();
    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-28T12:00:00Z"), ZoneOffset.UTC);

    private CerereService service() {
        return new CerereService(cereri, judete, resurse, corecturi, voluntari, generator, encoder, captcha,
                new PrioritateService(cereri, clock), audit, utilizatorCurent, mlClient, evenimente,
                transactionManager, clock);
    }

    @Test
    void campulCapcanaCompletatRespingeCerereaFaraMesajExplicit() {
        CerereRequest f = formular(List.of(new ResursaCerutaRequest(1L, 1)));
        f.setWebsite("http://spam.example");

        assertThatThrownBy(() -> service().creeaza(f))
                .isInstanceOf(CaptchaInvalidException.class)
                .hasMessage(CerereService.MESAJ_RESPINS);
        verify(cereri, never()).save(any());
        verify(captcha).verifica(null, null); // captcha-ul se consumă oricum, ca robotul să nu afle de capcană
    }

    @Test
    void captchaGresitOpresteCerereaInainteDeSalvare() {
        CerereRequest f = formular(List.of(new ResursaCerutaRequest(1L, 1)));
        f.setCaptchaId("id");
        f.setCaptchaRaspuns(99);
        doThrow(new CaptchaInvalidException("greșit")).when(captcha).verifica("id", 99);

        assertThatThrownBy(() -> service().creeaza(f)).isInstanceOf(CaptchaInvalidException.class);
        verify(cereri, never()).save(any());
    }

    @Test
    void schimbareaNivelului_diferitDeSugestiaMl_salveazaCorectura() {
        CerereAjutor cerere = new CerereAjutor("RQ-7K3P9", "hash", "Pivnița inundată", "adresă", 45.0, 28.0,
                NivelUrgenta.MEDIU, new Judet("GL", "Galați"));
        cerere.setDataCreare(LocalDateTime.now(clock));
        cerere.setNivelSugeratMl(NivelUrgenta.SCAZUT);
        when(cereri.findByIdPentruActualizare(5L)).thenReturn(Optional.of(cerere));
        when(utilizatorCurent.obtine()).thenReturn(new Utilizator("Ioana", "c@resq.ro", "h", Rol.COORDONATOR));

        CerereCoadaDto dto = service().schimbaNivel(5L, NivelUrgenta.RIDICAT);

        assertThat(cerere.getNivelUrgenta()).isEqualTo(NivelUrgenta.RIDICAT);
        assertThat(dto.getScor()).isEqualTo(305.0); // 100·3 + 5·1
        ArgumentCaptor<CorecturaUrgenta> corectura = ArgumentCaptor.forClass(CorecturaUrgenta.class);
        verify(corecturi).save(corectura.capture());
        assertThat(corectura.getValue().getNivelSugerat()).isEqualTo(NivelUrgenta.SCAZUT);
        assertThat(corectura.getValue().getNivelCorectat()).isEqualTo(NivelUrgenta.RIDICAT);
        verify(audit).inregistreaza(eq(TipActiune.SCHIMBARE_NIVEL), eq("CerereAjutor"), any(), anyMap());
    }

    @Test
    void schimbareaNivelului_egalCuSugestiaMl_nuSalveazaCorectura() {
        CerereAjutor cerere = new CerereAjutor("RQ-7K3P9", "hash", "Pivnița inundată", "adresă", 45.0, 28.0,
                NivelUrgenta.MEDIU, new Judet("GL", "Galați"));
        cerere.setNivelSugeratMl(NivelUrgenta.RIDICAT);
        when(cereri.findByIdPentruActualizare(5L)).thenReturn(Optional.of(cerere));

        service().schimbaNivel(5L, NivelUrgenta.RIDICAT);

        verify(corecturi, never()).save(any());
    }

    @Test
    void schimbareaLaAcelasiNivel_nuSalveazaCorecturaSiNuAuditeaza() {
        CerereAjutor cerere = new CerereAjutor("RQ-7K3P9", "hash", "Pivnița inundată", "adresă", 45.0, 28.0,
                NivelUrgenta.MEDIU, new Judet("GL", "Galați"));
        cerere.setDataCreare(LocalDateTime.now(clock));
        cerere.setNivelSugeratMl(NivelUrgenta.SCAZUT);
        when(cereri.findByIdPentruActualizare(5L)).thenReturn(Optional.of(cerere));

        service().schimbaNivel(5L, NivelUrgenta.MEDIU);

        verify(corecturi, never()).save(any());
        verify(audit, never()).inregistreaza(any(), any(), any(), anyMap());
    }

    @Test
    void oCorecturaNefolositaExistentaSeActualizeazaNuSeDubleaza() {
        CerereAjutor cerere = cuId(new CerereAjutor("RQ-7K3P9", "hash", "Pivnița inundată", "adresă", 45.0, 28.0,
                NivelUrgenta.RIDICAT, new Judet("GL", "Galați")), 5L);
        cerere.setDataCreare(LocalDateTime.now(clock));
        cerere.setNivelSugeratMl(NivelUrgenta.SCAZUT);
        Utilizator coordonator = new Utilizator("Ioana", "c@resq.ro", "h", Rol.COORDONATOR);
        CorecturaUrgenta existenta = new CorecturaUrgenta(cerere, NivelUrgenta.SCAZUT, NivelUrgenta.RIDICAT, coordonator);
        when(cereri.findByIdPentruActualizare(5L)).thenReturn(Optional.of(cerere));
        when(corecturi.findFirstByCerereIdAndFolositaLaAntrenareFalseOrderByIdDesc(5L)).thenReturn(Optional.of(existenta));
        when(utilizatorCurent.obtine()).thenReturn(coordonator);

        service().schimbaNivel(5L, NivelUrgenta.CRITIC);

        assertThat(existenta.getNivelCorectat()).isEqualTo(NivelUrgenta.CRITIC);
        verify(corecturi, never()).save(any());
    }

    @Test
    void revenireaLaSugestiaMlStergeCorecturaNefolosita() {
        CerereAjutor cerere = cuId(new CerereAjutor("RQ-7K3P9", "hash", "Pivnița inundată", "adresă", 45.0, 28.0,
                NivelUrgenta.RIDICAT, new Judet("GL", "Galați")), 5L);
        cerere.setDataCreare(LocalDateTime.now(clock));
        cerere.setNivelSugeratMl(NivelUrgenta.SCAZUT);
        CorecturaUrgenta existenta = new CorecturaUrgenta(cerere, NivelUrgenta.SCAZUT, NivelUrgenta.RIDICAT,
                new Utilizator("Ioana", "c@resq.ro", "h", Rol.COORDONATOR));
        when(cereri.findByIdPentruActualizare(5L)).thenReturn(Optional.of(cerere));
        when(corecturi.findFirstByCerereIdAndFolositaLaAntrenareFalseOrderByIdDesc(5L)).thenReturn(Optional.of(existenta));

        service().schimbaNivel(5L, NivelUrgenta.SCAZUT);

        verify(corecturi).delete(existenta);
        verify(corecturi, never()).save(any());
    }

    @Test
    void nivelulUneiCereriRezolvateNuSeMaiSchimba() {
        CerereAjutor cerere = new CerereAjutor("RQ-7K3P9", "hash", "descriere", "adresă", 45.0, 28.0,
                NivelUrgenta.MEDIU, new Judet("GL", "Galați"));
        cerere.setStatus(StatusCerere.REZOLVATA);
        when(cereri.findByIdPentruActualizare(5L)).thenReturn(Optional.of(cerere));

        assertThatThrownBy(() -> service().schimbaNivel(5L, NivelUrgenta.CRITIC))
                .isInstanceOf(TranzitieInvalidaException.class);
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
        // Detectarea duplicatelor pornește doar printr-un eveniment tratat după commit.
        verify(evenimente).publishEvent(any(CerereSalvataEvent.class));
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
        when(resurse.findById(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service().creeaza(formular(List.of(new ResursaCerutaRequest(42L, 1)))))
                .isInstanceOf(ResursaInexistentaException.class)
                .hasMessageContaining("42");
        verify(cereri, never()).save(any());
        verify(mlClient, never()).clasificaUrgenta(anyString()); // resursa greșită oprește cererea înainte de ML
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
