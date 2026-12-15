package ro.upb.resq.audit;

import ro.upb.resq.model.enums.TipActiune;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marchează o metodă de serviciu a cărei execuție reușită se înregistrează automat în jurnalul
 * de audit prin AOP ({@link AuditAspect}), în aceeași tranzacție cu operația de business.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Auditat {

    TipActiune actiune();

    String entitate();

    /** Operație descriptivă opțională inclusă în câmpul JSON „detalii” (ex. „CREARE”). */
    String operatie() default "";

    /** Dacă este true, id-ul entității auditate este id-ul utilizatorului autentificat curent. */
    boolean tintaUtilizatorCurent() default false;
}
