package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.upb.resq.model.entity.OrganizatiePartener;

import java.util.List;
import java.util.Optional;

public interface OrganizatiePartenerRepository extends JpaRepository<OrganizatiePartener, Long> {
    Optional<OrganizatiePartener> findByUtilizatorId(Long utilizatorId);
    Optional<OrganizatiePartener> findByNumeIgnoreCase(String nume);
    List<OrganizatiePartener> findByActivaTrueOrderByNumeAsc();
}
