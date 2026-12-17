package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ro.upb.resq.model.entity.Vehicul;

import java.util.List;

public interface VehiculRepository extends JpaRepository<Vehicul, Long> {

    @Query("SELECT v FROM Vehicul v JOIN FETCH v.judet ORDER BY v.disponibil DESC, v.locuriTotale DESC")
    List<Vehicul> gasesteToate();

    @Query("SELECT v FROM Vehicul v JOIN FETCH v.judet WHERE UPPER(v.judet.cod) = UPPER(:cod) AND v.disponibil = true ORDER BY (v.locuriTotale - v.locuriOcupate) DESC")
    List<Vehicul> gasesteDisponibileDinJudet(@Param("cod") String cod);
}
