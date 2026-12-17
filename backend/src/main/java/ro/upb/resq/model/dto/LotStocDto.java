package ro.upb.resq.model.dto;

import ro.upb.resq.model.entity.LotStoc;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;

/** Lot de stoc perisabil ordonat FEFO (primul care expiră, primul care iese). */
public record LotStocDto(
        Long id,
        String codLot,
        int cantitate,
        LocalDate dataExpirare,
        boolean expiraInCurand
) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public static LotStocDto din(LotStoc lot, LocalDate azi, int zilePrag) {
        return new LotStocDto(
                lot.getId(),
                lot.getCodLot(),
                lot.getCantitate(),
                lot.getDataExpirare(),
                lot.expiraInCurand(azi, zilePrag)
        );
    }
}
