package cz.jakl.kppro.domain;

/** Porušení obchodního pravidla (neplatný vstup, neaktivní zákazník, …). */
public class BusinessRuleException extends DomainException {

    public BusinessRuleException(String message) {
        super(message);
    }
}
