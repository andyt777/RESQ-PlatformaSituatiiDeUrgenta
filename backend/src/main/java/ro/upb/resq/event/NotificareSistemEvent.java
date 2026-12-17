package ro.upb.resq.event;

/**
 * Eveniment intern (pattern Observer) publicat la alocarea unei misiuni sau aprobarea unei înscrieri,
 * ascultat în aceeași tranzacție de {@code NotificareOutboxService} pentru garanția Transactional Outbox.
 */
public record NotificareSistemEvent(
        Long destinatarUtilizatorId,
        String email,
        String telefon,
        String titlu,
        String mesaj
) {
}
