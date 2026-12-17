package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ro.upb.resq.model.entity.OfertaDonatie;

import java.util.List;

public interface OfertaDonatieRepository extends JpaRepository<OfertaDonatie, Long> {

    @Query("SELECT o FROM OfertaDonatie o JOIN FETCH o.resursa JOIN FETCH o.judet ORDER BY o.creataLa DESC")
    List<OfertaDonatie> gasesteToate();
}
