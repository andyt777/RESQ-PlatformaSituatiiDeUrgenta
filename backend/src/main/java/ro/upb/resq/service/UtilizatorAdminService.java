package ro.upb.resq.service;

import jakarta.validation.ValidationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.audit.Auditat;
import ro.upb.resq.config.Validari;
import ro.upb.resq.exception.EmailExistentException;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.exception.TranzitieInvalidaException;
import ro.upb.resq.model.dto.UtilizatorDto;
import ro.upb.resq.model.dto.UtilizatorRequest;
import ro.upb.resq.model.entity.Judet;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.entity.Voluntar;
import ro.upb.resq.model.enums.Rol;
import ro.upb.resq.model.enums.TipActiune;
import ro.upb.resq.repository.JudetRepository;
import ro.upb.resq.repository.UtilizatorRepository;
import ro.upb.resq.repository.VoluntarRepository;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static ro.upb.resq.service.AuditService.detalii;

/** Administrarea conturilor (ADMIN). Parolele nu apar niciodată în DTO-uri sau în jurnal. */
@Service
public class UtilizatorAdminService {

    private final UtilizatorRepository utilizatori;
    private final VoluntarRepository voluntari;
    private final JudetRepository judete;
    private final PasswordEncoder encoder;
    private final AuditService audit;

    public UtilizatorAdminService(UtilizatorRepository utilizatori, VoluntarRepository voluntari,
                                  JudetRepository judete, PasswordEncoder encoder, AuditService audit) {
        this.utilizatori = utilizatori;
        this.voluntari = voluntari;
        this.judete = judete;
        this.encoder = encoder;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<UtilizatorDto> lista() {
        Map<Long, Voluntar> voluntarPeUtilizator = new HashMap<>();
        voluntari.findToateCuDetalii().forEach(v -> voluntarPeUtilizator.put(v.getUtilizator().getId(), v));
        return utilizatori.findAllByOrderByIdAsc().stream()
                .map(u -> UtilizatorDto.din(u, voluntarPeUtilizator.get(u.getId())))
                .toList();
    }

    @Transactional
    @Auditat(actiune = TipActiune.ADMINISTRARE_UTILIZATOR, entitate = "Utilizator", operatie = "CREARE")
    public UtilizatorDto creeaza(UtilizatorRequest cerere) {
        String email = normalizeaza(cerere.getEmail());
        if (utilizatori.existsByEmail(email)) {
            throw new EmailExistentException(email);
        }
        if (cerere.getParola() == null) {
            throw new ValidationException("parola: parola este obligatorie la crearea unui cont");
        }
        verificaLungimeaParolei(cerere.getParola());
        if (cerere.getRol() == Rol.VOLUNTAR) {
            verificaDateVoluntar(cerere);
        }
        Utilizator nou = new Utilizator(cerere.getNume(), email, encoder.encode(cerere.getParola()), cerere.getRol());
        if (cerere.getRol() == Rol.COORDONATOR && cerere.getJudeteCoduri() != null && !cerere.getJudeteCoduri().isEmpty()) {
            nou.inlocuiesteJudete(rezolvaJudete(cerere.getJudeteCoduri()));
        }
        Utilizator utilizator = utilizatori.save(nou);
        Voluntar voluntar = null;
        if (cerere.getRol() == Rol.VOLUNTAR) {
            voluntar = voluntari.save(new Voluntar(utilizator, judet(cerere.getJudetCod()),
                    cerere.getTelefon(), cerere.getAbilitati()));
        }
        return UtilizatorDto.din(utilizator, voluntar);
    }

    @Transactional
    public UtilizatorDto editeaza(Long id, UtilizatorRequest cerere) {
        Utilizator utilizator = utilizatori.findCuJudeteById(id)
                .orElseThrow(() -> new ResursaInexistentaException("Utilizator", id));
        Rol rolInainte = utilizator.getRol();
        verificaSchimbareaRolului(utilizator, cerere.getRol());

        String email = normalizeaza(cerere.getEmail());
        if (!email.equals(utilizator.getEmail()) && utilizatori.existsByEmail(email)) {
            throw new EmailExistentException(email);
        }
        utilizator.setNume(cerere.getNume());
        utilizator.setEmail(email);
        utilizator.setRol(cerere.getRol());
        if (cerere.getRol() == Rol.COORDONATOR) {
            if (cerere.getJudeteCoduri() != null) {
                utilizator.inlocuiesteJudete(rezolvaJudete(cerere.getJudeteCoduri()));
            }
        } else {
            utilizator.inlocuiesteJudete(Set.of());
        }
        boolean parolaSchimbata = cerere.getParola() != null;
        if (parolaSchimbata) {
            verificaLungimeaParolei(cerere.getParola());
            utilizator.schimbaParola(cerere.getParola(), encoder);
        }

        // Cu blocare: o alocare concurentă schimbă „disponibil”, iar flush-ul nostru nu trebuie s-o suprascrie.
        Voluntar voluntar = voluntari.findByUtilizatorIdPentruActualizare(id).orElse(null);
        if (voluntar != null) {
            actualizeazaVoluntar(voluntar, cerere);
        }
        audit.inregistreaza(TipActiune.ADMINISTRARE_UTILIZATOR, "Utilizator", id, detalii(
                "operatie", "EDITARE", "email", email, "rolInainte", rolInainte, "rolDupa", cerere.getRol(),
                "parolaSchimbata", parolaSchimbata));
        return UtilizatorDto.din(utilizator, voluntar);
    }

    /**
     * Un voluntar are profil propriu (telefon, județ, misiuni), deci rolul VOLUNTAR nu se
     * schimbă prin editare. Ultimul administrator nu poate pierde rolul (aplicația ar rămâne fără admin).
     */
    private void verificaSchimbareaRolului(Utilizator utilizator, Rol rolNou) {
        Rol rolVechi = utilizator.getRol();
        if (rolVechi == rolNou) {
            return;
        }
        if (rolVechi == Rol.VOLUNTAR || rolNou == Rol.VOLUNTAR) {
            throw new TranzitieInvalidaException("Rolul VOLUNTAR nu se poate schimba prin editare; creează un cont nou.");
        }
        if (rolVechi == Rol.ADMIN && utilizatori.countByRol(Rol.ADMIN) <= 1) {
            throw new TranzitieInvalidaException("Nu poți schimba rolul ultimului administrator.");
        }
    }

    private void actualizeazaVoluntar(Voluntar voluntar, UtilizatorRequest cerere) {
        if (cerere.getTelefon() != null) {
            voluntar.setTelefon(cerere.getTelefon());
        }
        if (cerere.getJudetCod() != null) {
            voluntar.setJudet(judet(cerere.getJudetCod()));
        }
        if (cerere.getAbilitati() != null && !cerere.getAbilitati().isEmpty()) {
            voluntar.setAbilitati(cerere.getAbilitati());
        }
    }

    private static void verificaLungimeaParolei(String parola) {
        if (!Validari.parolaIncapeInBcrypt(parola)) {
            throw new ValidationException("parola: are cel mult " + Validari.MAXIM_OCTETI_PAROLA
                    + " de octeți (o literă cu diacritice ocupă 2)");
        }
    }

    private static void verificaDateVoluntar(UtilizatorRequest cerere) {
        if (cerere.getTelefon() == null || cerere.getJudetCod() == null) {
            throw new ValidationException("Un voluntar are nevoie de telefon și județ.");
        }
    }

    private Set<Judet> rezolvaJudete(Set<String> coduri) {
        Set<Judet> rezultat = new LinkedHashSet<>();
        for (String cod : coduri) {
            if (cod != null && !cod.isBlank()) {
                rezultat.add(judet(cod.trim()));
            }
        }
        return rezultat;
    }

    private Judet judet(String cod) {
        return judete.findByCod(cod.toUpperCase(Locale.ROOT))
                .orElseThrow(() -> new ResursaInexistentaException("Județ", cod));
    }

    private static String normalizeaza(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
