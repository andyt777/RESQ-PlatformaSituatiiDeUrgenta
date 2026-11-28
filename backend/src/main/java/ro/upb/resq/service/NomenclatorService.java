package ro.upb.resq.service;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.model.dto.JudetDto;
import ro.upb.resq.model.dto.ResursaDto;
import ro.upb.resq.model.entity.Judet;
import ro.upb.resq.repository.JudetRepository;
import ro.upb.resq.repository.ResursaRepository;

import java.util.List;
import java.util.Locale;

/** Listele de bază: județele și resursele (publice, pentru formular) și administrarea județelor. */
@Service
public class NomenclatorService {

    private final JudetRepository judete;
    private final ResursaRepository resurse;

    public NomenclatorService(JudetRepository judete, ResursaRepository resurse) {
        this.judete = judete;
        this.resurse = resurse;
    }

    @Transactional(readOnly = true)
    public List<JudetDto> judete() {
        return judete.findAll(Sort.by("nume")).stream().map(JudetDto::din).toList();
    }

    @Transactional(readOnly = true)
    public List<ResursaDto> resurse() {
        return resurse.findAll(Sort.by("id")).stream().map(ResursaDto::din).toList();
    }

    @Transactional
    public JudetDto creeazaJudet(JudetDto cerere) {
        return JudetDto.din(judete.save(new Judet(cod(cerere), cerere.getNume())));
    }

    @Transactional
    public JudetDto editeazaJudet(Long id, JudetDto cerere) {
        Judet judet = judete.findById(id).orElseThrow(() -> new ResursaInexistentaException("Județ", id));
        judet.setCod(cod(cerere));
        judet.setNume(cerere.getNume());
        return JudetDto.din(judet);
    }

    /** Codurile se păstrează cu majuscule (un cod duplicat e prins de constrângerea UNIQUE → 409). */
    private static String cod(JudetDto cerere) {
        return cerere.getCod().toUpperCase(Locale.ROOT);
    }
}
