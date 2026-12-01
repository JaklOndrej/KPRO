package cz.jakl.kppro.domain;

/** Chybějící množství produktu (důvod odmítnutí objednávky). */
public record Shortage(String productCode, String productName, int requested, int available) {

    public int missing() {
        return requested - available;
    }
}
