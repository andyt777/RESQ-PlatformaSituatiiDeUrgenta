package ro.upb.resq.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.exception.TranzitieInvalidaException;
import ro.upb.resq.model.dto.UtilizatorDto;
import ro.upb.resq.model.entity.Voluntar;
import ro.upb.resq.repository.MisiuneRepository;
import ro.upb.resq.repository.VoluntarRepository;
import ro.upb.resq.security.UtilizatorCurent;

import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class VoluntarService {

    private final VoluntarRepository voluntari;
    private final MisiuneRepository misiuni;
    private final UtilizatorCurent utilizatorCurent;
    private final ScopingJudetService scoping;

    @Autowired
    public VoluntarService(VoluntarRepository voluntari, MisiuneRepository misiuni,
                           UtilizatorCurent utilizatorCurent, ScopingJudetService scoping) {
        this.voluntari = voluntari;
        this.misiuni = misiuni;
        this.utilizatorCurent = utilizatorCurent;
        this.scoping = scoping;
    }

    VoluntarService(VoluntarRepository voluntari, MisiuneRepository misiuni, UtilizatorCurent utilizatorCurent) {
        this(voluntari, misiuni, utilizatorCurent, null);
    }

    /** Profilul voluntarului logat (inclusiv disponibilitatea curentă, pentru comutatorul din interfață). */
    @Transactional(readOnly = true)
    public UtilizatorDto profilCurent() {
        Long utilizatorId = utilizatorCurent.id();
        Voluntar voluntar = voluntari.findByUtilizatorId(utilizatorId)
                .orElseThrow(() -> new ResursaInexistentaException("Profil de voluntar pentru utilizatorul", utilizatorId));
        return UtilizatorDto.din(voluntar.getUtilizator(), voluntar);
    }

    /** Lista voluntarilor (filtrabilă după județ și disponibilitate), pentru schimbarea alocării. */
    @Transactional(readOnly = true)
    public List<UtilizatorDto> lista(String judetCod, Boolean disponibil) {
        String cod = judetCod == null || judetCod.isBlank() ? null : judetCod.strip().toUpperCase(Locale.ROOT);
        Set<String> permise = scoping == null ? null : scoping.rezolvaFiltruJudet(cod);
        if (permise != null && permise.isEmpty()) {
            return List.of();
        }
        return voluntari.findFiltrati(cod, disponibil).stream()
                .filter(v -> ScopingJudetService.permiteCod(permise, v.getJudet().getCod()))
                .map(v -> UtilizatorDto.din(v.getUtilizator(), v))
                .toList();
    }

    /**
     * Voluntarul logat își schimbă disponibilitatea (doar pe el însuși). Cât are o misiune în curs
     * nu se poate declara disponibil, altfel ar primi o a doua misiune în paralel.
     */
    @Transactional
    public UtilizatorDto schimbaDisponibilitatea(boolean disponibil) {
        Long utilizatorId = utilizatorCurent.id();
        Voluntar voluntar = voluntari.findByUtilizatorIdPentruActualizare(utilizatorId)
                .orElseThrow(() -> new ResursaInexistentaException("Profil de voluntar pentru utilizatorul", utilizatorId));
        if (disponibil && misiuni.countByVoluntarIdAndStatusIn(voluntar.getId(), MisiuneService.IN_CURS) > 0) {
            throw new TranzitieInvalidaException("Ai o misiune în desfășurare; finalizeaz-o înainte să devii disponibil.");
        }
        voluntar.setDisponibil(disponibil);
        return UtilizatorDto.din(voluntar.getUtilizator(), voluntar);
    }
}
