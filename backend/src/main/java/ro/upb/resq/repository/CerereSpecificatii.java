package ro.upb.resq.repository;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.ResursaCeruta;
import ro.upb.resq.model.enums.NivelUrgenta;
import ro.upb.resq.model.enums.StareVerificare;
import ro.upb.resq.model.enums.StatusCerere;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

/**
 * Condițiile opționale ale cozii și hărții incidentelor. Un filtru lipsă (null)
 * nu adaugă nicio condiție, deci nu trimitem parametri null în SQL.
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

    /**
     * Scoping pe județele permise coordonatorului:
     * null = acces neîngrădit (ADMIN), colecție goală = implicit închis (0 rezultate).
     */
    public static Specification<CerereAjutor> dinJudete(Collection<String> coduriJudete) {
        return (cerere, interogare, cb) -> {
            if (coduriJudete == null) {
                return null;
            }
            if (coduriJudete.isEmpty()) {
                return cb.disjunction();
            }
            return cerere.get("judet").get("cod").in(coduriJudete);
        };
    }

    public static Specification<CerereAjutor> cuNivel(NivelUrgenta nivel) {
        return (cerere, interogare, cb) -> nivel == null ? null : cb.equal(cerere.get("nivelUrgenta"), nivel);
    }

    public static Specification<CerereAjutor> cuStatus(StatusCerere status) {
        return (cerere, interogare, cb) -> status == null ? null : cb.equal(cerere.get("status"), status);
    }

    public static Specification<CerereAjutor> cuStareVerificare(StareVerificare stare) {
        return (cerere, interogare, cb) -> stare == null ? null : cb.equal(cerere.get("stareVerificare"), stare);
    }

    public static Specification<CerereAjutor> dinIncident(Long incidentId) {
        return (cerere, interogare, cb) -> incidentId == null
                ? null
                : cb.equal(cerere.get("incident").get("id"), incidentId);
    }

    public static Specification<CerereAjutor> cuResursa(Long resursaId) {
        return (cerere, interogare, cb) -> {
            if (resursaId == null) {
                return null;
            }
            if (interogare != null) {
                interogare.distinct(true);
            }
            Join<CerereAjutor, ResursaCeruta> join = cerere.join("resurseCerute");
            return cb.equal(join.get("resursa").get("id"), resursaId);
        };
    }

    public static Specification<CerereAjutor> createInInterval(LocalDateTime de, LocalDateTime panaExclusiv) {
        return (cerere, interogare, cb) -> {
            List<Predicate> conditii = new ArrayList<>();
            if (de != null) {
                conditii.add(cb.greaterThanOrEqualTo(cerere.get("dataCreare"), de));
            }
            if (panaExclusiv != null) {
                conditii.add(cb.lessThan(cerere.get("dataCreare"), panaExclusiv));
            }
            return conditii.isEmpty() ? null : cb.and(conditii.toArray(Predicate[]::new));
        };
    }
}
