package ro.upb.resq.repository;

import org.springframework.data.jpa.domain.Specification;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.enums.NivelUrgenta;
import ro.upb.resq.model.enums.StatusCerere;

import java.util.Arrays;
import java.util.Collection;

/**
 * Condițiile opționale ale cozii. Un filtru lipsă (null) nu adaugă nicio condiție,
 * deci nu trimitem parametri null în SQL.
 */
public final class CerereSpecificatii {

    private CerereSpecificatii() {
    }

    public static Specification<CerereAjutor> active() {
        Collection<StatusCerere> active = Arrays.stream(StatusCerere.values()).filter(StatusCerere::esteActiva).toList();
        return (cerere, interogare, cb) -> cerere.get("status").in(active);
    }

    public static Specification<CerereAjutor> dinJudet(String codJudet) {
        return (cerere, interogare, cb) -> codJudet == null
                ? null
                : cb.equal(cerere.get("judet").get("cod"), codJudet);
    }

    public static Specification<CerereAjutor> cuNivel(NivelUrgenta nivel) {
        return (cerere, interogare, cb) -> nivel == null ? null : cb.equal(cerere.get("nivelUrgenta"), nivel);
    }
}
