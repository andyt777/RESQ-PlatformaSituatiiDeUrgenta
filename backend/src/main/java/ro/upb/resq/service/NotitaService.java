package ro.upb.resq.service;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.model.dto.NotitaDto;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.Misiune;
import ro.upb.resq.model.entity.NotitaMisiune;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.enums.Rol;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.MisiuneRepository;
import ro.upb.resq.repository.NotitaMisiuneRepository;
import ro.upb.resq.security.UtilizatorCurent;

import java.util.List;

/**
 * Notițe operaționale pe cerere și misiune între coordonator și voluntar (IMPLEMENTARE.md — Etapa 3).
 * Coordonatorul accesează doar cererile din județele sale; voluntarul doar propriile misiuni.
 */
@Service
public class NotitaService {

    private final NotitaMisiuneRepository notite;
    private final CerereAjutorRepository cereri;
    private final MisiuneRepository misiuni;
    private final UtilizatorCurent utilizatorCurent;
    private final ScopingJudetService scoping;
    private final EvenimenteSseService sse;

    public NotitaService(NotitaMisiuneRepository notite, CerereAjutorRepository cereri,
                         MisiuneRepository misiuni, UtilizatorCurent utilizatorCurent,
                         ScopingJudetService scoping, EvenimenteSseService sse) {
        this.notite = notite;
        this.cereri = cereri;
        this.misiuni = misiuni;
        this.utilizatorCurent = utilizatorCurent;
        this.scoping = scoping;
        this.sse = sse;
    }

    @Transactional(readOnly = true)
    public List<NotitaDto> pentruCerere(Long cerereId) {
        CerereAjutor cerere = gasesteCerereCuAcces(cerereId);
        return notite.findByCerereIdOrderByCreataLaAsc(cerere.getId()).stream()
                .map(NotitaDto::din)
                .toList();
    }

    @Transactional
    public NotitaDto adaugaLaCerere(Long cerereId, String mesaj) {
        CerereAjutor cerere = gasesteCerereCuAcces(cerereId);
        Misiune misiune = misiuni.findByCerereId(cerereId).orElse(null);
        Utilizator autor = utilizatorCurent.obtine();
        NotitaMisiune salvata = notite.save(new NotitaMisiune(cerere, misiune, autor, mesaj.trim()));
        sse.publica("NOTITA_NOUA", cerere.getJudet().getCod(), cerere.getId(),
                "Notiță nouă pe " + cerere.getCodUrmarire() + " de la " + autor.getNume());
        return NotitaDto.din(salvata);
    }

    @Transactional(readOnly = true)
    public List<NotitaDto> pentruMisiune(Long misiuneId) {
        Misiune misiune = gasesteMisiuneCuAcces(misiuneId);
        return notite.findByCerereIdOrderByCreataLaAsc(misiune.getCerere().getId()).stream()
                .map(NotitaDto::din)
                .toList();
    }

    @Transactional
    public NotitaDto adaugaLaMisiune(Long misiuneId, String mesaj) {
        Misiune misiune = gasesteMisiuneCuAcces(misiuneId);
        Utilizator autor = utilizatorCurent.obtine();
        NotitaMisiune salvata = notite.save(new NotitaMisiune(misiune.getCerere(), misiune, autor, mesaj.trim()));
        sse.publica("NOTITA_NOUA", misiune.getCerere().getJudet().getCod(), misiune.getCerere().getId(),
                "Notiță nouă de la " + autor.getNume() + " pe misiunea #" + misiune.getId());
        return NotitaDto.din(salvata);
    }

    private CerereAjutor gasesteCerereCuAcces(Long cerereId) {
        CerereAjutor cerere = cereri.findById(cerereId)
                .orElseThrow(() -> new ResursaInexistentaException("Cerere", cerereId));
        scoping.verificaAccesJudet(cerere.getJudet().getCod());
        return cerere;
    }

    private Misiune gasesteMisiuneCuAcces(Long misiuneId) {
        Misiune misiune = misiuni.findById(misiuneId)
                .orElseThrow(() -> new ResursaInexistentaException("Misiune", misiuneId));
        var identitate = utilizatorCurent.identitate()
                .orElseThrow(() -> new AccessDeniedException("Autentificare necesară."));
        if (identitate.rol() == Rol.VOLUNTAR) {
            if (!misiune.apartineUtilizatorului(identitate.id())) {
                throw new AccessDeniedException("Misiunea nu îți aparține.");
            }
        } else {
            scoping.verificaAccesJudet(misiune.getCerere().getJudet().getCod());
        }
        return misiune;
    }
}
