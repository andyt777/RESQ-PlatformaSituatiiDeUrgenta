package ro.upb.resq.model.entity;

/**
 * Entitate care apare in rapoarte: stie sa-si dea o eticheta scurta si judetul.
 */
public interface Raportabil {

    String etichetaRaport();

    Judet getJudet();
}
