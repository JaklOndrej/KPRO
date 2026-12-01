package cz.jakl.kppro.domain;

public class InvalidOrderStateException extends DomainException {

    public InvalidOrderStateException(OrderStatus current, String action) {
        super("Objednávku ve stavu „" + current.label() + "“ nelze " + action + ".");
    }
}
