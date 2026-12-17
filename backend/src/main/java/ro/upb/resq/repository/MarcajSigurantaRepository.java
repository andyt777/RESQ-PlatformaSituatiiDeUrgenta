package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ro.upb.resq.model.entity.MarcajSiguranta;

import java.util.List;

public interface MarcajSigurantaRepository extends JpaRepository<MarcajSiguranta, Long> {

    @Query("SELECT m FROM MarcajSiguranta m JOIN FETCH m.judet ORDER BY m.creatLa DESC")
    List<MarcajSiguranta> gasesteToate();

    @Query("SELECT m FROM MarcajSiguranta m JOIN FETCH m.judet WHERE LOWER(m.nume) LIKE LOWER(CONCAT('%', :q, '%')) OR LOWER(m.localitate) LIKE LOWER(CONCAT('%', :q, '%')) ORDER BY m.creatLa DESC")
    List<MarcajSiguranta> cauta(@Param("q") String q);
}
