package ro.upb.resq.model.dto;

import org.springframework.data.domain.Page;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import java.util.function.Function;

/** O pagină de rezultate, cu un format JSON stabil (nu depinde de structura internă a lui Page). */
public class PaginaDto<T extends Serializable> implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private List<T> continut;
    private int pagina;
    private int dimensiune;
    private long totalElemente;
    private int totalPagini;

    public PaginaDto() {
    }

    public static <E, T extends Serializable> PaginaDto<T> din(Page<E> pagina, Function<E, T> conversie) {
        PaginaDto<T> dto = new PaginaDto<>();
        dto.continut = pagina.getContent().stream().map(conversie).toList();
        dto.pagina = pagina.getNumber();
        dto.dimensiune = pagina.getSize();
        dto.totalElemente = pagina.getTotalElements();
        dto.totalPagini = pagina.getTotalPages();
        return dto;
    }

    public List<T> getContinut() {
        return continut;
    }

    public void setContinut(List<T> continut) {
        this.continut = continut;
    }

    public int getPagina() {
        return pagina;
    }

    public void setPagina(int pagina) {
        this.pagina = pagina;
    }

    public int getDimensiune() {
        return dimensiune;
    }

    public void setDimensiune(int dimensiune) {
        this.dimensiune = dimensiune;
    }

    public long getTotalElemente() {
        return totalElemente;
    }

    public void setTotalElemente(long totalElemente) {
        this.totalElemente = totalElemente;
    }

    public int getTotalPagini() {
        return totalPagini;
    }

    public void setTotalPagini(int totalPagini) {
        this.totalPagini = totalPagini;
    }
}
