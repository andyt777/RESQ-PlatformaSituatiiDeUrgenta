package ro.upb.resq.security;

import org.springframework.stereotype.Component;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.enums.Rol;
import ro.upb.resq.repository.UtilizatorRepository;

/**
 * Furnizează utilizatorul care face acțiunea curentă (responsabilul unei mișcări de stoc,
 * autorul unei intrări de audit).
 *
 * TEMPORAR (Etapa 2): autentificarea JWT nu există încă, așa că se întoarce primul
 * coordonator din bază. În Etapa 3 implementarea citește utilizatorul din contextul
 * Spring Security; codul care o folosește nu se schimbă.
 */
@Component
public class UtilizatorCurent {

    private final UtilizatorRepository utilizatori;

    public UtilizatorCurent(UtilizatorRepository utilizatori) {
        this.utilizatori = utilizatori;
    }

    public Utilizator obtine() {
        return utilizatori.findFirstByRolOrderByIdAsc(Rol.COORDONATOR)
                .orElseThrow(() -> new IllegalStateException("Nu există niciun coordonator în bază."));
    }
}
