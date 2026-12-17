package ro.upb.resq.security;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * AttributeConverter JPA care criptează transparent câmpurile sensibile cu AES-256-GCM la scriere
 * și le decriptează la citire (IMPLEMENTARE.md — Etapa 7).
 */
@Converter
public class CriptareCampConverter implements AttributeConverter<String, String> {

    private static volatile CriptareAesGcmService instanta =
            CriptareAesGcmService.pentruTeste("", "", "v1");

    public static void configureaza(CriptareAesGcmService service) {
        if (service != null) {
            instanta = service;
        }
    }

    @Override
    public String convertToDatabaseColumn(String attribute) {
        return instanta.cripteaza(attribute);
    }

    @Override
    public String convertToEntityAttribute(String dbData) {
        return instanta.decripteaza(dbData);
    }
}
