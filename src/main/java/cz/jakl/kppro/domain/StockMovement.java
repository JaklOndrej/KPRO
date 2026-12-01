package cz.jakl.kppro.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;

import java.time.OffsetDateTime;

/**
 * Záznam v deníku pohybů — append-only, zdroj pravdy pro dohledatelnost (R3).
 * Vzniká jen továrními metodami, které hlídají znaménko a vazby podle typu.
 */
@Entity
@Immutable
@Table(name = "stock_movement")
public class StockMovement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id")
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "warehouse_id")
    private Warehouse warehouse;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MovementType type;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    private String reason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_item_allocation_id")
    private OrderItemAllocation allocation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_item_id")
    private OrderItem orderItem;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "transfer_id")
    private StockTransfer transfer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "stock_count_id")
    private StockCount stockCount;

    protected StockMovement() {
    }

    private StockMovement(Product product, Warehouse warehouse, MovementType type, int quantity,
                          OffsetDateTime createdAt, String reason) {
        this.product = product;
        this.warehouse = warehouse;
        this.type = type;
        this.quantity = quantity;
        this.createdAt = createdAt;
        this.reason = reason;
    }

    public static StockMovement receipt(Product p, Warehouse w, int qty, OffsetDateTime at, String reason) {
        return new StockMovement(p, w, MovementType.RECEIPT, positive(qty), at, reason);
    }

    public static StockMovement issue(OrderItemAllocation allocation, OffsetDateTime at) {
        OrderItem item = allocation.getOrderItem();
        StockMovement m = new StockMovement(item.getProduct(), allocation.getWarehouse(), MovementType.ISSUE,
                -positive(allocation.getQuantity()), at, "Expedice " + item.getOrder().getNumber());
        m.allocation = allocation;
        return m;
    }

    public static StockMovement transferOut(StockTransfer t, Product p, int qty) {
        StockMovement m = new StockMovement(p, t.getFromWarehouse(), MovementType.TRANSFER_OUT, -positive(qty),
                t.getCreatedAt(), t.getNote());
        m.transfer = t;
        return m;
    }

    public static StockMovement transferIn(StockTransfer t, Product p, int qty) {
        StockMovement m = new StockMovement(p, t.getToWarehouse(), MovementType.TRANSFER_IN, positive(qty),
                t.getCreatedAt(), t.getNote());
        m.transfer = t;
        return m;
    }

    public static StockMovement adjustment(StockCount count, Product p, int delta, String reason) {
        if (delta == 0) {
            throw new BusinessRuleException("Korekce s nulovým rozdílem se nezapisuje.");
        }
        if (reason == null || reason.isBlank()) {
            throw new BusinessRuleException("Inventurní korekce musí mít důvod.");
        }
        StockMovement m = new StockMovement(p, count.getWarehouse(), MovementType.ADJUSTMENT, delta,
                count.getCreatedAt(), reason);
        m.stockCount = count;
        return m;
    }

    public static StockMovement returned(OrderItem item, Warehouse w, int qty, OffsetDateTime at, String reason) {
        StockMovement m = new StockMovement(item.getProduct(), w, MovementType.RETURN, positive(qty), at, reason);
        m.orderItem = item;
        return m;
    }

    private static int positive(int qty) {
        if (qty <= 0) {
            throw new BusinessRuleException("Množství musí být kladné.");
        }
        return qty;
    }

    public Long getId() { return id; }
    public Product getProduct() { return product; }
    public Warehouse getWarehouse() { return warehouse; }
    public MovementType getType() { return type; }
    public int getQuantity() { return quantity; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public String getReason() { return reason; }
    public OrderItemAllocation getAllocation() { return allocation; }
    public OrderItem getOrderItem() { return orderItem; }
    public StockTransfer getTransfer() { return transfer; }
    public StockCount getStockCount() { return stockCount; }
}
