package cz.jakl.kppro.service;

import cz.jakl.kppro.domain.*;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

/** Testovací data pro jednotkové testy (bez DB — id se nastavují reflexí). */
final class Fixtures {

    static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-15T10:00:00Z"), ZoneId.of("Europe/Prague"));

    private Fixtures() {
    }

    static <T> T withId(T entity, long id) {
        ReflectionTestUtils.setField(entity, "id", id);
        return entity;
    }

    static Warehouse warehouse(long id, String code, int priority) {
        return withId(new Warehouse(code, code, null, priority), id);
    }

    static Product product(long id, String code, String salePrice) {
        return withId(new Product(code, "Produkt " + code, null, new BigDecimal("10.00"),
                new BigDecimal(salePrice), 0), id);
    }

    static StockLevel level(Product product, Warehouse warehouse, int onHand, int reserved) {
        StockLevel level = new StockLevel(product, warehouse);
        ReflectionTestUtils.setField(level, "onHand", onHand);
        ReflectionTestUtils.setField(level, "reserved", reserved);
        return level;
    }

    static Customer customer(long id, boolean active) {
        Customer c = withId(new Customer("Zákazník " + id, null, null, null, null), id);
        if (!active) {
            c.deactivate();
        }
        return c;
    }

    static CustomerOrder order(long id, Customer customer) {
        return withId(new CustomerOrder("OBJ-TEST-" + id, customer, null,
                java.time.OffsetDateTime.now(CLOCK)), id);
    }

    static OrderItem item(CustomerOrder order, long id, Product product, int quantity) {
        return withId(order.addItem(product, quantity, product.getSalePrice()), id);
    }

    static void setStatus(CustomerOrder order, OrderStatus status) {
        ReflectionTestUtils.setField(order, "status", status);
    }
}
