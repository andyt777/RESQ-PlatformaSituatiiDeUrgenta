package ro.upb.resq.service;

/**
 * Publicat de {@link CerereService} după salvarea unei cereri noi. Ascultătorii rulează abia
 * după COMMIT, deci o eroare a lor nu mai poate anula cererea cetățeanului.
 */
public record CerereSalvataEvent(Long cerereId, Long judetId) {
}
