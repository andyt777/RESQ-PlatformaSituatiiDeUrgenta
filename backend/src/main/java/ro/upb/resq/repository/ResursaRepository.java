package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.upb.resq.model.entity.Resursa;

import java.util.Optional;

public interface ResursaRepository extends JpaRepository<Resursa, Long> {

    Optional<Resursa> findByNume(String nume);
}
