package ro.upb.resq.service;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.event.NotificareSistemEvent;
import ro.upb.resq.model.entity.AbonamentPush;
import ro.upb.resq.model.entity.NotificareOutbox;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.enums.CanalNotificareTip;
import ro.upb.resq.model.enums.StareNotificare;
import ro.upb.resq.notificari.CanalNotificare;
import ro.upb.resq.repository.AbonamentPushRepository;
import ro.upb.resq.repository.NotificareOutboxRepository;
import ro.upb.resq.repository.UtilizatorRepository;
import ro.upb.resq.security.UtilizatorCurent;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Pattern Observer + Transactional Outbox + Worker programat (ShedLock) pentru notificări
 * Web Push, Email și SMS (IMPLEMENTARE.md — Etapa 5).
 * Ascultă {@link NotificareSistemEvent} în aceeași tranzacție cu operația sursă, astfel încât
 * nicio notificare să nu se piardă la o cădere de server.
 */
@Service
public class NotificareOutboxService {

    private static final Logger log = LoggerFactory.getLogger(NotificareOutboxService.class);

    private final NotificareOutboxRepository outbox;
    private final AbonamentPushRepository abonamentePush;
    private final UtilizatorRepository utilizatori;
    private final UtilizatorCurent utilizatorCurent;
    private final Map<CanalNotificareTip, CanalNotificare> canale;
    private final Clock clock;

    public NotificareOutboxService(NotificareOutboxRepository outbox,
                                   AbonamentPushRepository abonamentePush,
                                   UtilizatorRepository utilizatori,
                                   UtilizatorCurent utilizatorCurent,
                                   List<CanalNotificare> listaCanale,
                                   Clock clock) {
        this.outbox = outbox;
        this.abonamentePush = abonamentePush;
        this.utilizatori = utilizatori;
        this.utilizatorCurent = utilizatorCurent;
        this.clock = clock;
        this.canale = new EnumMap<>(CanalNotificareTip.class);
        for (CanalNotificare c : listaCanale) {
            this.canale.put(c.canal(), c);
        }
    }

    /** Observer sincron în tranzacția apelantului: scrie atomic în tabela outbox. */
    @EventListener
    public void laEvenimentNotificare(NotificareSistemEvent ev) {
        if (ev == null || ev.destinatarUtilizatorId() == null) {
            return;
        }
        Utilizator dest = utilizatori.findById(ev.destinatarUtilizatorId()).orElse(null);
        if (dest == null) {
            return;
        }
        LocalDateTime acum = LocalDateTime.now(clock);
        if (ev.email() != null && !ev.email().isBlank()) {
            outbox.save(new NotificareOutbox(dest, CanalNotificareTip.EMAIL, ev.email().trim(),
                    ev.titlu(), ev.mesaj(), acum));
        }
        if (ev.telefon() != null && !ev.telefon().isBlank()) {
            outbox.save(new NotificareOutbox(dest, CanalNotificareTip.SMS, ev.telefon().trim(),
                    ev.titlu(), ev.mesaj(), acum));
        }
        List<AbonamentPush> pushList = abonamentePush.findByUtilizatorId(dest.getId());
        for (AbonamentPush sub : pushList) {
            outbox.save(new NotificareOutbox(dest, CanalNotificareTip.PUSH, sub.getEndpoint(),
                    ev.titlu(), ev.mesaj(), acum));
        }
    }

    @Scheduled(fixedDelay = 15000)
    @SchedulerLock(name = "workerOutboxNotificari", lockAtLeastFor = "PT5S", lockAtMostFor = "PT2M")
    @Transactional
    public void ruleazaLivrareOutbox() {
        proceseazaOutbox();
    }

    @Transactional
    public int proceseazaOutbox() {
        LocalDateTime acum = LocalDateTime.now(clock);
        List<NotificareOutbox> deTrimis = outbox
                .findTop50ByStareAndUrmatoareaIncercareLessThanEqualOrderByCreataLaAsc(
                        StareNotificare.IN_ASTEPTARE, acum);
        int livrate = 0;
        for (NotificareOutbox n : deTrimis) {
            CanalNotificare canal = canale.get(n.getCanal());
            if (canal == null) {
                n.inregistreazaEsec("Canal necunoscut: " + n.getCanal(), acum);
                continue;
            }
            try {
                canal.trimite(n);
                n.marcheazaTrimisa(acum);
                livrate++;
            } catch (RuntimeException ex) {
                log.warn("Livrare notificare #{} ({}) eșuată: {}", n.getId(), n.getCanal(), ex.getMessage());
                n.inregistreazaEsec(ex.getMessage(), acum);
            }
        }
        return livrate;
    }

    @Transactional
    public AbonamentPushDto inregistreazaPush(String endpoint, String p256dh, String auth) {
        Utilizator u = utilizatorCurent.obtine();
        LocalDateTime acum = LocalDateTime.now(clock);
        AbonamentPush existent = abonamentePush.findByEndpoint(endpoint.trim()).orElse(null);
        if (existent == null) {
            existent = abonamentePush.save(new AbonamentPush(u, endpoint.trim(), p256dh.trim(), auth.trim(), acum));
        } else {
            existent.actualizeazaChei(u, p256dh.trim(), auth.trim());
        }
        return new AbonamentPushDto(existent.getId(), existent.getEndpoint(), existent.getCreatLa());
    }

    @Transactional
    public void stergePush(String endpoint) {
        Utilizator u = utilizatorCurent.obtine();
        abonamentePush.deleteByUtilizatorIdAndEndpoint(u.getId(), endpoint.trim());
    }

    @Transactional(readOnly = true)
    public boolean areAbonamentPush() {
        Utilizator u = utilizatorCurent.obtine();
        return !abonamentePush.findByUtilizatorId(u.getId()).isEmpty();
    }

    @Transactional(readOnly = true)
    public List<NotificareDto> notificarileMele() {
        Utilizator u = utilizatorCurent.obtine();
        return outbox.findTop30ByDestinatarIdOrderByCreataLaDesc(u.getId()).stream()
                .map(NotificareOutboxService::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<NotificareDto> outboxRecent() {
        return outbox.findTop50ByOrderByCreataLaDesc().stream()
                .map(NotificareOutboxService::toDto)
                .toList();
    }

    private static NotificareDto toDto(NotificareOutbox n) {
        return new NotificareDto(
                n.getId(), n.getDestinatar().getNume(), n.getCanal().name(),
                n.getTitlu(), n.getMesaj(), n.getStare().name(),
                n.getIncercari(), n.getCreataLa(), n.getTrimisaLa()
        );
    }

    public record AbonamentPushDto(Long id, String endpoint, LocalDateTime creatLa) {
    }

    public record NotificareDto(
            Long id,
            String destinatarNume,
            String canal,
            String titlu,
            String mesaj,
            String stare,
            int incercari,
            LocalDateTime creataLa,
            LocalDateTime trimisaLa
    ) {
    }
}
