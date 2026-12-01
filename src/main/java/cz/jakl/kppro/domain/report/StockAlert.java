package cz.jakl.kppro.domain.report;

/** Úroveň „hoření“ zásoby: nic dostupného / pod minimem / v pořádku. */
public enum StockAlert {
    OUT, LOW, OK;

    public static StockAlert of(long available, int minStock) {
        if (available <= 0) {
            return OUT;
        }
        return available < minStock ? LOW : OK;
    }
}
