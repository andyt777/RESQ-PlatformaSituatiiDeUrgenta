package ro.upb.resq.model.dto;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Rezumatul predării de tură pentru ultimele X ore (implicit 8 ore, varianta deterministă fără LLM —
 * IMPLEMENTARE.md Etapa 3).
 */
public record PredareTuraDto(
        int oreAnalizate,
        LocalDateTime generatLa,
        long cereriPrimite,
        long cereriRezolvate,
        long cereriCriticeActive,
        long misiuniBlocate,
        long incidenteActive,
        List<StocCriticPredareDto> stocuriInScadere,
        List<String> loturiExpiraCurand,
        List<String> puncteAtentie
) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public record StocCriticPredareDto(
            Long stocId,
            Long adapostId,
            String adapostNume,
            String judetCod,
            String resursaNume,
            int cantitate,
            String unitateMasura,
            Double oreRamaseEstimat
    ) implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;
    }
}
