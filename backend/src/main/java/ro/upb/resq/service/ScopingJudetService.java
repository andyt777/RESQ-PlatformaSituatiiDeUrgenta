package ro.upb.resq.service;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.model.entity.Judet;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.enums.Rol;
import ro.upb.resq.repository.UtilizatorRepository;
import ro.upb.resq.security.UtilizatorAutentificat;
import ro.upb.resq.security.UtilizatorCurent;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Izolarea datelor pe județe pentru coordonatori (IMPLEMENTARE.md — Etapa 2).
 *
 * Politică „implicit închis” (fail-closed):
 * - ADMIN are acces la toate județele (întoarce {@code null} pentru „fără filtru”);
 * - COORDONATOR vede și poate modifica EXCLUSIV datele din județele din {@code utilizator_judet};
 *   dacă nu are niciun județ atribuit, primește set gol la listări și 403 la acces direct;
 * - apelurile fără utilizator autentificat (ex. joburi interne de sistem) nu sunt filtrate aici,
 *   întrucât endpointurile de coordonator sunt deja protejate cu {@code @PreAuthorize}.
 */
@Service
public class ScopingJudetService {

    private final UtilizatorCurent utilizatorCurent;
    private final UtilizatorRepository utilizatori;

    public ScopingJudetService(UtilizatorCurent utilizatorCurent, UtilizatorRepository utilizatori) {
        this.utilizatorCurent = utilizatorCurent;
        this.utilizatori = utilizatori;
    }

    /**
     * Întoarce setul codurilor de județ permise utilizatorului curent,
     * sau {@code null} dacă utilizatorul are acces global (ADMIN).
     */
    @Transactional(readOnly = true)
    public Set<String> judetePermise() {
        Optional<UtilizatorAutentificat> identitate = utilizatorCurent.identitate();
        if (identitate.isEmpty()) {
            return null;
        }
        UtilizatorAutentificat curent = identitate.get();
        if (curent.rol() == Rol.ADMIN) {
            return null;
        }
        if (curent.rol() != Rol.COORDONATOR) {
            return Set.of();
        }
        return utilizatori.findCuJudeteById(curent.id())
                .map(Utilizator::getJudeteAtribuite)
                .map(set -> set.stream()
                        .map(Judet::getCod)
                        .map(c -> c.toUpperCase(Locale.ROOT))
                        .collect(Collectors.toUnmodifiableSet()))
                .orElse(Set.of());
    }

    /** Verifică dacă utilizatorul curent are acces la județul dat; aruncă 403 dacă nu. */
    @Transactional(readOnly = true)
    public void verificaAccesJudet(String judetCod) {
        Set<String> permise = judetePermise();
        if (permise == null) {
            return;
        }
        String cod = normalizeaza(judetCod);
        if (cod == null || !permise.contains(cod)) {
            throw new AccessDeniedException("Nu ai acces la datele din județul " + (cod == null ? "?" : cod) + ".");
        }
    }

    /**
     * Combină un filtru opțional de județ cerut de client cu județele permise coordonatorului.
     * - Dacă clientul cere un județ nepermis -> aruncă 403.
     * - Dacă nu cere niciun județ -> întoarce {@code null} pentru ADMIN sau setul permis pentru COORDONATOR.
     * - Dacă cere un județ permis -> întoarce setul cu acel unic cod de județ.
     */
    @Transactional(readOnly = true)
    public Set<String> rezolvaFiltruJudet(String judetCerut) {
        Set<String> permise = judetePermise();
        String cod = normalizeaza(judetCerut);
        if (cod == null) {
            return permise;
        }
        if (permise != null && !permise.contains(cod)) {
            throw new AccessDeniedException("Nu ai acces la datele din județul " + cod + ".");
        }
        return Set.of(cod);
    }

    /** Verifică dacă un județ (după cod) este în aria curentă (folosit la filtrări în memorie). */
    public static boolean permiteCod(Set<String> judetePermise, String judetCod) {
        if (judetePermise == null) {
            return true;
        }
        String cod = normalizeaza(judetCod);
        return cod != null && judetePermise.contains(cod);
    }

    public static String normalizeaza(String judetCod) {
        if (judetCod == null || judetCod.isBlank()) {
            return null;
        }
        return judetCod.trim().toUpperCase(Locale.ROOT);
    }
}
