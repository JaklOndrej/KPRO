package cz.jakl.kppro.domain.report;

/** Souhrnný stav produktu přes všechny sklady (dashboard, seznam produktů). */
public record ProductStockSummary(Long productId, String code, String name, int minStock,
                                  long onHand, long reserved) {

    public long available() {
        return onHand - reserved;
    }

    /** Stav pro barevné zvýraznění („ať vidím, co hoří“). */
    public StockAlert alert() {
        return StockAlert.of(available(), minStock);
    }

    /** Kolik doobjednat, aby dostupné množství dosáhlo minima. */
    public long toOrder() {
        return Math.max(0, minStock - available());
    }
}
