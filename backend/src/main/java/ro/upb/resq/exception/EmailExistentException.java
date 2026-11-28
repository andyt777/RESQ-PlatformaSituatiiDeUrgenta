package ro.upb.resq.exception;

/** Emailul aparține deja altui cont (409). */
public class EmailExistentException extends RuntimeException {

    public EmailExistentException(String email) {
        super("Există deja un cont cu emailul " + email + ".");
    }
}
