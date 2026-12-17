package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import ro.upb.resq.model.entity.InstructiuneCetatean;
import ro.upb.resq.model.enums.CategorieInstructiune;

import java.util.List;
import java.util.Optional;

public interface InstructiuneCetateanRepository extends JpaRepository<InstructiuneCetatean, Long> {

    @EntityGraph(attributePaths = {"traduceri"})
    Optional<InstructiuneCetatean> findByCod(String cod);

    @EntityGraph(attributePaths = {"traduceri"})
    List<InstructiuneCetatean> findByActivTrueOrderByTipIncidentAscOrdineAsc();

    @EntityGraph(attributePaths = {"traduceri"})
    List<InstructiuneCetatean> findByActivTrueAndTipIncidentInOrderByOrdineAsc(List<String> tipuri);

    @EntityGraph(attributePaths = {"traduceri"})
    List<InstructiuneCetatean> findByActivTrueAndCategorieOrderByOrdineAsc(CategorieInstructiune categorie);
}
