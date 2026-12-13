package ro.upb.resq.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ro.upb.resq.model.entity.Stoc;
import ro.upb.resq.repository.raport.StocPeJudet;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface StocRepository extends JpaRepository<Stoc, Long> {

    /** Stocurile unui adăpost, cu resursa și adăpostul încărcate în aceeași interogare (fără N+1). */
    @Query("select s from Stoc s join fetch s.resursa join fetch s.adapost where s.adapost.id = :adapostId order by s.resursa.id")
    List<Stoc> findByAdapostId(@Param("adapostId") Long adapostId);

    /** Toate stocurile cu resursă și adăpost, pentru jobul orar de prognoză ML. */
    @Query("select s from Stoc s join fetch s.resursa join fetch s.adapost")
    List<Stoc> findToateCuDetalii();

    /** Toate stocurile din adăposturile unui județ: o singură interogare pentru alocare. */
    @Query("select s from Stoc s join fetch s.resursa join fetch s.adapost a where a.judet.id = :judetId")
    List<Stoc> findDinJudet(@Param("judetId") Long judetId);

    /** Stocul curent însumat pe județ (opțional doar județul cerut), pentru rapoarte (SPEC 6.9). */
    @Query("select new ro.upb.resq.repository.raport.StocPeJudet(j.cod, sum(s.cantitate)) "
            + "from Stoc s join s.adapost a join a.judet j "
            + "where (:judetCod is null or j.cod = :judetCod) "
            + "group by j.cod")
    List<StocPeJudet> totalPeJudetPentruRaport(@Param("judetCod") String judetCod);

    Optional<Stoc> findByAdapostIdAndResursaId(Long adapostId, Long resursaId);

    /**
     * Citește stocul blocând rândul (SELECT ... FOR UPDATE) până la finalul tranzacției,
     * ca două ieșiri simultane să nu scadă de două ori din aceeași cantitate.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Stoc s where s.id = :id")
    Optional<Stoc> findByIdPentruActualizare(@Param("id") Long id);

    /**
     * Blochează stocurile cerute dintr-un adăpost, mereu în ordinea id-ului:
     * două alocări care ating aceleași stocuri le blochează în aceeași ordine, deci nu apare deadlock.
     * Fără join fetch: FOR UPDATE ar bloca și rândurile din „resursa”, comune tuturor adăposturilor.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Stoc s where s.adapost.id = :adapostId and s.resursa.id in :resursaIds order by s.id")
    List<Stoc> findPentruActualizare(@Param("adapostId") Long adapostId,
                                     @Param("resursaIds") Collection<Long> resursaIds);
}
