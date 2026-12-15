package ro.upb.resq.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.ValidationException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Utilitar geometric pentru validarea poligoanelor/poliliniilor GeoJSON și verificarea
 * apartenenței punct-în-poligon (ray-casting). Funcționează identic atât pe H2 (teste rapide),
 * cât și pe PostgreSQL + PostGIS (unde geometria este stocată și indexată și nativ GIST).
 */
public final class GeometrieUtil {

    private static final ObjectMapper JSON = new ObjectMapper();

    private GeometrieUtil() {
    }

    public record Punct(double lat, double lon) {
    }

    /**
     * Validează un poligon GeoJSON (RFC 7946: coordonate [lon, lat], cel puțin 3 vârfuri distincte)
     * și întoarce lista de vârfuri (lat, lon). Aruncă IllegalArgumentException dacă este invalid.
     */
    public static List<Punct> parseazaPoligon(String geojson) {
        if (geojson == null || geojson.isBlank()) {
            throw new ValidationException("Poligonul GeoJSON este obligatoriu.");
        }
        try {
            JsonNode radacina = JSON.readTree(geojson);
            String tip = radacina.path("type").asText("");
            if (!"Polygon".equalsIgnoreCase(tip)) {
                throw new ValidationException("Geometria incidentului trebuie să fie de tip GeoJSON Polygon.");
            }
            JsonNode inele = radacina.path("coordinates");
            if (!inele.isArray() || inele.isEmpty() || !inele.get(0).isArray()) {
                throw new ValidationException("Poligonul GeoJSON nu conține un inel exterior valid.");
            }
            List<Punct> puncte = extragePuncte(inele.get(0));
            if (puncte.size() < 3) {
                throw new ValidationException("Poligonul trebuie să aibă cel puțin 3 vârfuri.");
            }
            return puncte;
        } catch (IOException ex) {
            throw new ValidationException("GeoJSON invalid: " + ex.getMessage(), ex);
        }
    }

    /**
     * Validează o geometrie GeoJSON pentru o zonă pe hartă: Polygon (min. 3 puncte)
     * sau LineString (min. 2 puncte, ex. pentru DRUM_BLOCAT).
     */
    public static void valideazaGeometrieZona(String geojson, boolean permiteLinie) {
        if (geojson == null || geojson.isBlank()) {
            throw new ValidationException("Geometria GeoJSON a zonei este obligatorie.");
        }
        try {
            JsonNode radacina = JSON.readTree(geojson);
            String tip = radacina.path("type").asText("");
            if ("Polygon".equalsIgnoreCase(tip)) {
                parseazaPoligon(geojson);
                return;
            }
            if (permiteLinie && "LineString".equalsIgnoreCase(tip)) {
                JsonNode coords = radacina.path("coordinates");
                if (!coords.isArray() || extragePuncte(coords).size() < 2) {
                    throw new ValidationException("Drumul blocat (LineString) trebuie să aibă cel puțin 2 puncte.");
                }
                return;
            }
            throw new ValidationException(permiteLinie
                    ? "Geometria trebuie să fie Polygon sau LineString."
                    : "Geometria acestei zone trebuie să fie Polygon.");
        } catch (IOException ex) {
            throw new ValidationException("GeoJSON invalid: " + ex.getMessage(), ex);
        }
    }

    /** Verifică prin ray-casting dacă punctul (lat, lon) se află în interiorul sau pe marginea poligonului. */
    public static boolean punctInPoligon(double lat, double lon, String poligonGeojson) {
        List<Punct> varfuri = parseazaPoligon(poligonGeojson);
        return punctInPoligon(lat, lon, varfuri);
    }

    public static boolean punctInPoligon(double lat, double lon, List<Punct> varfuri) {
        if (varfuri.size() < 3) {
            return false;
        }
        boolean inauntru = false;
        int n = varfuri.size();
        for (int i = 0, j = n - 1; i < n; j = i++) {
            double yi = varfuri.get(i).lat();
            double xi = varfuri.get(i).lon();
            double yj = varfuri.get(j).lat();
            double xj = varfuri.get(j).lon();

            if (estePeSegment(lon, lat, xi, yi, xj, yj)) {
                return true;
            }
            boolean intersecteaza = ((yi > lat) != (yj > lat))
                    && (lon < (xj - xi) * (lat - yi) / (yj - yi) + xi);
            if (intersecteaza) {
                inauntru = !inauntru;
            }
        }
        return inauntru;
    }

    private static List<Punct> extragePuncte(JsonNode lista) {
        List<Punct> puncte = new ArrayList<>();
        for (JsonNode nod : lista) {
            if (!nod.isArray() || nod.size() < 2 || !nod.get(0).isNumber() || !nod.get(1).isNumber()) {
                throw new ValidationException("Fiecare coordonată GeoJSON trebuie să fie [longitudine, latitudine].");
            }
            double lon = nod.get(0).asDouble();
            double lat = nod.get(1).asDouble();
            if (lat < -90 || lat > 90 || lon < -180 || lon > 180) {
                throw new ValidationException("Coordonate în afara intervalului geografic valid.");
            }
            puncte.add(new Punct(lat, lon));
        }
        // În GeoJSON inelul exterior este închis (ultimul punct == primul); eliminăm dublura de închidere la calcul.
        if (puncte.size() > 1) {
            Punct primul = puncte.get(0);
            Punct ultimul = puncte.get(puncte.size() - 1);
            if (Math.abs(primul.lat() - ultimul.lat()) < 1e-9 && Math.abs(primul.lon() - ultimul.lon()) < 1e-9) {
                puncte.remove(puncte.size() - 1);
            }
        }
        return puncte;
    }

    private static boolean estePeSegment(double px, double py, double x1, double y1, double x2, double y2) {
        double cross = (py - y1) * (x2 - x1) - (px - x1) * (y2 - y1);
        if (Math.abs(cross) > 1e-9) {
            return false;
        }
        return px >= Math.min(x1, x2) - 1e-9 && px <= Math.max(x1, x2) + 1e-9
                && py >= Math.min(y1, y2) - 1e-9 && py <= Math.max(y1, y2) + 1e-9;
    }
}
