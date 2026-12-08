package ro.upb.resq.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.enums.StatusCerere;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CerereAjutorRepository extends JpaRepository<CerereAjutor, Long>,
        JpaSpecificationExecutor<CerereAjutor> {

    Optional<CerereAjutor> findByCodUrmarire(String codUrmarire);

    boolean existsByCodUrmarire(String codUrmarire);

    List<CerereAjutor> findByStatus(StatusCerere status);

    List<CerereAjutor> findByJudetIdAndStatus(Long judetId, StatusCerere status);

    long countByStatus(StatusCerere status);

    long countByJudetIdAndStatusIn(Long judetId, Collection<StatusCerere> statusuri);

    /** Filtrele cozii (județ, nivel, status), cu județul încărcat în aceeași interogare. */
    @Override
    @EntityGraph(attributePaths = "judet")
    List<CerereAjutor> findAll(Specification<CerereAjutor> specificatie);

    /** Blochează cererea până la finalul tranzacției: doi coordonatori nu o pot aloca simultan. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from CerereAjutor c where c.id = :id")
    Optional<CerereAjutor> findByIdPentruActualizare(@Param("id") Long id);

    /** Cererile create într-un interval (opțional filtrate pe județ), pentru rapoarte (SPEC 6.9). */
    @Query("select c from CerereAjutor c join fetch c.judet "
            + "where (:judetCod is null or upper(c.judet.cod) = :judetCod) "
            + "and c.dataCreare >= :de and c.dataCreare < :panaExclusiv "
            + "order by c.dataCreare desc")
    List<CerereAjutor> findPentruRaport(@Param("judetCod") String judetCod,
                                        @Param("de") LocalDateTime de,
                                        @Param("panaExclusiv") LocalDateTime panaExclusiv);
}
