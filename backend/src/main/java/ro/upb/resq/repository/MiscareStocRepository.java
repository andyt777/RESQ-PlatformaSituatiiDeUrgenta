package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ro.upb.resq.model.entity.MiscareStoc;

import java.util.List;

public interface MiscareStocRepository extends JpaRepository<MiscareStoc, Long> {

    /** Istoricul unui stoc, cele mai noi mișcări primele. */
    @Query("select m from MiscareStoc m join fetch m.responsabil "
            + "where m.stoc.id = :stocId order by m.data desc, m.id desc")
    List<MiscareStoc> findIstoric(@Param("stocId") Long stocId);
}
