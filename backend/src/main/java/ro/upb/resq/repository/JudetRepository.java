package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ro.upb.resq.model.entity.Judet;

import java.util.List;
import java.util.Optional;

public interface JudetRepository extends JpaRepository<Judet, Long> {

    Optional<Judet> findByCod(String cod);

    Optional<Judet> findByCodIgnoreCase(String cod);

    /** Județele vecine din tabela statică {@code judet_vecin} (Plan B — Etapa 3). */
    @Query(value = "SELECT j.* FROM judet j INNER JOIN judet_vecin jv ON j.id = jv.vecin_id WHERE jv.judet_id = :judetId ORDER BY j.cod",
            nativeQuery = true)
    List<Judet> findVecini(@Param("judetId") Long judetId);
}
