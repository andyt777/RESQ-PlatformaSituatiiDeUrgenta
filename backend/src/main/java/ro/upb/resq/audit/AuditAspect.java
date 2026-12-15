package ro.upb.resq.audit;

import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import ro.upb.resq.model.dto.AdapostDto;
import ro.upb.resq.model.dto.UtilizatorDto;
import ro.upb.resq.security.UtilizatorAutentificat;
import ro.upb.resq.security.UtilizatorCurent;
import ro.upb.resq.service.AuditService;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Aspect AOP care scrie automat în jurnalul de audit după finalizarea cu succes a unei metode
 * adnotate cu {@link Auditat}. Rulează cu @Order(200), în interiorul tranzacției (@Order(100)),
 * astfel încât intrarea de audit se comite atomic cu operația auditată.
 */
@Aspect
@Component
@Order(200)
public class AuditAspect {

    private final AuditService auditService;
    private final UtilizatorCurent utilizatorCurent;

    public AuditAspect(AuditService auditService, UtilizatorCurent utilizatorCurent) {
        this.auditService = auditService;
        this.utilizatorCurent = utilizatorCurent;
    }

    @AfterReturning(pointcut = "@annotation(auditat)", returning = "rezultat")
    public void inregistreazaDupaSucces(Auditat auditat, Object rezultat) {
        Long entitateId = extrageId(auditat, rezultat);
        Map<String, Object> detalii = extrageDetalii(auditat, rezultat);
        auditService.inregistreaza(auditat.actiune(), auditat.entitate(), entitateId, detalii);
    }

    private Long extrageId(Auditat auditat, Object rezultat) {
        if (auditat.tintaUtilizatorCurent()) {
            return utilizatorCurent.identitate().map(UtilizatorAutentificat::id).orElse(null);
        }
        return switch (rezultat) {
            case AdapostDto a -> a.getId();
            case UtilizatorDto u -> u.getId();
            case null, default -> null;
        };
    }

    private static Map<String, Object> extrageDetalii(Auditat auditat, Object rezultat) {
        Map<String, Object> detalii = new LinkedHashMap<>();
        if (!auditat.operatie().isBlank()) {
            detalii.put("operatie", auditat.operatie());
        }
        switch (rezultat) {
            case AdapostDto a -> {
                detalii.put("nume", a.getNume());
                detalii.put("judet", a.getJudetCod());
                detalii.put("capacitate", a.getCapacitate());
            }
            case UtilizatorDto u -> {
                detalii.put("email", u.getEmail());
                detalii.put("rol", u.getRol());
            }
            case null, default -> {
                // Fără detalii suplimentare (ex. DECONECTARE pe metodă void)
            }
        }
        return detalii;
    }
}
