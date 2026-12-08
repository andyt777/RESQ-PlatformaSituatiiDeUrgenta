package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.upb.resq.model.entity.ActiuneOffline;

import java.util.Optional;

public interface ActiuneOfflineRepository extends JpaRepository<ActiuneOffline, Long> {

    Optional<ActiuneOffline> findByVoluntarIdAndCodActiune(Long voluntarId, String codActiune);
}
