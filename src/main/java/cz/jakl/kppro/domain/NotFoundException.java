package cz.jakl.kppro.domain;

public class NotFoundException extends DomainException {

    public NotFoundException(String what, Object id) {
        super(what + " " + id + " neexistuje.");
    }
}
