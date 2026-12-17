package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.upb.resq.model.entity.AbonamentPush;

import java.util.List;
import java.util.Optional;

public interface AbonamentPushRepository extends JpaRepository<AbonamentPush, Long> {

    List<AbonamentPush> findByUtilizatorId(Long utilizatorId);

    Optional<AbonamentPush> findByEndpoint(String endpoint);

    long deleteByUtilizatorIdAndEndpoint(Long utilizatorId, String endpoint);
}
