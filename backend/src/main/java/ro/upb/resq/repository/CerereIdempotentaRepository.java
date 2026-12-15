package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.upb.resq.model.entity.CerereIdempotenta;

import java.time.LocalDateTime;
import java.util.Optional;

public interface CerereIdempotentaRepository extends JpaRepository<CerereIdempotenta, Long> {

    Optional<CerereIdempotenta> findByCheieIdempotenta(String cheieIdempotenta);

    long deleteByExpiraLaBefore(LocalDateTime moment);
}
