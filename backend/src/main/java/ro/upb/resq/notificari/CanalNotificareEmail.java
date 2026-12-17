package ro.upb.resq.notificari;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import ro.upb.resq.model.entity.NotificareOutbox;
import ro.upb.resq.model.enums.CanalNotificareTip;

/** Canal Email: extensibil către SMTP/SendGrid; fără credențiale externe operează în mod local sigur. */
@Component
public class CanalNotificareEmail implements CanalNotificare {

    private static final Logger log = LoggerFactory.getLogger(CanalNotificareEmail.class);

    @Override
    public CanalNotificareTip canal() {
        return CanalNotificareTip.EMAIL;
    }

    @Override
    public void trimite(NotificareOutbox notificare) {
        log.info("[OUTBOX-EMAIL] Livrare email către utilizator #{}: {}",
                notificare.getDestinatar().getId(), notificare.getTitlu());
    }
}
