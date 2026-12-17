package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ro.upb.resq.model.entity.AcoperireZona;

import java.util.List;

public interface AcoperireZonaRepository extends JpaRepository<AcoperireZona, Long> {

    @Query("SELECT a FROM AcoperireZona a JOIN FETCH a.organizatie JOIN FETCH a.localitate l JOIN FETCH l.judet JOIN FETCH a.resursa ORDER BY a.dataStart DESC")
    List<AcoperireZona> gasesteToate();
}
