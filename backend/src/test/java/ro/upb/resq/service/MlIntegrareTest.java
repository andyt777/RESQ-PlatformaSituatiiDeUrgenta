package ro.upb.resq.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.client.ResourceAccessException;
import ro.upb.resq.ml.MlClient;
import ro.upb.resq.ml.PredictieStocRezultatDto;
import ro.upb.resq.ml.PredictieTimpDto;
import ro.upb.resq.ml.PredictieUrgentaDto;
import ro.upb.resq.ml.ReantrenareRezultatDto;
import ro.upb.resq.model.dto.CerereCreataDto;
import ro.upb.resq.model.dto.CerereRequest;
import ro.upb.resq.model.dto.ResursaCerutaRequest;
import ro.upb.resq.model.entity.Adapost;
import ro.upb.resq.model.entity.Apa;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.CorecturaUrgenta;
import ro.upb.resq.model.entity.Judet;
import ro.upb.resq.model.entity.MiscareStoc;
import ro.upb.resq.model.entity.Stoc;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.enums.NivelUrgenta;
import ro.upb.resq.model.enums.Rol;
import ro.upb.resq.model.enums.TipActiune;
import ro.upb.resq.model.enums.TipMiscare;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.CorecturaUrgentaRepository;
import ro.upb.resq.repository.JudetRepository;
import ro.upb.resq.repository.MiscareStocRepository;
import ro.upb.resq.repository.ResursaRepository;
import ro.upb.resq.repository.StocRepository;
import ro.upb.resq.repository.VoluntarRepository;
import ro.upb.resq.security.UtilizatorCurent;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static ro.upb.resq.Fixturi.adapost;
import static ro.upb.resq.Fixturi.cerere;
import static ro.upb.resq.Fixturi.cuId;
import static ro.upb.resq.Fixturi.galati;
import static ro.upb.resq.Fixturi.resursa;

/**
 * Verifică integrarea cu serviciul ML și funcționarea completă a backendului fără ML (SPEC 8.6–8.8).
 */
@ExtendWith(MockitoExtension.class)
class MlIntegrareTest {

    private static final Clock CEAS = Clock.fixed(Instant.parse("2026-12-08T12:00:00Z"), ZoneOffset.UTC);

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
    @Mock private StocRepository stocuri;
    @Mock private MiscareStocRepository miscari;
    @Mock private AlertaService alerte;

    @Test
    void cerereaSeSalveazaNormalCandServiciulMlAruncaExceptie() {
        Judet gl = galati();
        when(judete.findByCod("GL")).thenReturn(Optional.of(gl));
        when(resurse.findById(1L)).thenReturn(Optional.of(resursa(new Apa("Apă", "litri"), 1)));
        when(cereri.save(any(CerereAjutor.class))).thenAnswer(inv -> inv.getArgument(0));
        when(mlClient.clasificaUrgenta(anyString())).thenThrow(new ResourceAccessException("Connection refused"));
        when(mlClient.estimeazaTimp(any(), anyString(), anyInt(), anyBoolean(), anyInt(), anyLong(), anyLong()))
                .thenThrow(new ResourceAccessException("Connection refused"));

        CerereService service = cerereService();

        CerereRequest req = new CerereRequest();
        req.setDescriere("Apa a intrat în curte, avem nevoie de apă potabilă.");
        req.setAdresa("Str. Dunării 12");
        req.setLatitudine(45.43);
        req.setLongitudine(28.01);
        req.setNrPersoane(3);
        req.setNivelUrgenta(NivelUrgenta.RIDICAT);
        req.setJudetCod("GL");
        req.setResurse(List.of(new ResursaCerutaRequest(1L, 10)));

        CerereCreataDto creata = service.creeaza(req);

        assertThat(creata.getCodUrmarire()).startsWith("RQ-");
        assertThat(creata.getCodConfirmare()).matches("\\d{6}");
        assertThat(creata.getTimpEstimatMinute()).isNull();

        ArgumentCaptor<CerereAjutor> captor = ArgumentCaptor.forClass(CerereAjutor.class);
        verify(cereri).save(captor.capture());
        assertThat(captor.getValue().getNivelSugeratMl()).isNull();
        assertThat(captor.getValue().getTimpEstimatMinute()).isNull();
    }

    @Test
    void cerereaSalveazaSugestiileMlCandServiciulRaspunde() {
        Judet gl = galati();
        when(judete.findByCod("GL")).thenReturn(Optional.of(gl));
        when(resurse.findById(1L)).thenReturn(Optional.of(resursa(new Apa("Apă", "litri"), 1)));
        when(cereri.save(any(CerereAjutor.class))).thenAnswer(inv -> inv.getArgument(0));
        when(mlClient.clasificaUrgenta(anyString())).thenReturn(Optional.of(
                new PredictieUrgentaDto(NivelUrgenta.CRITIC, 0.91, List.of("inconstienta", "sangereaza"))));
        when(mlClient.estimeazaTimp(any(), anyString(), anyInt(), anyBoolean(), anyInt(), anyLong(), anyLong()))
                .thenReturn(Optional.of(new PredictieTimpDto(48, List.of(35, 65))));

        CerereService service = cerereService();

        CerereRequest req = new CerereRequest();
        req.setDescriere("Persoană inconștientă care sângerează abundent.");
        req.setAdresa("Str. Dunării 12");
        req.setLatitudine(45.43);
        req.setLongitudine(28.01);
        req.setNrPersoane(2);
        req.setAreRaniti(true);
        req.setNivelUrgenta(NivelUrgenta.MEDIU);
        req.setJudetCod("GL");
        req.setResurse(List.of(new ResursaCerutaRequest(1L, 5)));

        CerereCreataDto creata = service.creeaza(req);

        assertThat(creata.getTimpEstimatMinute()).isEqualTo(48);
        ArgumentCaptor<CerereAjutor> captor = ArgumentCaptor.forClass(CerereAjutor.class);
        verify(cereri).save(captor.capture());
        assertThat(captor.getValue().getNivelSugeratMl()).isEqualTo(NivelUrgenta.CRITIC);
        assertThat(captor.getValue().getIncrederePrognozaMl()).isEqualTo(0.91);
        assertThat(captor.getValue().getCuvinteCheieMl()).contains("inconstienta");
        // Duplicatele NU se mai detectează în tranzacția cererii: doar se publică evenimentul.
        verify(evenimente).publishEvent(any(CerereSalvataEvent.class));
    }

    private CerereService cerereService() {
        return new CerereService(cereri, judete, resurse, corecturi, voluntari,
                new GeneratorCoduri(), new BCryptPasswordEncoder(4), captcha,
                new PrioritateService(cereri, CEAS), audit, utilizatorCurent, mlClient, evenimente,
                transactionManager, CEAS);
    }

    @Test
    void reantrenareaTrimiteIdurileSiMarcheazaCorecturileDoarDacaModelulEsteAcceptat() {
        Utilizator coord = cuId(new Utilizator("Coord", "c@resq.ro", "hash", Rol.COORDONATOR), 2L);
        CerereAjutor c = cerere(1, NivelUrgenta.MEDIU, 2, false, false, LocalDateTime.now(CEAS), galati());
        CorecturaUrgenta cor = cuId(new CorecturaUrgenta(c, NivelUrgenta.MEDIU, NivelUrgenta.CRITIC, coord), 7L);
        when(corecturi.findByFolositaLaAntrenareFalseOrderByIdAsc(any(Pageable.class))).thenReturn(List.of(cor));
        when(mlClient.reantreneazaUrgenta(any())).thenReturn(Optional.of(
                new ReantrenareRezultatDto(false, 1, 0.96, 0.92, 1, "F1 a scăzut.")));

        MlService service = new MlService(mlClient, corecturi, audit, transactionManager);
        ReantrenareRezultatDto respins = service.reantreneazaUrgenta();

        assertThat(respins.isAcceptat()).isFalse();
        verify(corecturi, never()).marcheazaFolosite(any());
        verify(audit).inregistreaza(eq(TipActiune.REANTRENARE_ML), eq("ModelUrgenta"), isNull(), anyMap());

        when(mlClient.reantreneazaUrgenta(any())).thenReturn(Optional.of(
                new ReantrenareRezultatDto(true, 2, 0.96, 0.97, 1, "Actualizat la v2.")));
        ReantrenareRezultatDto acceptat = service.reantreneazaUrgenta();

        assertThat(acceptat.isAcceptat()).isTrue();
        verify(corecturi).marcheazaFolosite(List.of(7L));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Map<String, Object>>> trimise = ArgumentCaptor.forClass(List.class);
        verify(mlClient, times(2)).reantreneazaUrgenta(trimise.capture());
        assertThat(trimise.getValue()).singleElement().satisfies(item -> {
            assertThat(item).containsEntry("id", 7L);
            assertThat(item).containsEntry("nivelCorectat", "CRITIC");
        });
    }

    @Test
    void reantrenareaFaraMlNuMarcheazaNimic() {
        Utilizator coord = cuId(new Utilizator("Coord", "c@resq.ro", "hash", Rol.COORDONATOR), 2L);
        CerereAjutor c = cerere(1, NivelUrgenta.MEDIU, 2, false, false, LocalDateTime.now(CEAS), galati());
        CorecturaUrgenta cor = cuId(new CorecturaUrgenta(c, NivelUrgenta.MEDIU, NivelUrgenta.CRITIC, coord), 7L);
        when(corecturi.findByFolositaLaAntrenareFalseOrderByIdAsc(any(Pageable.class))).thenReturn(List.of(cor));
        when(mlClient.reantreneazaUrgenta(any())).thenReturn(Optional.empty());

        ReantrenareRezultatDto rezultat = new MlService(mlClient, corecturi, audit, transactionManager)
                .reantreneazaUrgenta();

        assertThat(rezultat.isAcceptat()).isFalse();
        verify(corecturi, never()).marcheazaFolosite(any());
    }

    @Test
    void jobulDePrognozaCreeazaAlertaDoarSubDouaZile() {
        Adapost a = adapost(1, 45.43, 28.01, galati());
        Stoc critic = cuId(new Stoc(a, resursa(new Apa("Apă", "litri"), 1), 30), 10L);
        Stoc suficient = cuId(new Stoc(a, resursa(new Apa("Apă 2", "litri"), 2), 500), 11L);
        when(stocuri.findToateCuDetalii()).thenReturn(List.of(critic, suficient));
        when(miscari.findIesiriDupa(any(), any(), any())).thenReturn(List.of(
                iesire(critic, 25, LocalDateTime.now(CEAS).minusDays(1)),
                iesire(suficient, 25, LocalDateTime.now(CEAS).minusDays(1))));
        when(mlClient.prognozeazaStocuri(any())).thenReturn(List.of(
                new PredictieStocRezultatDto(10L, 1L, 25.0, 1.2),
                new PredictieStocRezultatDto(11L, 1L, 25.0, 20.0)
        ));

        prognozaService().verificaPrognozeSiGenereazaAlerte();

        verify(alerte).prognozaEpuizare(critic, 1.2);
        verify(alerte, never()).prognozaEpuizare(suficient, 20.0);
    }

    @Test
    void zileRamaseNullNuGenereazaAlerta() {
        Adapost a = adapost(1, 45.43, 28.01, galati());
        Stoc stoc = cuId(new Stoc(a, resursa(new Apa("Apă", "litri"), 1), 30), 10L);
        when(stocuri.findToateCuDetalii()).thenReturn(List.of(stoc));
        when(miscari.findIesiriDupa(any(), any(), any())).thenReturn(List.of(
                iesire(stoc, 5, LocalDateTime.now(CEAS).minusDays(2))));
        when(mlClient.prognozeazaStocuri(any())).thenReturn(List.of(new PredictieStocRezultatDto(10L, 1L, 0.0, null)));

        prognozaService().verificaPrognozeSiGenereazaAlerte();

        verify(alerte, never()).prognozaEpuizare(any(), anyDouble());
    }

    @Test
    void istoriculExcludeZiuaCurentaSiStocurileFaraConsumNuAjungLaMl() {
        Adapost a = adapost(1, 45.43, 28.01, galati());
        Stoc cuConsum = cuId(new Stoc(a, resursa(new Apa("Apă", "litri"), 1), 30), 10L);
        Stoc doarAzi = cuId(new Stoc(a, resursa(new Apa("Apă 2", "litri"), 2), 30), 11L);
        when(miscari.findIesiriDupa(any(), any(), any())).thenReturn(List.of(
                iesire(cuConsum, 7, LocalDateTime.now(CEAS).minusDays(1)),
                iesire(cuConsum, 100, LocalDateTime.now(CEAS)),           // azi: zi parțială, ignorată
                iesire(doarAzi, 50, LocalDateTime.now(CEAS))));
        when(mlClient.prognozeazaStocuri(any())).thenReturn(List.of());

        prognozaService().estimeazaZileRamase(List.of(cuConsum, doarAzi));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Map<String, Object>>> trimise = ArgumentCaptor.forClass(List.class);
        verify(mlClient).prognozeazaStocuri(trimise.capture());
        assertThat(trimise.getValue()).singleElement().satisfies(item -> {
            assertThat(item).containsEntry("stocId", 10L);
            @SuppressWarnings("unchecked")
            List<Double> istoric = (List<Double>) item.get("istoricIesiri14Zile");
            assertThat(istoric).hasSize(14);
            assertThat(istoric.get(13)).isEqualTo(7.0); // ieri
            assertThat(istoric.stream().mapToDouble(Double::doubleValue).sum()).isEqualTo(7.0);
        });
    }

    @Test
    void faraNiciunConsumNuSeApeleazaMl() {
        Adapost a = adapost(1, 45.43, 28.01, galati());
        Stoc stoc = cuId(new Stoc(a, resursa(new Apa("Apă", "litri"), 1), 30), 10L);
        when(miscari.findIesiriDupa(any(), any(), any())).thenReturn(List.of());

        assertThat(prognozaService().estimeazaZileRamase(List.of(stoc))).isEmpty();
        verify(mlClient, never()).prognozeazaStocuri(any());
    }

    private PrognozaStocService prognozaService() {
        return new PrognozaStocService(stocuri, miscari, mlClient, alerte, transactionManager, CEAS);
    }

    private static MiscareStoc iesire(Stoc stoc, int cantitate, LocalDateTime data) {
        MiscareStoc m = new MiscareStoc(stoc, TipMiscare.IESIRE, cantitate, null);
        ReflectionTestUtils.setField(m, "data", data);
        return m;
    }
}
