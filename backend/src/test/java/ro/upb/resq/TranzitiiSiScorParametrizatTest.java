package ro.upb.resq;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import ro.upb.resq.model.dto.AlocareRequest;
import ro.upb.resq.model.dto.CaptchaDto;
import ro.upb.resq.model.dto.DisponibilitateRequest;
import ro.upb.resq.model.dto.EroareDto;
import ro.upb.resq.model.dto.NivelRequest;
import ro.upb.resq.model.dto.ResursaDto;
import ro.upb.resq.model.entity.Aliment;
import ro.upb.resq.model.entity.Apa;
import ro.upb.resq.model.entity.ArticolIgiena;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.Medicament;
import ro.upb.resq.model.entity.Resursa;
import ro.upb.resq.model.enums.NivelUrgenta;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.model.enums.StatusMisiune;
import ro.upb.resq.service.PrioritateService;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static ro.upb.resq.Fixturi.cerere;
import static ro.upb.resq.Fixturi.galati;
import static ro.upb.resq.Fixturi.resursa;

/**
 * Teste parametrizate JUnit 5 (IMPLEMENTARE.md — Etapa 0) pentru automatele de stare din enum-uri,
 * cazurile-limită ale scorului de prioritate, pattern matching pe ierarhia sealed Resursa și
 * serializarea binară a DTO-urilor record.
 */
class TranzitiiSiScorParametrizatTest {

    @ParameterizedTest(name = "StatusCerere: {0} -> {1} = {2}")
    @CsvSource({
            "NOUA, ALOCATA, true",
            "NOUA, DUPLICAT, true",
            "NOUA, IN_LIVRARE, false",
            "NOUA, REZOLVATA, false",
            "NOUA, NOUA, false",
            "ALOCATA, IN_LIVRARE, true",
            "ALOCATA, REZOLVATA, false",
            "ALOCATA, DUPLICAT, false",
            "IN_LIVRARE, REZOLVATA, true",
            "IN_LIVRARE, ALOCATA, false",
            "REZOLVATA, NOUA, false",
            "REZOLVATA, ALOCATA, false",
            "DUPLICAT, NOUA, false",
            "DUPLICAT, ALOCATA, false"
    })
    void tranzitiiStatusCerere(StatusCerere din, StatusCerere in, boolean permis) {
        assertThat(din.poateTreceIn(in)).isEqualTo(permis);
        assertThat(din.poateTreceIn(null)).isFalse();
    }

    @ParameterizedTest(name = "StatusMisiune: {0} -> {1} = {2}")
    @CsvSource({
            "ACTIVA, IN_LIVRARE, true",
            "ACTIVA, ANULATA, true",
            "ACTIVA, FINALIZATA, false",
            "ACTIVA, ACTIVA, false",
            "IN_LIVRARE, FINALIZATA, true",
            "IN_LIVRARE, ANULATA, true",
            "IN_LIVRARE, ACTIVA, false",
            "FINALIZATA, IN_LIVRARE, false",
            "FINALIZATA, ANULATA, false",
            "ANULATA, ACTIVA, false",
            "ANULATA, FINALIZATA, false"
    })
    void tranzitiiStatusMisiune(StatusMisiune din, StatusMisiune in, boolean permis) {
        assertThat(din.poateTreceIn(in)).isEqualTo(permis);
        assertThat(din.poateTreceIn(null)).isFalse();
    }

    @ParameterizedTest(name = "Scor: nivel={0}, pers={1}, vuln={2}, raniti={3}, min={4} => {5}")
    @CsvSource({
            "SCAZUT,  1, false, false,   0, 105.0",
            "MEDIU,   4, false, false,  30, 223.0",
            "RIDICAT, 10, true, false,  60, 386.0",
            "CRITIC,  20, false, true, 120, 542.0",
            "CRITIC,  85, true,  true,   0, 530.0",
            "SCAZUT,  2, false, false, -15, 110.0"
    })
    void scorPrioritateCazuriLimita(NivelUrgenta nivel, int persoane, boolean vulnerabili, boolean raniti,
                                    long minuteDiferenta, double scorAsteptat) {
        PrioritateService service = new PrioritateService(null, Clock.systemDefaultZone());
        LocalDateTime acum = LocalDateTime.of(2026, 6, 15, 12, 0);
        CerereAjutor c = cerere(1L, nivel, persoane, vulnerabili, raniti, acum.minusMinutes(minuteDiferenta), galati());

        assertThat(service.scor(c, acum)).isCloseTo(scorAsteptat, within(0.001));
    }

    static Stream<Arguments> resurseSealed() {
        return Stream.of(
                Arguments.of(resursa(new Apa("Apă plată", "litri", 100), 1L), "APA", "Lichid neperisabil"),
                Arguments.of(resursa(new Aliment("Biscuiți", "cutii", 50, LocalDate.of(2027, 1, 10)), 2L),
                        "ALIMENT", "Aliment perisabil"),
                Arguments.of(resursa(new Medicament("Trusă", "buc", 20, LocalDate.of(2027, 5, 1)), 3L),
                        "MEDICAMENT", "Stoc sanitar"),
                Arguments.of(resursa(new ArticolIgiena("Săpun", "buc", 80), 4L), "ARTICOL_IGIENA", "Articol neperisabil")
        );
    }

    @ParameterizedTest
    @MethodSource("resurseSealed")
    void patternMatchingExhaustivPeResursaSealed(Resursa r, String tipAsteptat, String fragmentDescriere) {
        assertThat(Resursa.class.isSealed()).isTrue();
        assertThat(Resursa.descrieDepozitare(r)).contains(fragmentDescriere);

        ResursaDto dto = ResursaDto.din(r);
        assertThat(dto.tip()).isEqualTo(tipAsteptat);
    }

    @Test
    void recordurileDtoSuntSerializabileBinar() throws Exception {
        List<Serializable> dtos = List.of(
                new CaptchaDto("token-1", "2 + 3 = ?"),
                new EroareDto("TestEroare", "Mesaj de test"),
                new NivelRequest(NivelUrgenta.CRITIC),
                new DisponibilitateRequest(true),
                new AlocareRequest(10L, 20L),
                ResursaDto.din(resursa(new Apa("Apă", "litri", 50), 1L))
        );

        for (Serializable original : dtos) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            try (ObjectOutputStream oos = new ObjectOutputStream(bos)) {
                oos.writeObject(original);
            }
            try (ObjectInputStream ois = new ObjectInputStream(new ByteArrayInputStream(bos.toByteArray()))) {
                Object citit = ois.readObject();
                assertThat(citit).isEqualTo(original);
            }
        }
    }
}
