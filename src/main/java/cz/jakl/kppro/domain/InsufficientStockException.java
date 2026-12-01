package cz.jakl.kppro.domain;

import java.util.List;
import java.util.stream.Collectors;

/** Nedostatek zásob (F4, R1). */
public class InsufficientStockException extends DomainException {

    private final List<Shortage> shortages;

    public InsufficientStockException(List<Shortage> shortages) {
        super("Nedostatek zásob: " + shortages.stream()
                .map(s -> s.productCode() + " (požadováno " + s.requested() + ", dostupné " + s.available() + ")")
                .collect(Collectors.joining(", ")));
        this.shortages = List.copyOf(shortages);
    }

    public List<Shortage> getShortages() {
        return shortages;
    }
}
