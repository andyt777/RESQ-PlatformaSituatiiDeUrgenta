package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import ro.upb.resq.model.entity.DocumentOficial;

import java.util.List;
import java.util.Optional;

public interface DocumentOficialRepository extends JpaRepository<DocumentOficial, Long> {

    @EntityGraph(attributePaths = {"fragmente"})
    Optional<DocumentOficial> findByCodDocument(String codDocument);

    @EntityGraph(attributePaths = {"fragmente", "incarcatDe"})
    List<DocumentOficial> findByActivTrueOrderByIncarcatLaDesc();

    @EntityGraph(attributePaths = {"fragmente", "incarcatDe"})
    List<DocumentOficial> findAllByOrderByIncarcatLaDesc();
}
