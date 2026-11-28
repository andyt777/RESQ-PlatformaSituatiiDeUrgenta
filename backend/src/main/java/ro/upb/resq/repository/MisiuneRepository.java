package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.upb.resq.model.entity.Misiune;
import ro.upb.resq.model.enums.StatusMisiune;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MisiuneRepository extends JpaRepository<Misiune, Long> {

    Optional<Misiune> findByCerereId(Long cerereId);

    List<Misiune> findByVoluntarId(Long voluntarId);

    long countByVoluntarIdAndStatusIn(Long voluntarId, Collection<StatusMisiune> statusuri);
}
