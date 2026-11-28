package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.upb.resq.model.entity.Stoc;

import java.util.List;
import java.util.Optional;

public interface StocRepository extends JpaRepository<Stoc, Long> {

    List<Stoc> findByAdapostId(Long adapostId);

    Optional<Stoc> findByAdapostIdAndResursaId(Long adapostId, Long resursaId);
}
