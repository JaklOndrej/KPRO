package cz.jakl.kppro.domain;

/** Typ skladového pohybu (README 4.2). */
public enum MovementType {
    RECEIPT("Příjem"),
    ISSUE("Výdej"),
    TRANSFER_OUT("Přesun – výdej"),
    TRANSFER_IN("Přesun – příjem"),
    ADJUSTMENT("Inventurní korekce"),
    RETURN("Vratka");

    private final String label;

    MovementType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
