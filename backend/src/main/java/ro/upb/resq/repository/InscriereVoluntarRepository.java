package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import ro.upb.resq.model.entity.InscriereVoluntar;
import ro.upb.resq.model.enums.StareInscriere;

import java.util.List;
import java.util.Optional;

public interface InscriereVoluntarRepository extends JpaRepository<InscriereVoluntar, Long> {

    @EntityGraph(attributePaths = {"judet", "decisaDe"})
    List<InscriereVoluntar> findAllByOrderByCreataLaDesc();

    @EntityGraph(attributePaths = {"judet", "decisaDe"})
    List<InscriereVoluntar> findByStareOrderByCreataLaDesc(StareInscriere stare);

    @EntityGraph(attributePaths = {"judet", "decisaDe"})
    Optional<InscriereVoluntar> findWithDetaliiById(Long id);

    boolean existsByEmailIgnoreCaseAndStare(String email, StareInscriere stare);
}
