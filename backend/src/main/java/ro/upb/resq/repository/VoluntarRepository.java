package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.upb.resq.model.entity.Voluntar;

import java.util.List;
import java.util.Optional;

public interface VoluntarRepository extends JpaRepository<Voluntar, Long> {

    Optional<Voluntar> findByUtilizatorId(Long utilizatorId);

    List<Voluntar> findByJudetIdAndDisponibilTrue(Long judetId);
}
