package ro.upb.resq.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import ro.upb.resq.model.entity.JurnalAudit;

import java.util.List;
import java.util.Optional;

/**
 * Jurnalul de audit. Aplicația doar adaugă și citește intrări; nu există
 * endpoint-uri sau servicii care să le modifice ori să le șteargă.
 */
public interface JurnalAuditRepository extends JpaRepository<JurnalAudit, Long>,
        JpaSpecificationExecutor<JurnalAudit> {

    @Override
    @EntityGraph(attributePaths = "utilizator")
    Page<JurnalAudit> findAll(Specification<JurnalAudit> specificatie, Pageable pagina);

    Optional<JurnalAudit> findTopByOrderByIdDesc();

    @EntityGraph(attributePaths = "utilizator")
    List<JurnalAudit> findAllByOrderByIdAsc();
}
