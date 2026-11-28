package ro.upb.resq.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "judet")
public class Judet {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Codul auto, ex. „B”, „CJ”, „GL”. */
    @Column(nullable = false, unique = true, length = 2)
    private String cod;

    @Column(nullable = false, length = 50)
    private String nume;

    protected Judet() {
    }

    public Judet(String cod, String nume) {
        this.cod = cod;
        this.nume = nume;
    }

    public Long getId() {
        return id;
    }

    public String getCod() {
        return cod;
    }

    public void setCod(String cod) {
        this.cod = cod;
    }

    public String getNume() {
        return nume;
    }

    public void setNume(String nume) {
        this.nume = nume;
    }
}
