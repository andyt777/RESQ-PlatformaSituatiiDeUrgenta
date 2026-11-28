package ro.upb.resq;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.enums.NivelUrgenta;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.JudetRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * @Version în acțiune: o copie citită ÎNAINTE de o modificare concurentă nu mai poate fi
 * salvată peste ea (altfel statusul ALOCATA ar fi suprascris cu NOUA).
 */
@SpringBootTest
@ActiveProfiles("test")
class VersiuneOptimistaTest {

    @Autowired private CerereAjutorRepository cereri;
    @Autowired private JudetRepository judete;
    @Autowired private TransactionTemplate tranzactie;

    @Test
    void salvareaUneiCopiiVechiEsteRefuzata() {
        CerereAjutor salvata = cereri.save(new CerereAjutor("RQ-V2222", "h", "descriere de test", "adresă",
                45.4, 28.0, NivelUrgenta.MEDIU, judete.findByCod("GL").orElseThrow()));
        CerereAjutor copieVeche = cereri.findById(salvata.getId()).orElseThrow(); // versiunea 0, detașată

        // Între timp, altcineva alocă cererea (versiunea devine 1).
        tranzactie.executeWithoutResult(t -> cereri.findById(salvata.getId()).orElseThrow()
                .setStatus(StatusCerere.ALOCATA));

        copieVeche.setNivelUrgenta(NivelUrgenta.CRITIC);
        assertThatThrownBy(() -> cereri.save(copieVeche)).isInstanceOf(ObjectOptimisticLockingFailureException.class);

        CerereAjutor dinBaza = cereri.findById(salvata.getId()).orElseThrow();
        assertThat(dinBaza.getStatus()).isEqualTo(StatusCerere.ALOCATA);
        assertThat(dinBaza.getNivelUrgenta()).isEqualTo(NivelUrgenta.MEDIU);
        assertThat(dinBaza.getVersiune()).isEqualTo(1);
    }
}
