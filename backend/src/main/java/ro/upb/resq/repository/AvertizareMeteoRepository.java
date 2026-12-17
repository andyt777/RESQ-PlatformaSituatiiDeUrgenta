package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ro.upb.resq.model.entity.AvertizareMeteo;

import java.util.List;

public interface AvertizareMeteoRepository extends JpaRepository<AvertizareMeteo, Long> {

    @Query("SELECT a FROM AvertizareMeteo a JOIN FETCH a.judet WHERE a.activa = true ORDER BY a.preluataLa DESC")
    List<AvertizareMeteo> gasesteActive();
}
