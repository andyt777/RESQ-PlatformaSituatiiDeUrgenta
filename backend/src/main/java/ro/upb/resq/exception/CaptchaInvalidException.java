package ro.upb.resq.exception;

public class CaptchaInvalidException extends RuntimeException {

    public CaptchaInvalidException(String mesaj) {
        super(mesaj);
    }
}
