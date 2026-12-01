package cz.jakl.kppro.domain;

import jakarta.persistence.*;

import java.time.OffsetDateTime;

/** Přesun mezi sklady (F6); řádky = dvojice pohybů se stejným transfer_id (I6). */
@Entity
@Table(name = "stock_transfer")
public class StockTransfer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "from_warehouse_id")
    private Warehouse fromWarehouse;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "to_warehouse_id")
    private Warehouse toWarehouse;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    private String note;

    protected StockTransfer() {
    }

    public StockTransfer(Warehouse fromWarehouse, Warehouse toWarehouse, OffsetDateTime createdAt, String note) {
        if (fromWarehouse == toWarehouse
                || (fromWarehouse.getId() != null && fromWarehouse.getId().equals(toWarehouse.getId()))) {
            throw new BusinessRuleException("Zdrojový a cílový sklad musí být různé.");
        }
        this.fromWarehouse = fromWarehouse;
        this.toWarehouse = toWarehouse;
        this.createdAt = createdAt;
        this.note = note;
    }

    public Long getId() { return id; }
    public Warehouse getFromWarehouse() { return fromWarehouse; }
    public Warehouse getToWarehouse() { return toWarehouse; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public String getNote() { return note; }
}
