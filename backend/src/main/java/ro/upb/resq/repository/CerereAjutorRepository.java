package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.enums.StatusCerere;

import java.util.List;
import java.util.Optional;

public interface CerereAjutorRepository extends JpaRepository<CerereAjutor, Long> {

    Optional<CerereAjutor> findByCodUrmarire(String codUrmarire);

    boolean existsByCodUrmarire(String codUrmarire);

    List<CerereAjutor> findByStatus(StatusCerere status);

    long countByStatus(StatusCerere status);
}
