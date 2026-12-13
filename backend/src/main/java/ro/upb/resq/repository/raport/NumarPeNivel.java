package ro.upb.resq.repository.raport;

import ro.upb.resq.model.enums.NivelUrgenta;

/** Proiecție pentru rapoarte: câte cereri au fost primite pe un nivel de urgență (GROUP BY în bază). */
public record NumarPeNivel(NivelUrgenta nivel, Long numar) {
}
