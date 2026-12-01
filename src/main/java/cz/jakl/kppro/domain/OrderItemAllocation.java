package cz.jakl.kppro.domain;

import jakarta.persistence.*;

/** Kolik kusů položky se rezervuje / vydává ze kterého skladu (F5, O1). */
@Entity
@Table(name = "order_item_allocation")
public class OrderItemAllocation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_item_id")
    private OrderItem orderItem;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "warehouse_id")
    private Warehouse warehouse;

    @Column(nullable = false)
    private int quantity;

    protected OrderItemAllocation() {
    }

    OrderItemAllocation(OrderItem orderItem, Warehouse warehouse, int quantity) {
        if (quantity <= 0) {
            throw new BusinessRuleException("Množství musí být kladné.");
        }
        this.orderItem = orderItem;
        this.warehouse = warehouse;
        this.quantity = quantity;
    }

    public Long getId() { return id; }
    public OrderItem getOrderItem() { return orderItem; }
    public Warehouse getWarehouse() { return warehouse; }
    public int getQuantity() { return quantity; }
}
