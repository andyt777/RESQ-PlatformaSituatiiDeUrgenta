package ro.upb.resq.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import ro.upb.resq.model.entity.ZonaHarta;
import ro.upb.resq.model.enums.TipZonaHarta;
import ro.upb.resq.repository.ZonaHartaRepository;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * Calculul rutelor cu algoritmul lui Dijkstra (PriorityQueue) pe graful de drumuri principale
 * din județele scenariilor de demonstrație (GL și vecinii săi), excluzând drumurile marcate
 * {@link TipZonaHarta#DRUM_BLOCAT} pe incidentul activ (IMPLEMENTARE.md — Etapa 3).
 * În afara grafului sau când nu există rută alternativă, revine la distanța Haversine ({@link GeoUtil}).
 */
@Service
public class RuteService {

    /** Distanța maximă față de un nod din graf ca un punct să fie mapat pe graful de drumuri. */
    private static final double RAZA_ACOPERIRE_NOD_KM = 25.0;
    /** Prag de proximitate (km) față de o polilinie DRUM_BLOCAT pentru a bloca o muchie din graf. */
    private static final double PRAG_BLOCARE_DRUM_KM = 3.0;

    public record Nod(String id, String nume, String judet, double lat, double lon) {
    }

    public record Muchie(String deLa, String panaLa, double distantaKm, String drum) {
    }

    public record RezultatRuta(
            double distantaKm,
            boolean folositDijkstra,
            boolean ocolireDrumBlocat,
            List<String> traseuLocalitati,
            List<String> drumuriOcolite
    ) {
    }

    private record StareDijkstra(String nodId, double cost) {
    }

    private final Map<String, Nod> noduri;
    private final Map<String, List<Muchie>> adiacenta;
    private final ZonaHartaRepository zone;
    private final ObjectMapper json;

    public RuteService(ZonaHartaRepository zone, ObjectMapper json) {
        this.zone = zone;
        this.json = json;
        Map<String, Nod> noduriIncarcate = new HashMap<>();
        Map<String, List<Muchie>> graf = new HashMap<>();
        incarcaGraf(json, noduriIncarcate, graf);
        this.noduri = Map.copyOf(noduriIncarcate);
        this.adiacenta = graf;
    }

    /**
     * Calculează ruta optimă între două puncte. Dacă ambele puncte aparțin ariei grafului de drumuri,
     * folosește Dijkstra (evitând zonele {@code DRUM_BLOCAT} ale incidentului); altfel folosește Haversine.
     */
    public RezultatRuta calculeazaRuta(double lat1, double lon1, double lat2, double lon2, Long incidentId) {
        double haversine = GeoUtil.distantaKm(lat1, lon1, lat2, lon2);
        Nod start = celMaiApropiatNod(lat1, lon1);
        Nod tinta = celMaiApropiatNod(lat2, lon2);

        if (start == null || tinta == null) {
            return new RezultatRuta(rotunjeste(haversine), false, false, List.of(), List.of());
        }
        if (start.id().equals(tinta.id())) {
            // Ambele puncte sunt în aceeași localitate: folosim distanța directă din localitate.
            return new RezultatRuta(rotunjeste(haversine), false, false, List.of(start.nume()), List.of());
        }

        List<List<GeometrieUtil.Punct>> drumuriBlocate = incarcaDrumuriBlocate(incidentId);
        Set<String> muchiiBlocate = new HashSet<>();
        List<String> numeDrumuriBlocate = new ArrayList<>();

        if (!drumuriBlocate.isEmpty()) {
            for (List<Muchie> lista : adiacenta.values()) {
                for (Muchie m : lista) {
                    if (esteMuchieBlocata(m, drumuriBlocate)) {
                        muchiiBlocate.add(cheieMuchie(m.deLa(), m.panaLa()));
                        if (!numeDrumuriBlocate.contains(m.drum())) {
                            numeDrumuriBlocate.add(m.drum());
                        }
                    }
                }
            }
        }

        RezultatDijkstra faraBlocaje = dijkstra(start.id(), tinta.id(), Set.of());
        RezultatDijkstra cuBlocaje = muchiiBlocate.isEmpty()
                ? faraBlocaje
                : dijkstra(start.id(), tinta.id(), muchiiBlocate);

        if (cuBlocaje == null) {
            return new RezultatRuta(rotunjeste(haversine), false, false, List.of(), numeDrumuriBlocate);
        }

        boolean ocolire = faraBlocaje != null
                && !muchiiBlocate.isEmpty()
                && (!cuBlocaje.traseu().equals(faraBlocaje.traseu()) || cuBlocaje.distantaKm() > faraBlocaje.distantaKm() + 0.01);

        // Adăugăm micile capete de acces din interiorul localităților de start/destinație.
        double capete = GeoUtil.distantaKm(lat1, lon1, start.lat(), start.lon())
                + GeoUtil.distantaKm(lat2, lon2, tinta.lat(), tinta.lon());
        double total = cuBlocaje.distantaKm() + Math.min(capete, 6.0);

        return new RezultatRuta(
                rotunjeste(total),
                true,
                ocolire,
                cuBlocaje.traseu(),
                ocolire ? List.copyOf(numeDrumuriBlocate) : List.of()
        );
    }

    private record RezultatDijkstra(double distantaKm, List<String> traseu) {
    }

    /** Algoritmul lui Dijkstra cu PriorityQueue pe graful neorientat al drumurilor. */
    private RezultatDijkstra dijkstra(String startId, String tintaId, Set<String> muchiiBlocate) {
        Map<String, Double> dist = new HashMap<>();
        Map<String, String> parinte = new HashMap<>();
        dist.put(startId, 0.0);

        PriorityQueue<StareDijkstra> coada = new PriorityQueue<>(Comparator.comparingDouble(StareDijkstra::cost));
        coada.add(new StareDijkstra(startId, 0.0));

        while (!coada.isEmpty()) {
            StareDijkstra curent = coada.poll();
            if (curent.cost() > dist.getOrDefault(curent.nodId(), Double.POSITIVE_INFINITY) + 1e-9) {
                continue;
            }
            if (curent.nodId().equals(tintaId)) {
                break;
            }
            for (Muchie m : adiacenta.getOrDefault(curent.nodId(), List.of())) {
                if (muchiiBlocate.contains(cheieMuchie(m.deLa(), m.panaLa()))) {
                    continue;
                }
                double costNou = curent.cost() + m.distantaKm();
                if (costNou < dist.getOrDefault(m.panaLa(), Double.POSITIVE_INFINITY)) {
                    dist.put(m.panaLa(), costNou);
                    parinte.put(m.panaLa(), curent.nodId());
                    coada.add(new StareDijkstra(m.panaLa(), costNou));
                }
            }
        }

        if (!dist.containsKey(tintaId)) {
            return null;
        }
        List<String> traseu = new ArrayList<>();
        String pas = tintaId;
        while (pas != null) {
            Nod n = noduri.get(pas);
            traseu.add(n == null ? pas : n.nume());
            pas = parinte.get(pas);
        }
        Collections.reverse(traseu);
        return new RezultatDijkstra(dist.get(tintaId), traseu);
    }

    private Nod celMaiApropiatNod(double lat, double lon) {
        Nod ales = null;
        double minDist = RAZA_ACOPERIRE_NOD_KM;
        for (Nod n : noduri.values()) {
            double d = GeoUtil.distantaKm(lat, lon, n.lat(), n.lon());
            if (d <= minDist) {
                minDist = d;
                ales = n;
            }
        }
        return ales;
    }

    private List<List<GeometrieUtil.Punct>> incarcaDrumuriBlocate(Long incidentId) {
        if (incidentId == null || zone == null) {
            return List.of();
        }
        List<List<GeometrieUtil.Punct>> linii = new ArrayList<>();
        for (ZonaHarta z : zone.findByIncidentIdOrderByCreataLaDesc(incidentId)) {
            if (z.getTip() != TipZonaHarta.DRUM_BLOCAT) {
                continue;
            }
            List<GeometrieUtil.Punct> puncte = extragePuncteGeometrie(z.getGeometrieGeojson());
            if (puncte.size() >= 2) {
                linii.add(puncte);
            }
        }
        return linii;
    }

    private List<GeometrieUtil.Punct> extragePuncteGeometrie(String geojson) {
        try {
            JsonNode radacina = json.readTree(geojson);
            String tip = radacina.path("type").asText("");
            JsonNode coords = "Polygon".equalsIgnoreCase(tip)
                    ? radacina.path("coordinates").path(0)
                    : radacina.path("coordinates");
            if (!coords.isArray()) {
                return List.of();
            }
            List<GeometrieUtil.Punct> puncte = new ArrayList<>();
            for (JsonNode p : coords) {
                if (p.isArray() && p.size() >= 2) {
                    puncte.add(new GeometrieUtil.Punct(p.get(1).asDouble(), p.get(0).asDouble()));
                }
            }
            return puncte;
        } catch (IOException ex) {
            return List.of();
        }
    }

    private boolean esteMuchieBlocata(Muchie m, List<List<GeometrieUtil.Punct>> drumuriBlocate) {
        Nod a = noduri.get(m.deLa());
        Nod b = noduri.get(m.panaLa());
        if (a == null || b == null) {
            return false;
        }
        for (List<GeometrieUtil.Punct> drum : drumuriBlocate) {
            for (int i = 0; i < drum.size() - 1; i++) {
                double midLat = (drum.get(i).lat() + drum.get(i + 1).lat()) / 2.0;
                double midLon = (drum.get(i).lon() + drum.get(i + 1).lon()) / 2.0;
                if (estePeInteriorulMuchiei(midLat, midLon, a.lat(), a.lon(), b.lat(), b.lon())) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Verifică dacă un punct al unui drum blocat se află în interiorul muchiei AB (t ∈ [0.12, 0.88])
     * la distanță <= PRAG_BLOCARE_DRUM_KM, fără a bloca alte drumuri care se întâlnesc în nodurile A sau B.
     */
    static boolean estePeInteriorulMuchiei(double pLat, double pLon,
                                           double aLat, double aLon,
                                           double bLat, double bLon) {
        double cosLat = Math.cos(Math.toRadians((aLat + bLat) / 2.0));
        double ax = aLon * 111.0 * cosLat;
        double ay = aLat * 111.0;
        double bx = bLon * 111.0 * cosLat;
        double by = bLat * 111.0;
        double px = pLon * 111.0 * cosLat;
        double py = pLat * 111.0;

        double dx = bx - ax;
        double dy = by - ay;
        double lenSq = dx * dx + dy * dy;
        if (lenSq < 1e-9) {
            return false;
        }
        double t = ((px - ax) * dx + (py - ay) * dy) / lenSq;
        if (t < 0.12 || t > 0.88) {
            return false;
        }
        double projX = ax + t * dx;
        double projY = ay + t * dy;
        return Math.hypot(px - projX, py - projY) <= PRAG_BLOCARE_DRUM_KM;
    }

    private static String cheieMuchie(String a, String b) {
        return a.compareTo(b) <= 0 ? a + "|" + b : b + "|" + a;
    }

    private static double rotunjeste(double km) {
        return Math.round(km * 100.0) / 100.0;
    }

    private static void incarcaGraf(ObjectMapper json, Map<String, Nod> noduri, Map<String, List<Muchie>> graf) {
        ClassPathResource res = new ClassPathResource("graf/drumuri_demo.json");
        try (InputStream in = res.getInputStream()) {
            JsonNode root = json.readTree(in);
            for (JsonNode n : root.path("noduri")) {
                Nod nod = new Nod(
                        n.get("id").asText(),
                        n.get("nume").asText(),
                        n.get("judet").asText(),
                        n.get("lat").asDouble(),
                        n.get("lon").asDouble());
                noduri.put(nod.id(), nod);
                graf.put(nod.id(), new ArrayList<>());
            }
            Set<String> vazute = new LinkedHashSet<>();
            for (JsonNode m : root.path("muchii")) {
                String a = m.get("deLa").asText();
                String b = m.get("panaLa").asText();
                double km = m.get("distantaKm").asDouble();
                String drum = m.get("drum").asText();
                if (vazute.add(cheieMuchie(a, b))) {
                    graf.computeIfAbsent(a, k -> new ArrayList<>()).add(new Muchie(a, b, km, drum));
                    graf.computeIfAbsent(b, k -> new ArrayList<>()).add(new Muchie(b, a, km, drum));
                }
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Nu s-a putut încărca graful de drumuri graf/drumuri_demo.json", ex);
        }
    }
}
