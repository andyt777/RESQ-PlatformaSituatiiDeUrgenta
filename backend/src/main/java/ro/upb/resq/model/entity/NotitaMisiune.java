package ro.upb.resq.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** Notiță operațională pe cerere / misiune între coordonator și voluntar (IMPLEMENTARE.md — Etapa 3). */
@Entity
@Table(name = "notita_misiune")
public class NotitaMisiune {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cerere_id", nullable = false)
    private CerereAjutor cerere;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "misiune_id")
    private Misiune misiune;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "autor_id", nullable = false)
    private Utilizator autor;

    @Column(nullable = false, length = 1000)
    private String mesaj;

    @Column(name = "creata_la", nullable = false)
    private LocalDateTime creataLa;

    protected NotitaMisiune() {
    }

    public NotitaMisiune(CerereAjutor cerere, Misiune misiune, Utilizator autor, String mesaj) {
        this.cerere = cerere;
        this.misiune = misiune;
        this.autor = autor;
        this.mesaj = mesaj;
        this.creataLa = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public CerereAjutor getCerere() {
        return cerere;
    }

    public Misiune getMisiune() {
        return misiune;
    }

    public Utilizator getAutor() {
        return autor;
    }

    public String getMesaj() {
        return mesaj;
    }

    public LocalDateTime getCreataLa() {
        return creataLa;
    }
}
