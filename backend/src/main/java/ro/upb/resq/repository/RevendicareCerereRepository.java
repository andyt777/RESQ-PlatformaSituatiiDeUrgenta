package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ro.upb.resq.model.entity.RevendicareCerere;
import ro.upb.resq.model.enums.StareRevendicare;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface RevendicareCerereRepository extends JpaRepository<RevendicareCerere, Long> {

    @Query("SELECT r FROM RevendicareCerere r JOIN FETCH r.cerere c JOIN FETCH c.judet JOIN FETCH r.organizatie JOIN FETCH r.utilizator ORDER BY r.revendicataLa DESC")
    List<RevendicareCerere> gasesteToate();

    Optional<RevendicareCerere> findFirstByCerereIdAndStareIn(Long cerereId, List<StareRevendicare> stari);

    @Query("SELECT r FROM RevendicareCerere r WHERE r.stare = 'ACTIVA' AND r.expiraLa < :acum")
    List<RevendicareCerere> gasesteExpirate(@Param("acum") LocalDateTime acum);
}
