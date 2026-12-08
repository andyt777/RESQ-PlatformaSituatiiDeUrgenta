package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ro.upb.resq.model.entity.CorecturaUrgenta;

import java.util.List;

public interface CorecturaUrgentaRepository extends JpaRepository<CorecturaUrgenta, Long> {

    List<CorecturaUrgenta> findByCerereId(Long cerereId);

    List<CorecturaUrgenta> findByFolositaLaAntrenareFalse();

    @Query("select c from CorecturaUrgenta c join fetch c.utilizator join fetch c.cerere "
            + "where c.folositaLaAntrenare = false order by c.data desc, c.id desc")
    List<CorecturaUrgenta> findNefolositeCuDetalii();

    @Query("select c from CorecturaUrgenta c join fetch c.utilizator join fetch c.cerere "
            + "order by c.data desc, c.id desc")
    List<CorecturaUrgenta> findToateCuDetalii();
}
