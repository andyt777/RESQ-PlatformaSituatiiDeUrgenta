package ro.upb.resq.security;

import ro.upb.resq.model.enums.Rol;

import java.io.Serial;
import java.io.Serializable;

/**
 * Identitatea extrasă dintr-un JWT valid, pusă în contextul Spring Security.
 * Nu conține parola. versiuneToken se compară cu valoarea din bază (vezi JwtFiltru).
 */
public record UtilizatorAutentificat(Long id, String email, Rol rol, int versiuneToken) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** Pentru contexte fără token (ex. teste, joburi): versiunea inițială. */
    public UtilizatorAutentificat(Long id, String email, Rol rol) {
        this(id, email, rol, 0);
    }

    /** Numele autorității Spring Security, ex. „ROLE_COORDONATOR” (folosit de @PreAuthorize hasRole). */
    public String autoritate() {
        return "ROLE_" + rol.name();
    }
}
