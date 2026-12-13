package ro.upb.resq.repository.raport;

import java.time.LocalDateTime;

/** Proiecție pentru rapoarte: doar cele două momente necesare timpului de rezolvare, fără entitatea întreagă. */
public record IntervalRezolvare(LocalDateTime dataCreare, LocalDateTime dataRezolvare) {
}
