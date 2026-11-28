package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.upb.resq.model.entity.Judet;

import java.util.Optional;

public interface JudetRepository extends JpaRepository<Judet, Long> {

    Optional<Judet> findByCod(String cod);
}
