package ro.upb.resq.model.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import ro.upb.resq.model.enums.CategorieDocument;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Document oficial curat (ISU, plan local, procedură ONG, normativ) încărcat exclusiv de ADMIN pentru RAG. */
@Entity
@Table(name = "document_oficial")
public class DocumentOficial {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "cod_document", nullable = false, unique = true, length = 60)
    private String codDocument;

    @Column(nullable = false, length = 200)
    private String titlu;

    @Column(nullable = false, length = 160)
    private String sursa;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private CategorieDocument categorie;

    @Column(nullable = false, length = 30)
    private String versiune;

    @Column(nullable = false)
    private boolean activ = true;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "incarcat_de_id")
    private Utilizator incarcatDe;

    @Column(name = "incarcat_la", nullable = false)
    private LocalDateTime incarcatLa;

    @OneToMany(mappedBy = "document", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("ordine ASC")
    private List<FragmentDocument> fragmente = new ArrayList<>();

    protected DocumentOficial() {
    }

    public DocumentOficial(String codDocument, String titlu, String sursa, CategorieDocument categorie,
                           String versiune, Utilizator incarcatDe, LocalDateTime incarcatLa) {
        this.codDocument = codDocument;
        this.titlu = titlu;
        this.sursa = sursa;
        this.categorie = categorie;
        this.versiune = versiune;
        this.incarcatDe = incarcatDe;
        this.incarcatLa = incarcatLa;
        this.activ = true;
    }

    public FragmentDocument adaugaFragment(String sectiune, int ordine, String continut,
                                           String vectorJson, String tokeniCuvinte) {
        FragmentDocument fragment = new FragmentDocument(this, sectiune, ordine, continut, vectorJson, tokeniCuvinte);
        this.fragmente.add(fragment);
        return fragment;
    }

    public void stergeFragmente() {
        this.fragmente.clear();
    }

    public Long getId() {
        return id;
    }

    public String getCodDocument() {
        return codDocument;
    }

    public String getTitlu() {
        return titlu;
    }

    public void setTitlu(String titlu) {
        this.titlu = titlu;
    }

    public String getSursa() {
        return sursa;
    }

    public void setSursa(String sursa) {
        this.sursa = sursa;
    }

    public CategorieDocument getCategorie() {
        return categorie;
    }

    public void setCategorie(CategorieDocument categorie) {
        this.categorie = categorie;
    }

    public String getVersiune() {
        return versiune;
    }

    public void setVersiune(String versiune) {
        this.versiune = versiune;
    }

    public boolean isActiv() {
        return activ;
    }

    public void setActiv(boolean activ) {
        this.activ = activ;
    }

    public Utilizator getIncarcatDe() {
        return incarcatDe;
    }

    public LocalDateTime getIncarcatLa() {
        return incarcatLa;
    }

    public List<FragmentDocument> getFragmente() {
        return Collections.unmodifiableList(fragmente);
    }
}
