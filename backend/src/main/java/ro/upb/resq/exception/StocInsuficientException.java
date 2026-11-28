package ro.upb.resq.exception;

public class StocInsuficientException extends RuntimeException {

    public StocInsuficientException(String mesaj) {
        super(mesaj);
    }

    /** Mesaj standard când o ieșire cere mai mult decât există în stoc. */
    public StocInsuficientException(String resursa, int disponibil, int cerut) {
        super("Stoc insuficient pentru „" + resursa + "”: disponibil " + disponibil + ", cerut " + cerut + ".");
    }
}
