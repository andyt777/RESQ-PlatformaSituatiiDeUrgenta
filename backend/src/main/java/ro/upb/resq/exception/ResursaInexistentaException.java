package ro.upb.resq.exception;

/**
 * Entitatea cerută nu există (404). „Resursă” în sensul REST: orice adăpost,
 * stoc, cerere, județ sau resursă materială căutată după id sau cod.
 */
public class ResursaInexistentaException extends RuntimeException {

    public ResursaInexistentaException(String mesaj) {
        super(mesaj);
    }

    public ResursaInexistentaException(String entitate, Object identificator) {
        super(entitate + " inexistent(ă): " + identificator);
    }
}
