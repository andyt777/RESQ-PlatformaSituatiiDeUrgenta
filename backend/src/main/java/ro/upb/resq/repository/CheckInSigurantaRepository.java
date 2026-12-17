package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import ro.upb.resq.model.entity.CheckInSiguranta;
import ro.upb.resq.model.enums.StareCheckIn;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface CheckInSigurantaRepository extends JpaRepository<CheckInSiguranta, Long> {

    @EntityGraph(attributePaths = {"misiune", "misiune.cerere", "misiune.cerere.judet", "voluntar", "voluntar.utilizator"})
    List<CheckInSiguranta> findByStareAndTermenLimitaBefore(StareCheckIn stare, LocalDateTime acum);

    @EntityGraph(attributePaths = {"misiune", "voluntar"})
    Optional<CheckInSiguranta> findFirstByMisiuneIdAndStareOrderByPornitLaDesc(Long misiuneId, StareCheckIn stare);

    @EntityGraph(attributePaths = {"misiune", "voluntar"})
    List<CheckInSiguranta> findByVoluntarIdAndStareOrderByPornitLaDesc(Long voluntarId, StareCheckIn stare);
}
