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
import ro.upb.resq.repository.raport.IntervalRezolvare;
import ro.upb.resq.repository.raport.NumarPeNivel;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CerereAjutorRepository extends JpaRepository<CerereAjutor, Long>,
        JpaSpecificationExecutor<CerereAjutor> {

    @Override
    @EntityGraph(attributePaths = {"judet", "incident"})
    Optional<CerereAjutor> findById(Long id);

    Optional<CerereAjutor> findByCodUrmarire(String codUrmarire);

    boolean existsByCodUrmarire(String codUrmarire);

    List<CerereAjutor> findByStatus(StatusCerere status);

    List<CerereAjutor> findByJudetIdAndStatus(Long judetId, StatusCerere status);

    long countByStatus(StatusCerere status);

    long countByJudetIdAndStatusIn(Long judetId, Collection<StatusCerere> statusuri);

    /** Filtrele cozii și ale hărții, cu județul și incidentul încărcate în aceeași interogare. */
    @Override
    @EntityGraph(attributePaths = {"judet", "incident"})
    List<CerereAjutor> findAll(Specification<CerereAjutor> specificatie);

    List<CerereAjutor> findByIncidentId(Long incidentId);

    long countByIncidentId(Long incidentId);

    List<CerereAjutor> findByJudetCodAndIncidentIsNullAndStatusIn(String judetCod, Collection<StatusCerere> statusuri);

    List<CerereAjutor> findByJudetCodAndDataCreareGreaterThanEqual(String judetCod, LocalDateTime de);

    /** Blochează cererea până la finalul tranzacției: doi coordonatori nu o pot aloca simultan. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from CerereAjutor c where c.id = :id")
    Optional<CerereAjutor> findByIdPentruActualizare(@Param("id") Long id);

    /**
     * Cererile PRIMITE în perioadă, numărate pe nivel de urgență (agregare în bază, SPEC 6.9).
     * Codurile de județ sunt salvate cu majuscule; apelantul normalizează parametrul.
     */
    @Query("select new ro.upb.resq.repository.raport.NumarPeNivel(c.nivelUrgenta, count(c)) "
            + "from CerereAjutor c "
            + "where (:judetCod is null or c.judet.cod = :judetCod) "
            + "and c.dataCreare >= :de and c.dataCreare < :panaExclusiv "
            + "group by c.nivelUrgenta")
    List<NumarPeNivel> numarPeNivelPentruRaport(@Param("judetCod") String judetCod,
                                                @Param("de") LocalDateTime de,
                                                @Param("panaExclusiv") LocalDateTime panaExclusiv);

    /**
     * Cererile REZOLVATE în perioadă (după data rezolvării, indiferent când au fost create):
     * doar cele două momente, pentru numărul de cereri rezolvate și timpul mediu de rezolvare.
     */
    @Query("select new ro.upb.resq.repository.raport.IntervalRezolvare(c.dataCreare, c.dataRezolvare) "
            + "from CerereAjutor c "
            + "where (:judetCod is null or c.judet.cod = :judetCod) "
            + "and c.status = :status "
            + "and c.dataRezolvare >= :de and c.dataRezolvare < :panaExclusiv")
    List<IntervalRezolvare> intervaleRezolvarePentruRaport(@Param("judetCod") String judetCod,
                                                           @Param("status") StatusCerere status,
                                                           @Param("de") LocalDateTime de,
                                                           @Param("panaExclusiv") LocalDateTime panaExclusiv);

    /** Variantă de raport cu scoping pe județe permise și filtrare opțională pe incident (Etapa 2). */
    @Query("select new ro.upb.resq.repository.raport.NumarPeNivel(c.nivelUrgenta, count(c)) "
            + "from CerereAjutor c "
            + "where (:toateJudetele = true or c.judet.cod in :judetePermise) "
            + "and (:incidentId is null or c.incident.id = :incidentId) "
            + "and c.dataCreare >= :de and c.dataCreare < :panaExclusiv "
            + "group by c.nivelUrgenta")
    List<NumarPeNivel> numarPeNivelPentruRaportCuScoping(@Param("toateJudetele") boolean toateJudetele,
                                                         @Param("judetePermise") Collection<String> judetePermise,
                                                         @Param("incidentId") Long incidentId,
                                                         @Param("de") LocalDateTime de,
                                                         @Param("panaExclusiv") LocalDateTime panaExclusiv);

    @Query("select new ro.upb.resq.repository.raport.IntervalRezolvare(c.dataCreare, c.dataRezolvare) "
            + "from CerereAjutor c "
            + "where (:toateJudetele = true or c.judet.cod in :judetePermise) "
            + "and (:incidentId is null or c.incident.id = :incidentId) "
            + "and c.status = :status "
            + "and c.dataRezolvare >= :de and c.dataRezolvare < :panaExclusiv")
    List<IntervalRezolvare> intervaleRezolvarePentruRaportCuScoping(@Param("toateJudetele") boolean toateJudetele,
                                                                    @Param("judetePermise") Collection<String> judetePermise,
                                                                    @Param("incidentId") Long incidentId,
                                                                    @Param("status") StatusCerere status,
                                                                    @Param("de") LocalDateTime de,
                                                                    @Param("panaExclusiv") LocalDateTime panaExclusiv);
}
