package cz.jakl.kppro.domain;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

/** Objednávka (tabulka customer_order — ORDER je klíčové slovo SQL). */
@Entity
@Table(name = "customer_order")
public class CustomerOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 30, updatable = false)
    private String number;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id")
    private Customer customer;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderStatus status;

    @Column(name = "status_changed_at", nullable = false)
    private OffsetDateTime statusChangedAt;

    @Column(name = "shipped_at")
    private OffsetDateTime shippedAt;

    private String note;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<OrderItem> items = new ArrayList<>();

    protected CustomerOrder() {
    }

    public CustomerOrder(String number, Customer customer, String note, OffsetDateTime createdAt) {
        this.number = number;
        this.customer = customer;
        this.note = note;
        this.createdAt = createdAt;
        this.status = OrderStatus.NEW;
        this.statusChangedAt = createdAt;
    }

    public OrderItem addItem(Product product, int quantity, BigDecimal unitPrice) {
        OrderItem item = new OrderItem(this, product, quantity, unitPrice);
        items.add(item);
        return item;
    }

    public void removeItem(OrderItem item) {
        items.remove(item);
    }

    /** Změní stav, pokud je přechod povolený; vrací původní stav (pro historii). */
    public OrderStatus changeStatus(OrderStatus next, OffsetDateTime at, String action) {
        if (!status.canMoveTo(next)) {
            throw new InvalidOrderStateException(status, action);
        }
        OrderStatus previous = status;
        status = next;
        statusChangedAt = at;
        if (next == OrderStatus.SHIPPED) {
            shippedAt = at;
        }
        return previous;
    }

    public List<OrderItem> getActiveItems() {
        return items.stream().filter(i -> !i.isCancelled()).toList();
    }

    public BigDecimal getTotal() {
        return getActiveItems().stream()
                .map(OrderItem::getLineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public Long getId() { return id; }
    public String getNumber() { return number; }
    public Customer getCustomer() { return customer; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OrderStatus getStatus() { return status; }
    public OffsetDateTime getStatusChangedAt() { return statusChangedAt; }
    public OffsetDateTime getShippedAt() { return shippedAt; }
    public String getNote() { return note; }
    public List<OrderItem> getItems() { return items; }
}
