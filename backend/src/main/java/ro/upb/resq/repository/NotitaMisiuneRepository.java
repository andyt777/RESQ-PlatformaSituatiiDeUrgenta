package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import ro.upb.resq.model.entity.NotitaMisiune;

import java.util.List;

public interface NotitaMisiuneRepository extends JpaRepository<NotitaMisiune, Long> {

    @EntityGraph(attributePaths = {"autor", "cerere", "misiune"})
    List<NotitaMisiune> findByCerereIdOrderByCreataLaAsc(Long cerereId);

    @EntityGraph(attributePaths = {"autor", "cerere", "misiune"})
    List<NotitaMisiune> findByMisiuneIdOrderByCreataLaAsc(Long misiuneId);
}
