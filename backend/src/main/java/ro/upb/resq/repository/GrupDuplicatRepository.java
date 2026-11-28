package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ro.upb.resq.model.entity.GrupDuplicat;

import java.util.List;

public interface GrupDuplicatRepository extends JpaRepository<GrupDuplicat, Long> {

    /** Grupurile încă nerezolvate (fără cerere reprezentativă aleasă). */
    @Query("select distinct g from GrupDuplicat g left join fetch g.cereri c left join fetch c.judet "
            + "where g.cerereReprezentativa is null order by g.dataCreare desc")
    List<GrupDuplicat> findNerezolvate();
}
