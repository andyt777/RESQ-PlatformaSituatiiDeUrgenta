package ro.upb.resq.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ro.upb.resq.model.entity.Voluntar;

import java.util.List;
import java.util.Optional;

public interface VoluntarRepository extends JpaRepository<Voluntar, Long> {

    Optional<Voluntar> findByUtilizatorId(Long utilizatorId);

    @Query("select v from Voluntar v join fetch v.utilizator where v.judet.id = :judetId and v.disponibil = true")
    List<Voluntar> findByJudetIdAndDisponibilTrue(@Param("judetId") Long judetId);

    long countByJudetIdAndDisponibilTrue(Long judetId);

    /** Blochează voluntarul: nu poate primi două misiuni în alocări simultane. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from Voluntar v where v.id = :id")
    Optional<Voluntar> findByIdPentruActualizare(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from Voluntar v where v.utilizator.id = :utilizatorId")
    Optional<Voluntar> findByUtilizatorIdPentruActualizare(@Param("utilizatorId") Long utilizatorId);

    @Query("select v from Voluntar v join fetch v.utilizator join fetch v.judet")
    List<Voluntar> findToateCuDetalii();

    /**
     * Lista coordonatorului: filtrele opționale (null = fără filtru) se aplică în baza de date.
     * Codurile de județ sunt salvate cu majuscule (V2, NomenclatorService), deci comparația e directă.
     */
    @Query("select v from Voluntar v join fetch v.utilizator u join fetch v.judet j "
            + "where (:judetCod is null or j.cod = :judetCod) "
            + "and (:disponibil is null or v.disponibil = :disponibil) "
            + "order by u.nume, v.id")
    List<Voluntar> findFiltrati(@Param("judetCod") String judetCod, @Param("disponibil") Boolean disponibil);
}
