package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import ro.upb.resq.model.entity.Incident;
import ro.upb.resq.model.enums.StareIncident;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface IncidentRepository extends JpaRepository<Incident, Long> {

    @EntityGraph(attributePaths = {"judet", "creatDe"})
    List<Incident> findAllByOrderByInceputDesc();

    @EntityGraph(attributePaths = {"judet", "creatDe"})
    List<Incident> findByJudetCodInOrderByInceputDesc(Collection<String> coduriJudete);

    @EntityGraph(attributePaths = {"judet", "creatDe"})
    List<Incident> findByJudetCodAndStareOrderByInceputDesc(String judetCod, StareIncident stare);

    @EntityGraph(attributePaths = {"judet", "creatDe"})
    Optional<Incident> findCuDetaliiById(Long id);
}
