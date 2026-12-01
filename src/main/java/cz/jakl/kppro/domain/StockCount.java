package cz.jakl.kppro.domain;

import jakarta.persistence.*;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

/** Inventura skladu (O3). */
@Entity
@Table(name = "stock_count")
public class StockCount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "warehouse_id")
    private Warehouse warehouse;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    private String note;

    @OneToMany(mappedBy = "stockCount", cascade = CascadeType.ALL)
    @OrderBy("id")
    private List<StockCountLine> lines = new ArrayList<>();

    protected StockCount() {
    }

    public StockCount(Warehouse warehouse, OffsetDateTime createdAt, String note) {
        this.warehouse = warehouse;
        this.createdAt = createdAt;
        this.note = note;
    }

    public StockCountLine addLine(Product product, int expected, int counted) {
        StockCountLine line = new StockCountLine(this, product, expected, counted);
        lines.add(line);
        return line;
    }

    public Long getId() { return id; }
    public Warehouse getWarehouse() { return warehouse; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public String getNote() { return note; }
    public List<StockCountLine> getLines() { return lines; }
}
