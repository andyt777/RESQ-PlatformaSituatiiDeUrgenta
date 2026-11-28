package ro.upb.resq.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.repository.UtilizatorRepository;

import java.util.Optional;

/**
 * Utilizatorul care face acțiunea curentă, luat din contextul Spring Security
 * (completat de JwtFiltru). Folosit pentru responsabilul mișcărilor de stoc și pentru audit.
 */
@Component
public class UtilizatorCurent {

    private final UtilizatorRepository utilizatori;

    public UtilizatorCurent(UtilizatorRepository utilizatori) {
        this.utilizatori = utilizatori;
    }

    /** Identitatea din token, fără acces la bază; gol pentru cereri publice sau joburi programate. */
    public Optional<UtilizatorAutentificat> identitate() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UtilizatorAutentificat utilizator) {
            return Optional.of(utilizator);
        }
        return Optional.empty();
    }

    /** Entitatea utilizatorului logat; gol dacă nu e nimeni logat. */
    public Optional<Utilizator> obtineOptional() {
        return identitate().flatMap(u -> utilizatori.findById(u.id()));
    }

    /** Entitatea utilizatorului logat; eroare dacă acțiunea cere un utilizator și nu există. */
    public Utilizator obtine() {
        return obtineOptional()
                .orElseThrow(() -> new IllegalStateException("Acțiunea cere un utilizator autentificat."));
    }

    public Long id() {
        return identitate().map(UtilizatorAutentificat::id)
                .orElseThrow(() -> new IllegalStateException("Acțiunea cere un utilizator autentificat."));
    }
}
