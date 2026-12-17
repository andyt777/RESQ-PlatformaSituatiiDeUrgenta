package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import ro.upb.resq.model.entity.RaportPostIncident;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RaportPostIncidentRepository extends JpaRepository<RaportPostIncident, Long> {

    @EntityGraph(attributePaths = {"incident", "judet", "creatDe"})
    Optional<RaportPostIncident> findByIncidentId(Long incidentId);

    @EntityGraph(attributePaths = {"incident", "judet", "creatDe"})
    List<RaportPostIncident> findByExpiraLaAfterOrderByCreatLaDesc(LocalDateTime acum);

    @EntityGraph(attributePaths = {"incident", "judet", "creatDe"})
    List<RaportPostIncident> findByJudetCodInAndExpiraLaAfterOrderByCreatLaDesc(
            Collection<String> coduriJudet, LocalDateTime acum);

    long deleteByExpiraLaBefore(LocalDateTime acum);
}
