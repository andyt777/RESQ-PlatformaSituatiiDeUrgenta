package ro.upb.resq.repository.raport;

/** Proiecție pentru rapoarte: totalul distribuit (IESIRE) dintr-o resursă și numărul de mișcări. */
public record CantitatePeResursa(Long resursaId, Long cantitate, Long miscari) {
}
