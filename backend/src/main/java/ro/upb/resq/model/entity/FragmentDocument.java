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

/** Fragment indexat dintr-un {@link DocumentOficial}, cu vector cosine portabil și tokeni pentru căutare hibridă. */
@Entity
@Table(name = "fragment_document")
public class FragmentDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "document_id", nullable = false)
    private DocumentOficial document;

    @Column(nullable = false, length = 160)
    private String sectiune;

    @Column(nullable = false)
    private int ordine;

    @Column(nullable = false, length = 4000)
    private String continut;

    @Column(name = "vector_json", nullable = false, columnDefinition = "TEXT")
    private String vectorJson;

    @Column(name = "tokeni_cuvinte", nullable = false, length = 2000)
    private String tokeniCuvinte;

    protected FragmentDocument() {
    }

    public FragmentDocument(DocumentOficial document, String sectiune, int ordine,
                            String continut, String vectorJson, String tokeniCuvinte) {
        this.document = document;
        this.sectiune = sectiune;
        this.ordine = ordine;
        this.continut = continut;
        this.vectorJson = vectorJson;
        this.tokeniCuvinte = tokeniCuvinte;
    }

    public Long getId() {
        return id;
    }

    public DocumentOficial getDocument() {
        return document;
    }

    public String getSectiune() {
        return sectiune;
    }

    public int getOrdine() {
        return ordine;
    }

    public String getContinut() {
        return continut;
    }

    public String getVectorJson() {
        return vectorJson;
    }

    public String getTokeniCuvinte() {
        return tokeniCuvinte;
    }
}
