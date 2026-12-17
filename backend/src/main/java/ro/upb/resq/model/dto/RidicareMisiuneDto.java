package ro.upb.resq.model.dto;

import ro.upb.resq.model.entity.RidicareMisiune;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/** O oprire de ridicare a resurselor (1 sau 2 per misiune, pentru Plan B împărțit). */
public record RidicareMisiuneDto(
        int ordine,
        Long adapostId,
        String adapostNume,
        String adapostAdresa,
        String judetCod,
        double distantaKm,
        List<ResursaCerutaDto> resurse
) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public static RidicareMisiuneDto din(RidicareMisiune ridicare) {
        List<ResursaCerutaDto> lista = ridicare.getResurse().stream()
                .map(rr -> new ResursaCerutaDto(
                        rr.getResursa().getId(),
                        rr.getResursa().getNume(),
                        rr.getCantitate(),
                        rr.getResursa().getUnitateMasura()))
                .toList();
        return new RidicareMisiuneDto(
                ridicare.getOrdine(),
                ridicare.getAdapost().getId(),
                ridicare.getAdapost().getNume(),
                ridicare.getAdapost().getAdresa(),
                ridicare.getAdapost().getJudet() == null ? null : ridicare.getAdapost().getJudet().getCod(),
                Math.round(ridicare.getDistantaKm() * 100.0) / 100.0,
                lista
        );
    }
}
