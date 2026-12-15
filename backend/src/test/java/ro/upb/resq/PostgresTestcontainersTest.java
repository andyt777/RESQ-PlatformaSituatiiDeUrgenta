package ro.upb.resq;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import ro.upb.resq.model.dto.AdapostDto;
import ro.upb.resq.model.dto.AdapostRequest;
import ro.upb.resq.model.entity.Resursa;
import ro.upb.resq.model.enums.TipActiune;
import ro.upb.resq.repository.JudetRepository;
import ro.upb.resq.repository.JurnalAuditRepository;
import ro.upb.resq.repository.ResursaRepository;
import ro.upb.resq.service.AdapostService;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Test de integrare pe PostgreSQL 16 real (Testcontainers): validează migrările Flyway V1–V7,
 * SET lock_timeout, validarea schemei Hibernate pe ierarhia sealed Resursa, DataInitializer
 * și auditarea AOP @Auditat în tranzacție PostgreSQL reală.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest
@ActiveProfiles("dev")
@TestPropertySource(properties = {
        "resq.jwt.secret=cheie-de-test-doar-pentru-teste-automate-0123456789",
        "resq.protectie.limita-activa=false",
        "resq.protectie.captcha-activ=false",
        "resq.ml.activ=false"
})
class PostgresTestcontainersTest {

    private static final DockerImageName IMAGINE_POSTGIS = DockerImageName
            .parse("postgis/postgis:16-3.4-alpine")
            .asCompatibleSubstituteFor("postgres");

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>(IMAGINE_POSTGIS);

    @Autowired
    private JudetRepository judete;

    @Autowired
    private ResursaRepository resurse;

    @Autowired
    private AdapostService adapostService;

    @Autowired
    private JurnalAuditRepository jurnalAudit;

    @Test
    void schemaFlywayIerarhiaSealedSiAuditulFunctioneazaPePostgres16() {
        assertThat(postgres.isRunning()).isTrue();
        assertThat(judete.count()).isEqualTo(42);

        List<Resursa> toateResursele = resurse.findAll();
        assertThat(toateResursele).hasSize(7);
        assertThat(toateResursele)
                .allSatisfy(r -> assertThat(Resursa.descrieDepozitare(r)).isNotBlank());

        AdapostRequest req = new AdapostRequest();
        req.setNume("Adăpost Testcontainers Galați");
        req.setAdresa("Str. Dunării nr. 10, Galați");
        req.setLatitudine(45.435);
        req.setLongitudine(28.055);
        req.setCapacitate(120);
        req.setOcupare(15);
        req.setJudetCod("GL");

        AdapostDto creat = adapostService.creeaza(req);
        assertThat(creat.getId()).isNotNull();

        assertThat(jurnalAudit.findAll())
                .anySatisfy(intrare -> {
                    assertThat(intrare.getActiune()).isEqualTo(TipActiune.CREARE_ADAPOST);
                    assertThat(intrare.getEntitate()).isEqualTo("Adapost");
                    assertThat(intrare.getEntitateId()).isEqualTo(creat.getId());
                });
    }
}
