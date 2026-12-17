package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ro.upb.resq.model.entity.PersoanaDisparuta;

import java.util.List;

public interface PersoanaDisparutaRepository extends JpaRepository<PersoanaDisparuta, Long> {

    @Query("SELECT p FROM PersoanaDisparuta p JOIN FETCH p.judet ORDER BY p.stare ASC, p.raportataLa DESC")
    List<PersoanaDisparuta> gasesteToate();
}
