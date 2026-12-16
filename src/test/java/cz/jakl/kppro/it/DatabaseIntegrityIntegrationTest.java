package cz.jakl.kppro.it;

import cz.jakl.kppro.domain.*;
import cz.jakl.kppro.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Pravidla, která hlídá samotná DB (migrace V2, README I23), a zámky při souběhu (T5). */
class DatabaseIntegrityIntegrationTest extends IntegrationTestBase {

    @Autowired CatalogService catalog;
    @Autowired StockService stock;
    @Autowired OrderService orders;
    @Autowired CustomerService customers;

    private Product product(String code) {
        return catalog.createProduct(new CatalogService.ProductData(code, "Produkt " + code, null,
                new BigDecimal("10.00"), new BigDecimal("100.00"), 0, List.of()));
    }

    private long newOrder(Product p, int qty) {
        long customerId = customers.create(new CustomerService.CustomerData("Zákazník", null, null, null)).getId();
        long id = orders.create(customerId, null).getId();
        orders.addItem(id, p.getId(), qty, null);
        return id;
    }

    /** Spustí stejnou akci ve více vláknech naráz a vrátí, kolikrát prošla bez výjimky. */
    private static int runConcurrently(int threads, Callable<?> action) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            futures.add(pool.submit(() -> { start.await(); return action.call(); }));
        }
        start.countDown();
        int ok = 0;
        for (Future<?> f : futures) {
            try {
                f.get(30, TimeUnit.SECONDS);
                ok++;
            } catch (ExecutionException e) {
                assertThat(e.getCause()).isInstanceOf(DomainException.class);
            }
        }
        pool.shutdown();
        return ok;
    }

    // ------------------------------------------------------------------ zámky (souběh)

    @Test
    void doubleConfirmationOfSameOrderReservesOnlyOnce() throws Exception {
        Product p = product("VLAK");
        stock.receive(p.getId(), hk.getId(), 10, null);
        long orderId = newOrder(p, 3);

        int succeeded = runConcurrently(4, () -> orders.confirm(orderId));

        assertThat(succeeded).isEqualTo(1);          // ostatní už vidí CONFIRMED → InvalidOrderStateException
        assertThat(reserved(p.getId(), hk.getId())).isEqualTo(3);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM order_item_allocation", Integer.class)).isEqualTo(1);
    }

    @Test
    void doubleShipmentIssuesGoodsOnlyOnce() throws Exception {
        Product p = product("KONIK");
        stock.receive(p.getId(), hk.getId(), 5, null);
        long orderId = newOrder(p, 2);
        orders.confirm(orderId);
        orders.markPaid(orderId);

        int succeeded = runConcurrently(4, () -> { orders.ship(orderId); return null; });

        assertThat(succeeded).isEqualTo(1);
        assertThat(onHand(p.getId(), hk.getId())).isEqualTo(3);
        assertThat(stock.movements(p.getId(), null, MovementType.ISSUE, null, null, 0).items()).hasSize(1);
        assertThat(invariantViolations()).isZero();
    }

    @Test
    void concurrentTransfersNeverMoveMoreThanAvailable() throws Exception {
        Product p = product("KOST");
        stock.receive(p.getId(), trb.getId(), 5, null);

        int succeeded = runConcurrently(4, () ->
                stock.transfer(trb.getId(), hk.getId(), List.of(new StockService.TransferLine(p.getId(), 2)), null));

        assertThat(succeeded).isEqualTo(2);           // 2 × 2 ks z 5 ks, třetí a čtvrtý přesun neprojde
        assertThat(onHand(p.getId(), trb.getId())).isEqualTo(1);
        assertThat(onHand(p.getId(), hk.getId())).isEqualTo(4);
        assertThat(invariantViolations()).isZero();
    }

    // ------------------------------------------------------------------ pravidla v DB

    @Test
    void databaseRejectsIllegalOrderStatusTransition() {
        Product p = product("JOJO");
        long orderId = newOrder(p, 1);

        assertThatThrownBy(() -> jdbc.update(
                "UPDATE customer_order SET status = 'SHIPPED', shipped_at = now() WHERE id = ?", orderId))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("cannot move from NEW to SHIPPED");
    }

    @Test
    void databaseKeepsOrderItemPriceAndItemsOfConfirmedOrder() {
        Product p = product("KACA");
        stock.receive(p.getId(), hk.getId(), 5, null);
        long orderId = newOrder(p, 1);
        orders.confirm(orderId);

        assertThatThrownBy(() -> jdbc.update("UPDATE order_item SET unit_price = 1 WHERE order_id = ?", orderId))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("immutable");          // R2
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO order_item (order_id, product_id, quantity, unit_price) VALUES (?, ?, 1, 1)",
                orderId, p.getId()))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("only for NEW order");
    }

    @Test
    void databaseRejectsStockChangeWithoutMovement() {
        Product p = product("PAST");

        // „ruční oprava“ stavu bez pohybu by porušila dohledatelnost (R3)
        assertThatThrownBy(() -> jdbc.update(
                "UPDATE stock_level SET on_hand = 5 WHERE product_id = ? AND warehouse_id = ?", p.getId(), hk.getId()))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("does not match movements");
        assertThat(onHand(p.getId(), hk.getId())).isZero();
    }

    @Test
    void databaseRejectsReservationWithoutAllocation() {
        Product p = product("HLAV");
        stock.receive(p.getId(), hk.getId(), 5, null);

        assertThatThrownBy(() -> jdbc.update(
                "UPDATE stock_level SET reserved = 2 WHERE product_id = ? AND warehouse_id = ?", p.getId(), hk.getId()))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("does not match allocations");
    }

    @Test
    void productCodeIsUniqueIgnoringCaseInDatabase() {
        product("KAC-CER");

        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO product (code, name, purchase_price, sale_price) VALUES ('kac-cer', 'Kopie', 1, 1)
                """))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("ux_product_code_ci");
        assertThatThrownBy(() -> product("Kac-Cer")).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void wholeLifecycleIncludingCancelAndReturnPassesDatabaseChecks() {
        Product p = product("VAN");
        stock.receive(p.getId(), hk.getId(), 10, null);
        long cancelled = newOrder(p, 4);
        orders.confirm(cancelled);
        orders.cancel(cancelled, "rozmyslel si to");

        long shipped = newOrder(p, 3);
        orders.confirm(shipped);
        orders.markPaid(shipped);
        orders.ship(shipped);
        long itemId = orders.getDetail(shipped).order().getItems().getFirst().getId();
        orders.returnItem(shipped, itemId, 1, trb.getId(), "reklamace");

        assertThat(onHand(p.getId(), hk.getId())).isEqualTo(7);
        assertThat(onHand(p.getId(), trb.getId())).isEqualTo(1);
        assertThat(reserved(p.getId(), hk.getId())).isZero();
        assertThat(invariantViolations()).isZero();
    }
}
