package cz.jakl.kppro.domain;

import java.util.EnumSet;
import java.util.Set;

/** Stav objednávky a povolené přechody (README 5.1). */
public enum OrderStatus {
    NEW("Nová"),
    CONFIRMED("Potvrzená"),
    PAID("Zaplacená"),
    SHIPPED("Expedovaná"),
    CANCELLED("Stornovaná"),
    REJECTED("Odmítnutá");

    private final String label;

    OrderStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public Set<OrderStatus> allowedNext() {
        return switch (this) {
            case NEW -> EnumSet.of(CONFIRMED, REJECTED, CANCELLED);
            case CONFIRMED -> EnumSet.of(PAID, CANCELLED);
            case PAID -> EnumSet.of(SHIPPED, CANCELLED);
            case SHIPPED, CANCELLED, REJECTED -> EnumSet.noneOf(OrderStatus.class);
        };
    }

    public boolean canMoveTo(OrderStatus next) {
        return allowedNext().contains(next);
    }

    /** Má objednávka v tomto stavu rezervované zásoby? */
    public boolean holdsReservation() {
        return this == CONFIRMED || this == PAID;
    }
}
