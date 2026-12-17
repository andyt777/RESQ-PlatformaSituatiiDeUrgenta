package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import ro.upb.resq.model.entity.FeedbackSugestie;
import ro.upb.resq.model.enums.TipSugestieFeedback;

import java.util.List;

public interface FeedbackSugestieRepository extends JpaRepository<FeedbackSugestie, Long> {

    @EntityGraph(attributePaths = {"utilizator"})
    List<FeedbackSugestie> findTop100ByOrderByCreatLaDesc();

    long countByTipSugestieAndUtilTrue(TipSugestieFeedback tip);

    long countByTipSugestieAndUtilFalse(TipSugestieFeedback tip);
}
