package ro.upb.resq.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ro.upb.resq.model.entity.CorecturaUrgenta;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CorecturaUrgentaRepository extends JpaRepository<CorecturaUrgenta, Long> {

    List<CorecturaUrgenta> findByCerereId(Long cerereId);

    /** Corectura încă nefolosită a unei cereri (cel mult una, vezi CerereService.schimbaNivel). */
    Optional<CorecturaUrgenta> findFirstByCerereIdAndFolositaLaAntrenareFalseOrderByIdDesc(Long cerereId);

    /** Corecturile nefolosite, cele mai vechi primele, limitate (pentru lotul de reantrenare). */
    List<CorecturaUrgenta> findByFolositaLaAntrenareFalseOrderByIdAsc(Pageable limita);

    @Query("select c from CorecturaUrgenta c join fetch c.utilizator join fetch c.cerere "
            + "where c.folositaLaAntrenare = false order by c.data desc, c.id desc")
    List<CorecturaUrgenta> findNefolositeCuDetalii(Pageable limita);

    @Query("select c from CorecturaUrgenta c join fetch c.utilizator join fetch c.cerere "
            + "order by c.data desc, c.id desc")
    List<CorecturaUrgenta> findToateCuDetalii(Pageable limita);

    /** Marchează corecturile trimise la o reantrenare acceptată (actualizare în masă, după id). */
    @Modifying
    @Query("update CorecturaUrgenta c set c.folositaLaAntrenare = true "
            + "where c.id in :ids and c.folositaLaAntrenare = false")
    int marcheazaFolosite(@Param("ids") Collection<Long> ids);
}
