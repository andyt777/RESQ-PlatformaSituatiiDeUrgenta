package ro.upb.resq.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Criptare pe câmpuri AES-256-GCM prin JCA standard (IMPLEMENTARE.md — Etapa 7).
 * Format stocat în baza de date: {@code enc:<versiune>:<base64(iv_12B || ciphertext || tag_16B)>}.
 * Suportă rotirea cheii fără întrerupere: criptează mereu cu cheia activă și decriptează
 * cu cheia activă sau, la nevoie, cu cheia anterioară ({@code RESQ_ENCRYPTION_KEY_PREVIOUS}).
 */
@Component
public class CriptareAesGcmService {

    private static final Logger log = LoggerFactory.getLogger(CriptareAesGcmService.class);
    private static final String PREFIX = "enc:";
    private static final String ALGORITM = "AES/GCM/NoPadding";
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;

    private static final String CHEIE_DEV_IMPLICITA = "resq-dev-only-aes256-gcm-key-change-in-prod-32b";

    private final String versiuneActiva;
    private final SecretKey cheieActiva;
    private final SecretKey cheieVeche;
    private final SecureRandom random = new SecureRandom();

    @org.springframework.beans.factory.annotation.Autowired
    public CriptareAesGcmService(
            @Value("${resq.criptare.cheie:}") String cheieBruta,
            @Value("${resq.criptare.cheie-veche:}") String cheieVecheBruta,
            @Value("${resq.criptare.versiune:v1}") String versiuneActiva) {
        this(cheieBruta, cheieVecheBruta, versiuneActiva, true);
    }

    private CriptareAesGcmService(String cheieBruta, String cheieVecheBruta,
                                  String versiuneActiva, boolean inregistreazaConverter) {
        this.versiuneActiva = (versiuneActiva == null || versiuneActiva.isBlank()) ? "v1" : versiuneActiva.trim();
        if (cheieBruta == null || cheieBruta.isBlank()) {
            log.warn("RESQ_ENCRYPTION_KEY lipsește: se folosește cheia locală de dezvoltare (setează în .env pentru producție).");
            this.cheieActiva = derivaCheie256(CHEIE_DEV_IMPLICITA);
        } else {
            this.cheieActiva = derivaCheie256(cheieBruta.trim());
        }
        this.cheieVeche = (cheieVecheBruta == null || cheieVecheBruta.isBlank())
                ? null : derivaCheie256(cheieVecheBruta.trim());
        if (inregistreazaConverter) {
            CriptareCampConverter.configureaza(this);
        }
    }

    /** Constructor utilitar izolat pentru teste unitare (nu suprascrie converterul JPA global). */
    public static CriptareAesGcmService pentruTeste(String cheieActiva, String cheieVeche, String versiune) {
        return new CriptareAesGcmService(cheieActiva, cheieVeche, versiune, false);
    }

    public String cripteaza(String textClar) {
        if (textClar == null) {
            return null;
        }
        if (textClar.startsWith(PREFIX)) {
            return textClar;
        }
        try {
            byte[] iv = new byte[IV_BYTES];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance(ALGORITM);
            cipher.init(Cipher.ENCRYPT_MODE, cheieActiva, new GCMParameterSpec(TAG_BITS, iv));
            byte[] cifrat = cipher.doFinal(textClar.getBytes(StandardCharsets.UTF_8));
            byte[] combinat = new byte[iv.length + cifrat.length];
            System.arraycopy(iv, 0, combinat, 0, iv.length);
            System.arraycopy(cifrat, 0, combinat, iv.length, cifrat.length);
            return PREFIX + versiuneActiva + ":" + Base64.getEncoder().encodeToString(combinat);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Eroare la criptarea AES-256-GCM.", e);
        }
    }

    public String decripteaza(String valoareDb) {
        if (valoareDb == null || !valoareDb.startsWith(PREFIX)) {
            // Compatibilitate cu date legacy necriptate (înainte de migrarea V16)
            return valoareDb;
        }
        String rest = valoareDb.substring(PREFIX.length());
        int idx = rest.indexOf(':');
        if (idx <= 0) {
            return valoareDb;
        }
        byte[] combinat = Base64.getDecoder().decode(rest.substring(idx + 1));
        if (combinat.length <= IV_BYTES) {
            throw new IllegalStateException("Date criptate corupte.");
        }
        try {
            return decripteazaCuCheie(combinat, cheieActiva);
        } catch (GeneralSecurityException primaEroare) {
            if (cheieVeche != null) {
                try {
                    return decripteazaCuCheie(combinat, cheieVeche);
                } catch (GeneralSecurityException ignored) {
                    // aruncăm eroarea originală mai jos
                }
            }
            throw new IllegalStateException("Decriptarea AES-256-GCM a eșuat (cheie invalidă sau date modificate).", primaEroare);
        }
    }

    public boolean esteCriptat(String valoare) {
        return valoare != null && valoare.startsWith(PREFIX);
    }

    private String decripteazaCuCheie(byte[] combinat, SecretKey cheie) throws GeneralSecurityException {
        byte[] iv = new byte[IV_BYTES];
        System.arraycopy(combinat, 0, iv, 0, IV_BYTES);
        Cipher cipher = Cipher.getInstance(ALGORITM);
        cipher.init(Cipher.DECRYPT_MODE, cheie, new GCMParameterSpec(TAG_BITS, iv));
        byte[] clar = cipher.doFinal(combinat, IV_BYTES, combinat.length - IV_BYTES);
        return new String(clar, StandardCharsets.UTF_8);
    }

    private static SecretKey derivaCheie256(String secret) {
        try {
            byte[] decodat = null;
            try {
                byte[] b = Base64.getDecoder().decode(secret);
                if (b.length == 32) {
                    decodat = b;
                }
            } catch (IllegalArgumentException ignored) {
                // nu e Base64 de 32 octeți; derivăm cu SHA-256
            }
            byte[] cheieBytes = decodat != null
                    ? decodat
                    : MessageDigest.getInstance("SHA-256").digest(secret.getBytes(StandardCharsets.UTF_8));
            return new SecretKeySpec(cheieBytes, "AES");
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Nu s-a putut deriva cheia AES-256.", e);
        }
    }
}
