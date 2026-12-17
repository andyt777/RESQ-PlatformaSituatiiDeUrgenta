package ro.upb.resq.service;

import jakarta.validation.ValidationException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.event.NotificareSistemEvent;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.exception.TranzitieInvalidaException;
import ro.upb.resq.model.entity.InscriereVoluntar;
import ro.upb.resq.model.entity.Judet;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.entity.Voluntar;
import ro.upb.resq.model.enums.Abilitate;
import ro.upb.resq.model.enums.Rol;
import ro.upb.resq.model.enums.StareInscriere;
import ro.upb.resq.model.enums.TipActiune;
import ro.upb.resq.repository.InscriereVoluntarRepository;
import ro.upb.resq.repository.JudetRepository;
import ro.upb.resq.repository.UtilizatorRepository;
import ro.upb.resq.repository.VoluntarRepository;
import ro.upb.resq.security.UtilizatorCurent;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static ro.upb.resq.service.AuditService.detalii;

/**
 * Fluxul de înscriere publică a voluntarilor + aprobare/respingere de către coordonator/admin
 * (IMPLEMENTARE.md — Etapa 5). La aprobare se creează contul VOLUNTAR + profilul Voluntar și
 * se emite evenimentul Observer către Outbox-ul de notificări.
 */
@Service
public class InscriereVoluntarService {

    private static final String ALFABET_PAROLA = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789!@";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final InscriereVoluntarRepository inscrieri;
    private final JudetRepository judete;
    private final UtilizatorRepository utilizatori;
    private final VoluntarRepository voluntari;
    private final PasswordEncoder encoder;
    private final ScopingJudetService scoping;
    private final UtilizatorCurent utilizatorCurent;
    private final AuditService audit;
    private final ApplicationEventPublisher evenimente;
    private final Clock clock;

    public InscriereVoluntarService(InscriereVoluntarRepository inscrieri,
                                    JudetRepository judete,
                                    UtilizatorRepository utilizatori,
                                    VoluntarRepository voluntari,
                                    PasswordEncoder encoder,
                                    ScopingJudetService scoping,
                                    UtilizatorCurent utilizatorCurent,
                                    AuditService audit,
                                    ApplicationEventPublisher evenimente,
                                    Clock clock) {
        this.inscrieri = inscrieri;
        this.judete = judete;
        this.utilizatori = utilizatori;
        this.voluntari = voluntari;
        this.encoder = encoder;
        this.scoping = scoping;
        this.utilizatorCurent = utilizatorCurent;
        this.audit = audit;
        this.evenimente = evenimente;
        this.clock = clock;
    }

    @Transactional
    public InscriereDto trimitePublic(String nume, String email, String telefon, String judetCod,
                                      String zona, String disponibilitateText, String motivatie,
                                      Set<Abilitate> abilitati, boolean consimtamantGdpr, String website) {
        if (website != null && !website.isBlank()) {
            throw new ValidationException("Cererea de înscriere nu a putut fi procesată.");
        }
        if (!consimtamantGdpr) {
            throw new ValidationException("Consimțământul GDPR este obligatoriu pentru înscrierea ca voluntar.");
        }
        String emailNorm = email.trim().toLowerCase(Locale.ROOT);
        if (utilizatori.existsByEmail(emailNorm)) {
            throw new TranzitieInvalidaException("Există deja un cont ResQ asociat acestui email.");
        }
        if (inscrieri.existsByEmailIgnoreCaseAndStare(emailNorm, StareInscriere.IN_ASTEPTARE)) {
            throw new TranzitieInvalidaException("Există deja o cerere de înscriere în așteptare pentru acest email.");
        }
        Judet judet = judete.findByCod(judetCod.trim().toUpperCase(Locale.ROOT))
                .orElseThrow(() -> new ResursaInexistentaException("Județ", judetCod));
        Set<Abilitate> ab = (abilitati == null || abilitati.isEmpty())
                ? EnumSet.of(Abilitate.LOGISTICA)
                : EnumSet.copyOf(abilitati);

        InscriereVoluntar salvata = inscrieri.save(new InscriereVoluntar(
                nume.trim(), emailNorm, telefon.trim(), judet, zona.trim(),
                disponibilitateText.trim(), motivatie == null ? null : motivatie.trim(),
                true, ab, LocalDateTime.now(clock)));
        return toDto(salvata, null);
    }

    @Transactional(readOnly = true)
    public List<InscriereDto> listeaza(StareInscriere stare) {
        Set<String> permise = scoping.judetePermise();
        List<InscriereVoluntar> toate = stare == null
                ? inscrieri.findAllByOrderByCreataLaDesc()
                : inscrieri.findByStareOrderByCreataLaDesc(stare);
        return toate.stream()
                .filter(i -> ScopingJudetService.permiteCod(permise, i.getJudet().getCod()))
                .map(i -> toDto(i, null))
                .toList();
    }

    @Transactional
    public InscriereDto aproba(Long id) {
        InscriereVoluntar ins = inscrieri.findWithDetaliiById(id)
                .orElseThrow(() -> new ResursaInexistentaException("Înscriere voluntar", id));
        scoping.verificaAccesJudet(ins.getJudet().getCod());
        if (ins.getStare() != StareInscriere.IN_ASTEPTARE) {
            throw new TranzitieInvalidaException("Înscrierea a fost deja procesată (" + ins.getStare() + ").");
        }
        if (utilizatori.existsByEmail(ins.getEmail())) {
            throw new TranzitieInvalidaException("Există deja un cont cu acest email.");
        }

        String parolaTemporara = genereazaParolaTemporara();
        Utilizator contNou = utilizatori.save(new Utilizator(
                ins.getNume(), ins.getEmail(), encoder.encode(parolaTemporara), Rol.VOLUNTAR));
        Voluntar voluntar = voluntari.save(new Voluntar(
                contNou, ins.getJudet(), ins.getTelefon(), ins.getAbilitati()));

        Utilizator decident = utilizatorCurent.obtine();
        ins.aproba(decident, LocalDateTime.now(clock));

        audit.inregistreaza(TipActiune.INSCRIERE_VOLUNTAR, "InscriereVoluntar", ins.getId(),
                detalii("decizie", "APROBATA", "voluntarId", voluntar.getId(), "judet", ins.getJudet().getCod()));

        evenimente.publishEvent(new NotificareSistemEvent(
                contNou.getId(),
                ins.getEmail(),
                ins.getTelefon(),
                "Bine ai venit în echipa ResQ!",
                "Înscrierea ta ca voluntar în județul " + ins.getJudet().getNume()
                        + " a fost aprobată. Poți intra în cont și să-ți pornești prima tură."
        ));
        return toDto(ins, parolaTemporara);
    }

    @Transactional
    public InscriereDto respinge(Long id, String motiv) {
        if (motiv == null || motiv.isBlank()) {
            throw new ValidationException("Motivul respingerii este obligatoriu.");
        }
        InscriereVoluntar ins = inscrieri.findWithDetaliiById(id)
                .orElseThrow(() -> new ResursaInexistentaException("Înscriere voluntar", id));
        scoping.verificaAccesJudet(ins.getJudet().getCod());
        if (ins.getStare() != StareInscriere.IN_ASTEPTARE) {
            throw new TranzitieInvalidaException("Înscrierea a fost deja procesată (" + ins.getStare() + ").");
        }
        Utilizator decident = utilizatorCurent.obtine();
        ins.respinge(decident, motiv.trim(), LocalDateTime.now(clock));

        audit.inregistreaza(TipActiune.INSCRIERE_VOLUNTAR, "InscriereVoluntar", ins.getId(),
                detalii("decizie", "RESPINSA", "motiv", motiv.trim()));
        return toDto(ins, null);
    }

    private static String genereazaParolaTemporara() {
        StringBuilder sb = new StringBuilder(12);
        sb.append("Rq!");
        for (int i = 0; i < 9; i++) {
            sb.append(ALFABET_PAROLA.charAt(RANDOM.nextInt(ALFABET_PAROLA.length())));
        }
        return sb.toString();
    }

    private static InscriereDto toDto(InscriereVoluntar i, String parolaTemporara) {
        return new InscriereDto(
                i.getId(), i.getNume(), i.getEmail(), i.getTelefon(),
                i.getJudet().getCod(), i.getJudet().getNume(), i.getZona(),
                i.getDisponibilitateText(), i.getMotivatie(), i.getAbilitati(),
                i.getStare().name(), i.getMotivRespingere(),
                i.getDecisaDe() == null ? null : i.getDecisaDe().getNume(),
                i.getCreataLa(), i.getDecisaLa(), parolaTemporara
        );
    }

    public record InscriereDto(
            Long id,
            String nume,
            String email,
            String telefon,
            String judetCod,
            String judetNume,
            String zona,
            String disponibilitateText,
            String motivatie,
            Set<Abilitate> abilitati,
            String stare,
            String motivRespingere,
            String decisaDe,
            LocalDateTime creataLa,
            LocalDateTime decisaLa,
            String parolaTemporara
    ) {
    }
}
