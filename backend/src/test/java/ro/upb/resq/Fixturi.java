package ro.upb.resq;

import org.springframework.test.util.ReflectionTestUtils;
import ro.upb.resq.model.entity.Adapost;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.Judet;
import ro.upb.resq.model.entity.Resursa;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.entity.Voluntar;
import ro.upb.resq.model.enums.Abilitate;
import ro.upb.resq.model.enums.NivelUrgenta;
import ro.upb.resq.model.enums.Rol;

import java.time.LocalDateTime;
import java.util.Set;

/**
 * Entități de test cu id-uri setate. Id-urile sunt generate de baza de date și nu au setter
 * public (încapsulare), așa că în testele unitare le setăm prin reflecție.
 */
public final class Fixturi {

    private Fixturi() {
    }

    public static <T> T cuId(T entitate, long id) {
        ReflectionTestUtils.setField(entitate, "id", id);
        return entitate;
    }

    public static Judet galati() {
        return cuId(new Judet("GL", "Galați"), 19L);
    }

    public static Adapost adapost(long id, double lat, double lon, Judet judet) {
        return cuId(new Adapost("Adăpost " + id, "Str. " + id, lat, lon, 100, judet), id);
    }

    public static Voluntar voluntar(long id, Judet judet, Abilitate... abilitati) {
        Utilizator cont = cuId(new Utilizator("Voluntar " + id, "v" + id + "@resq.ro", "hash", Rol.VOLUNTAR), 100 + id);
        return cuId(new Voluntar(cont, judet, "0722000000", abilitati.length == 0 ? Set.of() : Set.of(abilitati)), id);
    }

    public static CerereAjutor cerere(long id, NivelUrgenta nivel, int persoane, boolean vulnerabili, boolean raniti,
                                      LocalDateTime creata, Judet judet) {
        CerereAjutor cerere = new CerereAjutor("RQ-2222" + (id % 10), "hash", "descriere de test", "adresă",
                45.43, 28.03, persoane, vulnerabili, raniti, nivel, judet);
        cerere.setDataCreare(creata);
        return cuId(cerere, id);
    }

    public static <R extends Resursa> R resursa(R resursa, long id) {
        return cuId(resursa, id);
    }
}
