package cz.jakl.kppro.domain;

/** Základ doménových chyb; prezentační vrstva je převádí na hlášku v UI (README 3.1). */
public abstract class DomainException extends RuntimeException {

    protected DomainException(String message) {
        super(message);
    }
}
