package ro.upb.resq.exception;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.ValidationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSource;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import ro.upb.resq.model.dto.EroareDto;

import java.util.stream.Collectors;

/**
 * Transformă excepțiile în răspunsuri JSON uniforme. Câmpul „eroare” este
 * numele excepției fără sufixul „Exception” (ex. „StocInsuficient”).
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final MessageSource mesaje;

    public GlobalExceptionHandler(MessageSource mesaje) {
        this.mesaje = mesaje;
    }

    @ExceptionHandler(ResursaInexistentaException.class)
    public ResponseEntity<EroareDto> negasit(RuntimeException ex) {
        return raspunsLocalizat(HttpStatus.NOT_FOUND, ex);
    }

    @ExceptionHandler({StocInsuficientException.class, AdapostPlinException.class,
            VoluntarIndisponibilException.class, TranzitieInvalidaException.class, EmailExistentException.class})
    public ResponseEntity<EroareDto> conflict(RuntimeException ex) {
        return raspuns(HttpStatus.CONFLICT, ex);
    }

    @ExceptionHandler({CaptchaInvalidException.class, CodConfirmareInvalidException.class})
    public ResponseEntity<EroareDto> cerereGresita(RuntimeException ex) {
        return raspunsLocalizat(HttpStatus.BAD_REQUEST, ex);
    }

    /** @PreAuthorize refuzat: utilizatorul e logat, dar rolul lui nu are acces. */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<EroareDto> accesInterzis(AccessDeniedException ex) {
        return raspuns(HttpStatus.FORBIDDEN, "AccesInterzis",
                traduce("eroare.AccesInterzis", "Rolul tău nu are acces la această operație."));
    }

    /** Email sau parolă greșite la login. Mesaj identic în ambele cazuri, ca să nu dezvăluie conturile. */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<EroareDto> neautentificat(AuthenticationException ex) {
        return raspuns(HttpStatus.UNAUTHORIZED, "Neautentificat", ex.getMessage());
    }

    @ExceptionHandler(PreaMulteCereriException.class)
    public ResponseEntity<EroareDto> preaMulte(RuntimeException ex) {
        return raspunsLocalizat(HttpStatus.TOO_MANY_REQUESTS, ex);
    }

    /** Erorile de validare @Valid pe corpul cererii: toate câmpurile greșite într-un singur mesaj. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<EroareDto> validare(MethodArgumentNotValidException ex) {
        String mesaj = ex.getBindingResult().getFieldErrors().stream()
                .map(GlobalExceptionHandler::descrie)
                .sorted()
                .collect(Collectors.joining("; "));
        return raspuns(HttpStatus.BAD_REQUEST, "ValidareEsuata", mesaj);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<EroareDto> validareParametri(ConstraintViolationException ex) {
        // Doar mesajele, fără calea internă „metoda.parametru”.
        String mesaj = ex.getConstraintViolations().stream()
                .map(ConstraintViolation::getMessage)
                .sorted()
                .collect(Collectors.joining("; "));
        return raspuns(HttpStatus.BAD_REQUEST, "ValidareEsuata", mesaj);
    }

    /** Reguli de validare care depind de mai multe câmpuri, verificate în service. */
    @ExceptionHandler(ValidationException.class)
    public ResponseEntity<EroareDto> validareService(ValidationException ex) {
        return raspuns(HttpStatus.BAD_REQUEST, "ValidareEsuata", ex.getMessage());
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<EroareDto> validareMetoda(HandlerMethodValidationException ex) {
        String mesaj = ex.getAllErrors().stream()
                .map(MessageSourceResolvable::getDefaultMessage)
                .collect(Collectors.joining("; "));
        return raspuns(HttpStatus.BAD_REQUEST, "ValidareEsuata", mesaj);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class})
    public ResponseEntity<EroareDto> formatGresit(Exception ex) {
        return raspuns(HttpStatus.BAD_REQUEST, "FormatInvalid",
                traduce("eroare.FormatInvalid",
                        "Cererea nu are formatul așteptat. Verifică tipurile și valorile câmpurilor."));
    }

    /** Rândul era blocat de altă operație mai mult de 5 s (sau baza a detectat un deadlock). */
    @ExceptionHandler(PessimisticLockingFailureException.class) // include CannotAcquireLockException
    public ResponseEntity<EroareDto> blocareConcurenta(RuntimeException ex) {
        log.warn("Conflict de blocare: {}", ex.getMessage());
        return raspuns(HttpStatus.CONFLICT, "ConflictConcurent",
                traduce("eroare.ConflictConcurent.blocare",
                        "Datele sunt modificate chiar acum de altcineva. Reîncearcă peste câteva secunde."));
    }

    /** @Version: datele au fost modificate de altcineva între citire și salvare. */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<EroareDto> versiuneVeche(OptimisticLockingFailureException ex) {
        log.info("Conflict de versiune: {}", ex.getMessage());
        return raspuns(HttpStatus.CONFLICT, "ConflictConcurent",
                traduce("eroare.ConflictConcurent.versiune",
                        "Datele au fost modificate între timp de altcineva. Reîncarcă pagina și reîncearcă."));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<EroareDto> integritate(DataIntegrityViolationException ex) {
        log.warn("Încălcare de constrângere în baza de date: {}", ex.getMostSpecificCause().getMessage());
        return raspuns(HttpStatus.CONFLICT, "ConflictDate",
                traduce("eroare.ConflictDate", "Operația încalcă o regulă a datelor (ex. valoare duplicată)."));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<EroareDto> rutaInexistenta(NoResourceFoundException ex) {
        return raspuns(HttpStatus.NOT_FOUND, "RutaInexistenta",
                traduce("eroare.RutaInexistenta", "Endpoint inexistent."));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<EroareDto> metodaNepermisa(HttpRequestMethodNotSupportedException ex) {
        return raspuns(HttpStatus.METHOD_NOT_ALLOWED, "MetodaNepermisa", ex.getMessage());
    }

    /**
     * Ultima plasă de siguranță. Excepțiile Spring MVC care își știu deja codul HTTP
     * (415, 406 etc., prin interfața ErrorResponse) îl păstrează; restul devin 500,
     * cu detaliile doar în log, nu la client.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<EroareDto> neasteptata(Exception ex) {
        if (ex instanceof ErrorResponse eroareWeb) {
            HttpStatus status = HttpStatus.valueOf(eroareWeb.getStatusCode().value());
            return raspuns(status, "CerereInvalida", status.getReasonPhrase());
        }
        log.error("Eroare neașteptată", ex);
        return raspuns(HttpStatus.INTERNAL_SERVER_ERROR, "EroareInterna",
                traduce("eroare.EroareInterna", "A apărut o eroare neașteptată. Încearcă din nou."));
    }

    private ResponseEntity<EroareDto> raspunsLocalizat(HttpStatus status, RuntimeException ex) {
        String cod = ex.getClass().getSimpleName().replace("Exception", "");
        java.util.Locale locale = LocaleContextHolder.getLocale();
        // În română păstrăm mesajul specific (ex. „Cerere cu id X nu a fost găsită”); în EN/UK/HU localizăm din bundle.
        if (locale != null && !"ro".equalsIgnoreCase(locale.getLanguage())) {
            String tradus = mesaje.getMessage("eroare." + cod, null, null, locale);
            if (tradus != null) {
                return raspuns(status, cod, tradus);
            }
        }
        return raspuns(status, cod, ex.getMessage());
    }

    private String traduce(String cheie, String implicit) {
        java.util.Locale locale = LocaleContextHolder.getLocale();
        return mesaje.getMessage(cheie, null, implicit, locale);
    }

    private static ResponseEntity<EroareDto> raspuns(HttpStatus status, RuntimeException ex) {
        String cod = ex.getClass().getSimpleName().replace("Exception", "");
        return raspuns(status, cod, ex.getMessage());
    }

    private static ResponseEntity<EroareDto> raspuns(HttpStatus status, String cod, String mesaj) {
        return ResponseEntity.status(status).body(new EroareDto(cod, mesaj));
    }

    private static String descrie(FieldError eroare) {
        return eroare.getField() + ": " + eroare.getDefaultMessage();
    }
}
