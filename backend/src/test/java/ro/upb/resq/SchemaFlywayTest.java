package ro.upb.resq;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import ro.upb.resq.model.entity.Aliment;
import ro.upb.resq.model.entity.Apa;
import ro.upb.resq.model.entity.Resursa;
import ro.upb.resq.repository.JudetRepository;
import ro.upb.resq.repository.ResursaRepository;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pornirea contextului dovedește că migrările Flyway rulează pe H2 și că
 * Hibernate validează schema (ddl-auto=validate) pentru toate entitățile.
 */
@SpringBootTest
@ActiveProfiles("test")
class SchemaFlywayTest {

    @Autowired
    private JudetRepository judete;

    @Autowired
    private ResursaRepository resurse;

    @Test
    void migrareaV2IncarcaToateJudeteleSiBucuresti() {
        assertThat(judete.count()).isEqualTo(42);
        assertThat(judete.findByCod("GL")).hasValueSatisfying(j -> assertThat(j.getNume()).isEqualTo("Galați"));
        assertThat(judete.findByCod("B")).isPresent();
    }

    @Test
    void resurseleSeIncarcaPolimorficDinTabelaUnica() {
        List<Resursa> toate = resurse.findAll();

        assertThat(toate).hasSize(7);
        assertThat(toate).extracting(Resursa::getTip)
                .contains("APA", "ALIMENT", "MEDICAMENT", "ARTICOL_IGIENA");
        assertThat(resurse.findByNume("Apă potabilă")).hasValueSatisfying(r -> {
            assertThat(r).isInstanceOf(Apa.class);
            assertThat(r.estePerisabila()).isFalse();
        });
        assertThat(resurse.findByNume("Conserve")).hasValueSatisfying(r -> {
            assertThat(r).isInstanceOf(Aliment.class);
            assertThat(r.estePerisabila()).isTrue();
            assertThat(((Aliment) r).getDataExpirare()).isNotNull();
        });
    }
}
