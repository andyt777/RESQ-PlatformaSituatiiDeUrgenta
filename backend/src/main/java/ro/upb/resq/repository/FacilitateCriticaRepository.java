package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ro.upb.resq.model.entity.FacilitateCritica;
import ro.upb.resq.model.entity.Spital;

import java.util.List;

public interface FacilitateCriticaRepository extends JpaRepository<FacilitateCritica, Long> {

    @Query("SELECT f FROM FacilitateCritica f JOIN FETCH f.judet ORDER BY f.judet.cod, f.nume")
    List<FacilitateCritica> gasesteToateCuJudet();

    @Query("SELECT f FROM FacilitateCritica f JOIN FETCH f.judet WHERE UPPER(f.judet.cod) = UPPER(:cod) ORDER BY f.nume")
    List<FacilitateCritica> gasesteDupaJudet(@Param("cod") String cod);

    @Query("SELECT s FROM Spital s JOIN FETCH s.judet LEFT JOIN FETCH s.responsabil ORDER BY s.nume")
    List<Spital> gasesteSpitale();

    @Query("SELECT s FROM Spital s JOIN FETCH s.judet WHERE s.responsabil.id = :utilizatorId")
    List<Spital> gasesteSpitaleDupaResponsabil(@Param("utilizatorId") Long utilizatorId);
}
