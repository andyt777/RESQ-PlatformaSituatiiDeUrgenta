package ro.upb.resq.service;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/**
 * Generează codurile unei cereri: codul public de urmărire (ex. RQ-7K3P9)
 * și codul de confirmare din 6 cifre. Folosește SecureRandom, nu Random,
 * pentru că valorile nu trebuie să fie ghicibile.
 */
@Component
public class GeneratorCoduri {

    public static final String PREFIX_URMARIRE = "RQ-";
    public static final int LUNGIME_URMARIRE = 5;
    public static final int LUNGIME_CONFIRMARE = 6;

    /** Fără 0/O și 1/I, ca un cod dictat la telefon să nu fie confundat. */
    private static final String ALFABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";

    private final SecureRandom random = new SecureRandom();

    public String codUrmarire() {
        StringBuilder cod = new StringBuilder(PREFIX_URMARIRE);
        for (int i = 0; i < LUNGIME_URMARIRE; i++) {
            cod.append(ALFABET.charAt(random.nextInt(ALFABET.length())));
        }
        return cod.toString();
    }

    public String codConfirmare() {
        StringBuilder cod = new StringBuilder();
        for (int i = 0; i < LUNGIME_CONFIRMARE; i++) {
            cod.append(random.nextInt(10));
        }
        return cod.toString();
    }
}
