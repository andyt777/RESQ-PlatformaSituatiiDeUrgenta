package ro.upb.resq.service;

/** Calcule geografice. Clasă utilitară: doar metode statice, nu se instanțiază. */
public final class GeoUtil {

    /** Raza medie a Pământului. */
    public static final double RAZA_PAMANT_KM = 6371.0;

    private GeoUtil() {
    }

    /**
     * Distanța în linie dreaptă pe suprafața Pământului (formula Haversine), în kilometri.
     * Suficient de precisă pentru a compara adăposturi din același județ.
     */
    public static double distantaKm(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * RAZA_PAMANT_KM * Math.asin(Math.sqrt(a));
    }
}
