package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ro.upb.resq.model.entity.LotStoc;

import java.time.LocalDate;
import java.util.List;

public interface LotStocRepository extends JpaRepository<LotStoc, Long> {

    List<LotStoc> findByStocIdAndCantitateGreaterThanOrderByDataExpirareAscIdAsc(Long stocId, int cantitateMin);

    @Query("select l from LotStoc l join fetch l.stoc s join fetch s.adapost join fetch s.resursa "
            + "where l.cantitate > 0 and l.dataExpirare >= :azi and l.dataExpirare <= :prag "
            + "order by l.dataExpirare asc, l.id asc")
    List<LotStoc> findCareExpiraInCurand(@Param("azi") LocalDate azi, @Param("prag") LocalDate prag);
}
