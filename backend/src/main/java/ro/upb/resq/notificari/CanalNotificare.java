package ro.upb.resq.notificari;

import ro.upb.resq.model.entity.NotificareOutbox;
import ro.upb.resq.model.enums.CanalNotificareTip;

/** Interfață interschimbabilă pentru canalele de livrare a notificărilor din Outbox (Etapa 5). */
public interface CanalNotificare {

    CanalNotificareTip canal();

    void trimite(NotificareOutbox notificare);
}
