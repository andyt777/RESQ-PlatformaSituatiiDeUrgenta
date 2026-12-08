package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ro.upb.resq.model.entity.MiscareStoc;
import ro.upb.resq.model.enums.TipMiscare;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface MiscareStocRepository extends JpaRepository<MiscareStoc, Long> {

    /** Istoricul unui stoc, cele mai noi mișcări primele. */
    @Query("select m from MiscareStoc m join fetch m.responsabil "
            + "where m.stoc.id = :stocId order by m.data desc, m.id desc")
    List<MiscareStoc> findIstoric(@Param("stocId") Long stocId);

    /** Mișcările de ieșire din ultimele 14 zile pentru prognoza ML a stocurilor. */
    @Query("select m from MiscareStoc m where m.stoc.id in :stocIds and m.tip = :tip and m.data >= :deLa")
    List<MiscareStoc> findIesiriDupa(@Param("stocIds") Collection<Long> stocIds,
                                     @Param("tip") TipMiscare tip,
                                     @Param("deLa") LocalDateTime deLa);

    /** Mișcările de distribuire (IESIRE) dintr-o perioadă (opțional pe județ), pentru rapoarte (SPEC 6.9). */
    @Query("select m from MiscareStoc m join fetch m.stoc s join fetch s.resursa join fetch s.adapost a join fetch a.judet "
            + "where m.tip = :tip "
            + "and (:judetCod is null or upper(a.judet.cod) = :judetCod) "
            + "and m.data >= :de and m.data < :panaExclusiv "
            + "order by m.data desc")
    List<MiscareStoc> findIesiriPentruRaport(@Param("tip") TipMiscare tip,
                                             @Param("judetCod") String judetCod,
                                             @Param("de") LocalDateTime de,
                                             @Param("panaExclusiv") LocalDateTime panaExclusiv);
}
