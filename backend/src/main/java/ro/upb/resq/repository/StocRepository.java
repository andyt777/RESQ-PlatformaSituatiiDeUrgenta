package ro.upb.resq.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ro.upb.resq.model.entity.Stoc;

import java.util.List;
import java.util.Optional;

public interface StocRepository extends JpaRepository<Stoc, Long> {

    /** Stocurile unui adăpost, cu resursa încărcată în aceeași interogare (fără N+1). */
    @Query("select s from Stoc s join fetch s.resursa where s.adapost.id = :adapostId order by s.resursa.id")
    List<Stoc> findByAdapostId(@Param("adapostId") Long adapostId);

    Optional<Stoc> findByAdapostIdAndResursaId(Long adapostId, Long resursaId);

    /**
     * Citește stocul blocând rândul (SELECT ... FOR UPDATE) până la finalul tranzacției,
     * ca două ieșiri simultane să nu scadă de două ori din aceeași cantitate.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Stoc s where s.id = :id")
    Optional<Stoc> findByIdPentruActualizare(@Param("id") Long id);
}
