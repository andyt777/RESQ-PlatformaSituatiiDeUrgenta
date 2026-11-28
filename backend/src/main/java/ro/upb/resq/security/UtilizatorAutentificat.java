package ro.upb.resq.security;

import ro.upb.resq.model.enums.Rol;

import java.io.Serial;
import java.io.Serializable;

/**
 * Identitatea extrasă dintr-un JWT valid, pusă în contextul Spring Security.
 * Nu conține parola și nu se încarcă din bază la fiecare cerere (aplicație stateless).
 */
public record UtilizatorAutentificat(Long id, String email, Rol rol) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** Numele autorității Spring Security, ex. „ROLE_COORDONATOR” (folosit de @PreAuthorize hasRole). */
    public String autoritate() {
        return "ROLE_" + rol.name();
    }
}
