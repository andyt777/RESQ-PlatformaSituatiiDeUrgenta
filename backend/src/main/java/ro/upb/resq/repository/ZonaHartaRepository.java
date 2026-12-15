package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import ro.upb.resq.model.entity.ZonaHarta;

import java.util.List;
import java.util.Optional;

public interface ZonaHartaRepository extends JpaRepository<ZonaHarta, Long> {

    List<ZonaHarta> findByIncidentIdOrderByCreataLaDesc(Long incidentId);

    @EntityGraph(attributePaths = {"incident", "incident.judet"})
    Optional<ZonaHarta> findCuIncidentById(Long id);
}
