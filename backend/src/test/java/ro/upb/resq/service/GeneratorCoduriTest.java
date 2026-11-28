package ro.upb.resq.service;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class GeneratorCoduriTest {

    private final GeneratorCoduri generator = new GeneratorCoduri();

    @Test
    void codulDeUrmarireAreFormatulRqUrmatDeCinciCaractereNeambigue() {
        for (int i = 0; i < 200; i++) {
            assertThat(generator.codUrmarire()).matches("RQ-[2-9A-HJ-NP-Z]{5}");
        }
    }

    @Test
    void codulDeConfirmareAreSaseCifre() {
        for (int i = 0; i < 200; i++) {
            assertThat(generator.codConfirmare()).matches("\\d{6}");
        }
    }

    @Test
    void coduriSuccesiveSuntDiferite() {
        Set<String> coduri = new HashSet<>();
        for (int i = 0; i < 500; i++) {
            coduri.add(generator.codUrmarire());
        }
        // 32^5 ≈ 33 milioane de combinații: coliziunile la 500 de coduri sunt practic imposibile.
        assertThat(coduri).hasSizeGreaterThan(495);
    }
}
