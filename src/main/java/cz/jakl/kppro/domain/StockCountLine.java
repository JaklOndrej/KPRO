package cz.jakl.kppro.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "stock_count_line")
public class StockCountLine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stock_count_id")
    private StockCount stockCount;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id")
    private Product product;

    @Column(nullable = false)
    private int expected;

    @Column(nullable = false)
    private int counted;

    protected StockCountLine() {
    }

    StockCountLine(StockCount stockCount, Product product, int expected, int counted) {
        if (counted < 0) {
            throw new BusinessRuleException("Napočítané množství nesmí být záporné.");
        }
        this.stockCount = stockCount;
        this.product = product;
        this.expected = expected;
        this.counted = counted;
    }

    public int getDifference() {
        return counted - expected;
    }

    public Long getId() { return id; }
    public StockCount getStockCount() { return stockCount; }
    public Product getProduct() { return product; }
    public int getExpected() { return expected; }
    public int getCounted() { return counted; }
}
