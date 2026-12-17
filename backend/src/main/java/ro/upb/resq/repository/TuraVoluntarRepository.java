package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import ro.upb.resq.model.entity.TuraVoluntar;

import java.util.List;
import java.util.Optional;

public interface TuraVoluntarRepository extends JpaRepository<TuraVoluntar, Long> {

    @EntityGraph(attributePaths = {"voluntar", "voluntar.utilizator", "voluntar.judet"})
    Optional<TuraVoluntar> findFirstByVoluntarIdAndActivaTrueOrderByDataStartDesc(Long voluntarId);

    @EntityGraph(attributePaths = {"voluntar", "voluntar.utilizator", "voluntar.judet"})
    List<TuraVoluntar> findByActivaTrue();

    List<TuraVoluntar> findTop10ByVoluntarIdOrderByDataStartDesc(Long voluntarId);
}
