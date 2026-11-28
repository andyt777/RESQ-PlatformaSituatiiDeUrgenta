package ro.upb.resq.model.entity;

import org.junit.jupiter.api.Test;
import ro.upb.resq.config.PragImplicit;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Polimorfism: aceeași interfață Resursa, reguli diferite în subclase. */
class ResursaTest {

    @Test
    void fiecareSubclasaAreProprialPragImplicit() {
        assertThat(new Apa("Apă", "litri").getPragAlerta()).isEqualTo(PragImplicit.APA);
        assertThat(new Aliment("Conserve", "buc", LocalDate.now()).getPragAlerta()).isEqualTo(PragImplicit.ALIMENT);
        assertThat(new Medicament("Paracetamol", "cutii", LocalDate.now()).getPragAlerta())
                .isEqualTo(PragImplicit.MEDICAMENT);
        assertThat(new ArticolIgiena("Pătură", "buc").getPragAlerta()).isEqualTo(PragImplicit.ARTICOL_IGIENA);
    }

    @Test
    void pragulExplicitSuprascriePragulImplicit() {
        assertThat(new Apa("Apă", "litri", 50).getPragAlerta()).isEqualTo(50);
    }

    @Test
    void doarAlimenteleSiMedicamenteleSuntPerisabile() {
        List<Resursa> resurse = List.of(
                new Apa("Apă", "litri"),
                new Aliment("Conserve", "buc", LocalDate.now()),
                new Medicament("Paracetamol", "cutii", LocalDate.now()),
                new ArticolIgiena("Pătură", "buc"));

        assertThat(resurse).extracting(Resursa::estePerisabila)
                .containsExactly(false, true, true, false);
    }

    @Test
    void resursaExpirataNuPoateFiAlocata() {
        Resursa expirata = new Aliment("Pâine", "buc", LocalDate.now().minusDays(1));
        Resursa valabila = new Medicament("Trusă", "buc", LocalDate.now().plusDays(30));
        Alocabil apa = new Apa("Apă", "litri");

        assertThat(expirata.poateFiAlocat()).isFalse();
        assertThat(valabila.poateFiAlocat()).isTrue();
        assertThat(apa.poateFiAlocat()).isTrue();
    }

    @Test
    void stoculSubPragFolosestePragulResursei() {
        Resursa apa = new Apa("Apă", "litri", 100);

        assertThat(apa.esteSubPrag(99)).isTrue();
        assertThat(apa.esteSubPrag(100)).isFalse();
    }
}
