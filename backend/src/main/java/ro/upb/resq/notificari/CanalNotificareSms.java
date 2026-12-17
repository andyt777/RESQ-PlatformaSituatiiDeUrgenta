package ro.upb.resq.notificari;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import ro.upb.resq.model.entity.NotificareOutbox;
import ro.upb.resq.model.enums.CanalNotificareTip;

/** Canal SMS: extensibil către gateway SMS; fără furnizor extern operează în mod local sigur. */
@Component
public class CanalNotificareSms implements CanalNotificare {

    private static final Logger log = LoggerFactory.getLogger(CanalNotificareSms.class);

    @Override
    public CanalNotificareTip canal() {
        return CanalNotificareTip.SMS;
    }

    @Override
    public void trimite(NotificareOutbox notificare) {
        log.info("[OUTBOX-SMS] Livrare SMS către utilizator #{}: {}",
                notificare.getDestinatar().getId(), notificare.getTitlu());
    }
}
