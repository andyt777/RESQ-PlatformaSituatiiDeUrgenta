package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ro.upb.resq.model.entity.AnuntOficial;

import java.util.List;

public interface AnuntOficialRepository extends JpaRepository<AnuntOficial, Long> {

    @Query("SELECT a FROM AnuntOficial a LEFT JOIN FETCH a.judet JOIN FETCH a.autor WHERE a.activ = true ORDER BY a.publicatLa DESC")
    List<AnuntOficial> gasesteActive();
}
