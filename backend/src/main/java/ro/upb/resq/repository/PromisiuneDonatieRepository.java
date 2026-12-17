package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ro.upb.resq.model.entity.PromisiuneDonatie;

import java.time.LocalDateTime;
import java.util.List;

public interface PromisiuneDonatieRepository extends JpaRepository<PromisiuneDonatie, Long> {

    @Query("SELECT p FROM PromisiuneDonatie p JOIN FETCH p.adapost JOIN FETCH p.resursa ORDER BY p.intervalStart ASC")
    List<PromisiuneDonatie> gasesteToate();

    @Query("""
            SELECT COUNT(p) FROM PromisiuneDonatie p
            WHERE p.adapost.id = :adapostId AND p.stare <> 'ANULATA'
              AND p.intervalStart < :sfarsit AND p.intervalSfarsit > :start
            """)
    long numaraSuprapuneriInterval(@Param("adapostId") Long adapostId,
                                   @Param("start") LocalDateTime start,
                                   @Param("sfarsit") LocalDateTime sfarsit);
}
