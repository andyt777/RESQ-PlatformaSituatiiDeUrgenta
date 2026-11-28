package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.upb.resq.model.entity.Alerta;
import ro.upb.resq.model.enums.TipAlerta;

import java.util.List;

public interface AlertaRepository extends JpaRepository<Alerta, Long> {

    List<Alerta> findByCititaFalseOrderByDataDesc();

    boolean existsByStocIdAndTipAndCititaFalse(Long stocId, TipAlerta tip);
}
