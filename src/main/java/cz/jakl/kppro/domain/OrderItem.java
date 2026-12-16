package cz.jakl.kppro.domain;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Položka objednávky — vazba M:N objednávka ↔ produkt s atributy.
 * {@code unitPrice} je snapshot ceny v okamžiku přidání (R2), změna ceníku ho nemění.
 */
@Entity
@Table(name = "order_item")
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id")
    private CustomerOrder order;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id")
    private Product product;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "unit_price", nullable = false, updatable = false)
    private BigDecimal unitPrice;

    @Column(nullable = false)
    private boolean cancelled;

    @Column(name = "returned_quantity", nullable = false)
    private int returnedQuantity;

    @OneToMany(mappedBy = "orderItem", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<OrderItemAllocation> allocations = new ArrayList<>();

    protected OrderItem() {
    }

    OrderItem(CustomerOrder order, Product product, int quantity, BigDecimal unitPrice) {
        if (quantity <= 0) {
            throw new BusinessRuleException("Množství musí být kladné.");
        }
        if (quantity > StockLevel.MAX_QUANTITY) {
            throw new BusinessRuleException("Na jedné položce může být nejvýše " + StockLevel.MAX_QUANTITY + " ks.");
        }
        this.order = order;
        this.product = product;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
    }

    public OrderItemAllocation allocate(Warehouse warehouse, int qty) {
        OrderItemAllocation allocation = new OrderItemAllocation(this, warehouse, qty);
        allocations.add(allocation);
        return allocation;
    }

    public void cancel() {
        cancelled = true;
    }

    public void registerReturn(int qty) {
        if (qty <= 0 || qty > getReturnableQuantity()) {
            throw new BusinessRuleException("Vrátit lze 1 až " + getReturnableQuantity() + " ks.");
        }
        returnedQuantity += qty;
    }

    public BigDecimal getLineTotal() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }

    public int getReturnableQuantity() {
        return quantity - returnedQuantity;
    }

    public Long getId() { return id; }
    public CustomerOrder getOrder() { return order; }
    public Product getProduct() { return product; }
    public int getQuantity() { return quantity; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public boolean isCancelled() { return cancelled; }
    public int getReturnedQuantity() { return returnedQuantity; }
    public List<OrderItemAllocation> getAllocations() { return allocations; }
}
