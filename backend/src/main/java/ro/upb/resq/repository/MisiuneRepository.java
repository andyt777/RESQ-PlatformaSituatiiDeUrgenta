package ro.upb.resq.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ro.upb.resq.model.entity.Misiune;
import ro.upb.resq.model.enums.StatusMisiune;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MisiuneRepository extends JpaRepository<Misiune, Long> {

    Optional<Misiune> findByCerereId(Long cerereId);

    List<Misiune> findByVoluntarId(Long voluntarId);

    long countByVoluntarIdAndStatusIn(Long voluntarId, Collection<StatusMisiune> statusuri);

    /** Misiunile unui voluntar, cu cererea și adăpostul încărcate; cele mai noi primele. */
    @Query("select m from Misiune m join fetch m.cerere join fetch m.adapost "
            + "join fetch m.voluntar v join fetch v.utilizator where v.id = :voluntarId order by m.dataStart desc")
    List<Misiune> findDetaliatePentruVoluntar(@Param("voluntarId") Long voluntarId);

    /** Blochează misiunea: încercările de cod simultane nu pot depăși limita. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Misiune m where m.id = :id")
    Optional<Misiune> findByIdPentruActualizare(@Param("id") Long id);
}
