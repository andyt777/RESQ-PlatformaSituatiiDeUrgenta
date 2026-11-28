package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.upb.resq.model.entity.CorecturaUrgenta;

import java.util.List;

public interface CorecturaUrgentaRepository extends JpaRepository<CorecturaUrgenta, Long> {

    List<CorecturaUrgenta> findByCerereId(Long cerereId);

    List<CorecturaUrgenta> findByFolositaLaAntrenareFalse();
}
