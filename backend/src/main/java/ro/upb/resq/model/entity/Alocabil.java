package ro.upb.resq.model.entity;

/**
 * Ceva ce poate fi alocat unei cereri de ajutor: o resursa sau un voluntar.
 */
public interface Alocabil {

    /** true daca obiectul poate fi folosit acum intr-o alocare. */
    boolean poateFiAlocat();
}
