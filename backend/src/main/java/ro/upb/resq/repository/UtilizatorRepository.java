package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.enums.Rol;

import java.util.List;
import java.util.Optional;

public interface UtilizatorRepository extends JpaRepository<Utilizator, Long> {

    Optional<Utilizator> findByEmail(String email);

    boolean existsByEmail(String email);

    Optional<Utilizator> findFirstByRolOrderByIdAsc(Rol rol);

    long countByRol(Rol rol);

    @EntityGraph(attributePaths = "judeteAtribuite")
    List<Utilizator> findAllByOrderByIdAsc();

    @EntityGraph(attributePaths = "judeteAtribuite")
    Optional<Utilizator> findCuJudeteById(Long id);
}
