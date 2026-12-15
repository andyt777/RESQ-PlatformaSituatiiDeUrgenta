package ro.upb.resq.audit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import ro.upb.resq.exception.AdapostPlinException;
import ro.upb.resq.model.dto.AdapostDto;
import ro.upb.resq.model.dto.AdapostRequest;
import ro.upb.resq.model.enums.TipActiune;
import ro.upb.resq.repository.JurnalAuditRepository;
import ro.upb.resq.service.AdapostService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifică aspectul AOP {@link AuditAspect} pentru metodele marcate cu {@link Auditat}:
 * intrarea de audit se scrie atomic la succes și nu rămâne în bază dacă metoda aruncă excepție.
 */
@SpringBootTest
@ActiveProfiles("test")
class AuditAspectTest {

    @Autowired
    private AdapostService adapostService;

    @Autowired
    private JurnalAuditRepository jurnalAudit;

    @Test
    void adnotareaAuditatInregistreazaLaSuccesSiFaceRollbackLaEroare() {
        long inainte = jurnalAudit.count();

        AdapostRequest invalid = new AdapostRequest();
        invalid.setNume("Adăpost Supraplin");
        invalid.setAdresa("Str. Test nr. 1");
        invalid.setLatitudine(45.43);
        invalid.setLongitudine(28.05);
        invalid.setCapacitate(10);
        invalid.setOcupare(50);
        invalid.setJudetCod("GL");

        assertThatThrownBy(() -> adapostService.creeaza(invalid))
                .isInstanceOf(AdapostPlinException.class);
        assertThat(jurnalAudit.count()).isEqualTo(inainte);

        AdapostRequest valid = new AdapostRequest();
        valid.setNume("Adăpost Audit AOP");
        valid.setAdresa("Str. Test nr. 2");
        valid.setLatitudine(45.44);
        valid.setLongitudine(28.04);
        valid.setCapacitate(80);
        valid.setOcupare(10);
        valid.setJudetCod("GL");

        AdapostDto creat = adapostService.creeaza(valid);

        assertThat(jurnalAudit.count()).isEqualTo(inainte + 1);
        assertThat(jurnalAudit.findAll())
                .anySatisfy(j -> {
                    assertThat(j.getActiune()).isEqualTo(TipActiune.CREARE_ADAPOST);
                    assertThat(j.getEntitate()).isEqualTo("Adapost");
                    assertThat(j.getEntitateId()).isEqualTo(creat.getId());
                    assertThat(j.getDetalii()).contains("Adăpost Audit AOP").contains("GL");
                });
    }
}
