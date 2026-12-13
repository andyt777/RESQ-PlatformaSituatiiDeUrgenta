package ro.upb.resq.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Pornește detectarea duplicatelor (SPEC 8.5) DUPĂ ce tranzacția care a salvat cererea a făcut commit.
 *
 * <p>De ce nu direct în {@code CerereService.creeaza}: acolo o excepție (ML, bază de date, constrângere)
 * ar marca tranzacția cetățeanului ca rollback-only și cererea s-ar pierde. Aici cererea e deja salvată;
 * orice eroare se scrie în log și atât.
 *
 * <p>Clasă separată (nu metodă în DuplicatService) ca apelul să treacă prin proxy-ul Spring al
 * {@link DuplicatService} și să poată fi înlocuit în teste cu un mock care aruncă excepții.
 * Metoda NU are {@code @Transactional}: {@link DuplicatService#detecteazaPentruJudet(Long)} își deschide
 * singur tranzacții noi și scurte (REQUIRES_NEW), iar apelul ML se face între ele, fără tranzacție.
 */
@Component
public class DetectieDuplicateListener {

    private static final Logger log = LoggerFactory.getLogger(DetectieDuplicateListener.class);

    private final DuplicatService duplicatService;

    public DetectieDuplicateListener(DuplicatService duplicatService) {
        this.duplicatService = duplicatService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void laCerereSalvata(CerereSalvataEvent eveniment) {
        try {
            duplicatService.detecteazaPentruJudet(eveniment.judetId());
        } catch (RuntimeException ex) {
            log.warn("Detectarea duplicatelor după cererea {} a eșuat; cererea rămâne salvată: {}",
                    eveniment.cerereId(), ex.getMessage());
        }
    }
}
