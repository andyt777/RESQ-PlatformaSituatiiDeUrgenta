package ro.upb.resq.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.enums.Rol;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.repository.AdapostRepository;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.MisiuneRepository;
import ro.upb.resq.repository.StocRepository;
import ro.upb.resq.repository.UtilizatorRepository;
import ro.upb.resq.repository.VoluntarRepository;

import static org.assertj.core.api.Assertions.assertThat;

/** Profilul dev pe H2: DataInitializer încarcă datele de test o singură dată. */
@SpringBootTest
@ActiveProfiles({"dev", "test"})
// Bază separată, ca datele de test să nu ajungă în contextul altor teste.
@TestPropertySource(properties = "spring.datasource.url="
        + "jdbc:h2:mem:resq_dev;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1")
class DataInitializerTest {

    @Autowired private DataInitializer initializer;
    @Autowired private UtilizatorRepository utilizatori;
    @Autowired private AdapostRepository adaposturi;
    @Autowired private StocRepository stocuri;
    @Autowired private VoluntarRepository voluntari;
    @Autowired private CerereAjutorRepository cereri;
    @Autowired private MisiuneRepository misiuni;
    @Autowired private PasswordEncoder encoder;

    @Test
    void incarcaDateleDeTestCerute() {
        assertThat(utilizatori.count()).isEqualTo(12);      // admin + coordonator + 7 voluntari + spital + partener + inginer
        assertThat(voluntari.count()).isBetween(6L, 8L);
        assertThat(adaposturi.count()).isBetween(8L, 10L);
        assertThat(stocuri.count()).isEqualTo(adaposturi.count() * 7);
        assertThat(cereri.count()).isBetween(15L, 20L);
        assertThat(misiuni.count()).isEqualTo(6);
    }

    @Test
    void cererileAuStatusuriDiverse() {
        assertThat(cereri.countByStatus(StatusCerere.NOUA)).isPositive();
        assertThat(cereri.countByStatus(StatusCerere.ALOCATA)).isPositive();
        assertThat(cereri.countByStatus(StatusCerere.IN_LIVRARE)).isPositive();
        assertThat(cereri.countByStatus(StatusCerere.REZOLVATA)).isPositive();
    }

    @Test
    void conturileDeTestAuParoleCriptateCunoscute() {
        Utilizator admin = utilizatori.findByEmail("admin@resq.ro").orElseThrow();

        assertThat(admin.getRol()).isEqualTo(Rol.ADMIN);
        assertThat(admin.verificaParola(DataInitializer.PAROLA_ADMIN, encoder)).isTrue();
        assertThat(admin.verificaParola("gresita", encoder)).isFalse();
    }

    @Test
    @Transactional
    void codulDeConfirmareSeSalveazaDoarCriptat() {
        cereri.findAll().forEach(c -> {
            assertThat(c.getCodConfirmare()).isNotEqualTo(DataInitializer.COD_CONFIRMARE_TEST);
            assertThat(encoder.matches(DataInitializer.COD_CONFIRMARE_TEST, c.getCodConfirmare())).isTrue();
            assertThat(c.getCodUrmarire()).matches("RQ-[2-9A-HJ-NP-Z]{5}");
        });
    }

    @Test
    void rulareRepetataNuDubleazaDatele() {
        long inainte = cereri.count();

        initializer.run();

        assertThat(cereri.count()).isEqualTo(inainte);
        assertThat(utilizatori.count()).isEqualTo(12);
    }
}
