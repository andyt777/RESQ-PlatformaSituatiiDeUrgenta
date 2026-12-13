package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ro.upb.resq.model.entity.ActiuneOffline;

import java.time.LocalDateTime;
import java.util.Optional;

public interface ActiuneOfflineRepository extends JpaRepository<ActiuneOffline, Long> {

    Optional<ActiuneOffline> findByVoluntarIdAndCodActiune(Long voluntarId, String codActiune);

    /** Curățenia periodică: evidențele mai vechi decât limita nu mai sunt necesare pentru retrimiteri. */
    @Modifying
    @Query("delete from ActiuneOffline a where a.procesataLa < :limita")
    int stergeProcesateInainte(@Param("limita") LocalDateTime limita);
}
