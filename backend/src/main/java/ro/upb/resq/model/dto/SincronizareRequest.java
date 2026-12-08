package ro.upb.resq.model.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/** Lotul de acțiuni făcute offline de voluntar, trimis în ordine la reconectare. */
public class SincronizareRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotNull(message = "Lista de acțiuni este obligatorie.")
    @Size(max = 100, message = "Se pot sincroniza cel mult 100 de acțiuni odată.")
    private List<@Valid @NotNull ActiuneOfflineRequest> actiuni = new ArrayList<>();

    public SincronizareRequest() {
    }

    public SincronizareRequest(List<ActiuneOfflineRequest> actiuni) {
        this.actiuni = actiuni == null ? new ArrayList<>() : new ArrayList<>(actiuni);
    }

    public List<ActiuneOfflineRequest> getActiuni() {
        return actiuni;
    }

    public void setActiuni(List<ActiuneOfflineRequest> actiuni) {
        this.actiuni = actiuni == null ? new ArrayList<>() : actiuni;
    }
}
