package ro.upb.resq.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class GeoUtilTest {

    @Test
    void distantaDintreUnPunctSiElInsusiEsteZero() {
        assertThat(GeoUtil.distantaKm(45.43, 28.03, 45.43, 28.03)).isZero();
    }

    @Test
    void distantaGalatiBucurestiEsteAproximativ186Km() {
        // Centrul Galațiului și Piața Unirii din București, în linie dreaptă.
        assertThat(GeoUtil.distantaKm(45.4353, 28.0080, 44.4268, 26.1025)).isCloseTo(186, within(5.0));
    }

    @Test
    void unGradDeLatitudineAre111Km() {
        assertThat(GeoUtil.distantaKm(45.0, 28.0, 46.0, 28.0)).isCloseTo(111.2, within(0.5));
    }

    @Test
    void distantaEsteSimetrica() {
        double dus = GeoUtil.distantaKm(45.43, 28.03, 46.77, 23.59);
        double intors = GeoUtil.distantaKm(46.77, 23.59, 45.43, 28.03);

        assertThat(dus).isCloseTo(intors, within(1e-9));
    }
}
