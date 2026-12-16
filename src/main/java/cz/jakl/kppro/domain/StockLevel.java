package cz.jakl.kppro.domain;

import jakarta.persistence.*;

/**
 * Aktuální stav produktu ve skladu. Mění ho jen aplikační služba spolu se zápisem
 * pohybu (R3); metody zde hlídají, aby stav nikdy nebyl neplatný (R1, O3).
 */
@Entity
@Table(name = "stock_level")
public class StockLevel {

    /** Horní mez množství (stav i jedna operace) — zachytí překlep dřív, než přeteče číslo v DB. */
    public static final int MAX_QUANTITY = 1_000_000;

    @EmbeddedId
    private StockLevelId id;

    @MapsId("productId")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id")
    private Product product;

    @MapsId("warehouseId")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "warehouse_id")
    private Warehouse warehouse;

    @Column(name = "on_hand", nullable = false)
    private int onHand;

    @Column(nullable = false)
    private int reserved;

    protected StockLevel() {
    }

    public StockLevel(Product product, Warehouse warehouse) {
        this.id = new StockLevelId(product.getId(), warehouse.getId());
        this.product = product;
        this.warehouse = warehouse;
    }

    /** Dostupné = fyzický stav − rezervace (O2). */
    public int getAvailable() {
        return onHand - reserved;
    }

    public void increase(int quantity) {
        requirePositive(quantity);
        if (quantity > MAX_QUANTITY - onHand) {
            throw new BusinessRuleException("Stav skladu nesmí přesáhnout " + MAX_QUANTITY + " ks.");
        }
        onHand += quantity;
    }

    /** Fyzický odběr nerezervovaného zboží (přesun, inventurní manko). */
    public void decreaseUnreserved(int quantity) {
        requirePositive(quantity);
        if (quantity > getAvailable()) {
            throw new BusinessRuleException("Dostupných je jen " + getAvailable()
                    + " ks (požadováno " + quantity + ").");
        }
        onHand -= quantity;
    }

    public void reserve(int quantity) {
        requirePositive(quantity);
        if (quantity > getAvailable()) {
            throw new BusinessRuleException("Nelze rezervovat " + quantity + " ks, dostupných je "
                    + getAvailable() + ".");
        }
        reserved += quantity;
    }

    public void releaseReservation(int quantity) {
        requirePositive(quantity);
        if (quantity > reserved) {
            throw new IllegalStateException("Uvolnění větší než rezervace.");
        }
        reserved -= quantity;
    }

    /** Výdej rezervovaného zboží při expedici: sníží fyzický stav i rezervaci. */
    public void issueReserved(int quantity) {
        releaseReservation(quantity);
        onHand -= quantity;
    }

    private static void requirePositive(int quantity) {
        if (quantity <= 0) {
            throw new BusinessRuleException("Množství musí být kladné.");
        }
    }

    public StockLevelId getId() { return id; }
    public Product getProduct() { return product; }
    public Warehouse getWarehouse() { return warehouse; }
    public int getOnHand() { return onHand; }
    public int getReserved() { return reserved; }
}
