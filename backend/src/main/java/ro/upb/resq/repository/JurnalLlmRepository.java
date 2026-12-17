package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.upb.resq.model.entity.JurnalLlm;

import java.time.LocalDateTime;

public interface JurnalLlmRepository extends JpaRepository<JurnalLlm, Long> {

    long countByFurnizorAndCreatLaAfter(String furnizor, LocalDateTime deLa);

    long countByCreatLaAfter(LocalDateTime deLa);
}
