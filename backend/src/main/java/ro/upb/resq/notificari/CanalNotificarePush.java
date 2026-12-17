package ro.upb.resq.notificari;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import ro.upb.resq.model.entity.NotificareOutbox;
import ro.upb.resq.model.enums.CanalNotificareTip;

/** Canal Web Push (PWA): livrează către abonamentele push înregistrate din browser. */
@Component
public class CanalNotificarePush implements CanalNotificare {

    private static final Logger log = LoggerFactory.getLogger(CanalNotificarePush.class);

    @Override
    public CanalNotificareTip canal() {
        return CanalNotificareTip.PUSH;
    }

    @Override
    public void trimite(NotificareOutbox notificare) {
        log.info("[OUTBOX-PUSH] Livrare Web Push către utilizator #{}: {}",
                notificare.getDestinatar().getId(), notificare.getTitlu());
    }
}
