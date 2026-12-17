package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import ro.upb.resq.model.entity.NotificareOutbox;
import ro.upb.resq.model.enums.StareNotificare;

import java.time.LocalDateTime;
import java.util.List;

public interface NotificareOutboxRepository extends JpaRepository<NotificareOutbox, Long> {

    @EntityGraph(attributePaths = {"destinatar"})
    List<NotificareOutbox> findTop50ByStareAndUrmatoareaIncercareLessThanEqualOrderByCreataLaAsc(
            StareNotificare stare, LocalDateTime acum);

    @EntityGraph(attributePaths = {"destinatar"})
    List<NotificareOutbox> findTop30ByDestinatarIdOrderByCreataLaDesc(Long destinatarId);

    @EntityGraph(attributePaths = {"destinatar"})
    List<NotificareOutbox> findTop50ByOrderByCreataLaDesc();
}
