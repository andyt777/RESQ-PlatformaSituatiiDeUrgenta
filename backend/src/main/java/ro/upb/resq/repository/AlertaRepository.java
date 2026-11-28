package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ro.upb.resq.model.entity.Alerta;
import ro.upb.resq.model.enums.TipAlerta;

import java.util.List;

public interface AlertaRepository extends JpaRepository<Alerta, Long> {

    /** Alertele necitite, cu ținta lor (stoc sau misiune) încărcată. */
    @Query("select a from Alerta a left join fetch a.stoc s left join fetch s.resursa left join fetch s.adapost "
            + "left join fetch a.misiune where a.citita = false order by a.data desc, a.id desc")
    List<Alerta> findNecitite();

    List<Alerta> findByCititaFalseOrderByDataDesc();

    boolean existsByStocIdAndTipAndCititaFalse(Long stocId, TipAlerta tip);

    List<Alerta> findByMisiuneIdAndCititaFalse(Long misiuneId);
}
