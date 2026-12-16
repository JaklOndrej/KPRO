package cz.jakl.kppro.it;

import cz.jakl.kppro.domain.*;
import cz.jakl.kppro.domain.report.CategoryTurnover;
import cz.jakl.kppro.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StockIntegrationTest extends IntegrationTestBase {

    @Autowired CatalogService catalog;
    @Autowired StockService stock;
    @Autowired OrderService orders;
    @Autowired CustomerService customers;
    @Autowired ReportService reports;

    private Product product(String code, String price, List<Long> categoryIds) {
        return catalog.createProduct(new CatalogService.ProductData(code, "Produkt " + code, null,
                new BigDecimal("10.00"), new BigDecimal(price), 2, categoryIds));
    }

    private long customer() {
        return customers.create(new CustomerService.CustomerData("Testovací zákazník", null, null, null)).getId();
    }

    private long order(long customerId, Product p, int qty) {
        long id = orders.create(customerId, null).getId();
        orders.addItem(id, p.getId(), qty, null);
        return id;
    }

    @Test
    void fullOrderLifecycleWritesMovementsAndKeepsInvariant() {
        Product kaca = product("KAC", "129.00", List.of());
        stock.receive(kaca.getId(), hk.getId(), 2, "dodávka");
        stock.receive(kaca.getId(), trb.getId(), 5, "dodávka");
        long orderId = order(customer(), kaca, 4);

        assertThat(orders.confirm(orderId).confirmed()).isTrue();
        // Hradec nepokryje celou objednávku, garáž ano → celá z garáže (O1)
        assertThat(reserved(kaca.getId(), trb.getId())).isEqualTo(4);
        assertThat(reserved(kaca.getId(), hk.getId())).isZero();
        assertThat(onHand(kaca.getId(), trb.getId())).isEqualTo(5);

        orders.markPaid(orderId);
        orders.ship(orderId);

        assertThat(onHand(kaca.getId(), trb.getId())).isEqualTo(1);
        assertThat(reserved(kaca.getId(), trb.getId())).isZero();
        List<StockMovement> issues = stock.movements(kaca.getId(), null, MovementType.ISSUE, null, null, 0).items();
        assertThat(issues).singleElement().satisfies(m -> {
            assertThat(m.getWarehouse().getCode()).isEqualTo("TRB");   // F5
            assertThat(m.getQuantity()).isEqualTo(-4);
        });
        assertThat(invariantViolations()).isZero();
    }

    @Test
    void transferAndStockCountKeepInvariant() {
        Product p = product("KOST", "549.00", List.of());
        stock.receive(p.getId(), trb.getId(), 20, null);

        stock.transfer(trb.getId(), hk.getId(), List.of(new StockService.TransferLine(p.getId(), 5)), "do Hradce");
        stock.count(trb.getId(), Map.of(p.getId(), 12), Map.of(), "inventura garáže");

        assertThat(onHand(p.getId(), trb.getId())).isEqualTo(12);
        assertThat(onHand(p.getId(), hk.getId())).isEqualTo(5);
        assertThat(stock.movements(p.getId(), trb.getId(), MovementType.ADJUSTMENT, null, null, 0).items())
                .singleElement().extracting(StockMovement::getQuantity).isEqualTo(-3);
        assertThat(invariantViolations()).isZero();
    }

    @Test
    void databaseRejectsNegativeStockEvenWithoutApplication() {
        Product p = product("JOJO", "79.00", List.of());

        assertThatThrownBy(() -> jdbc.update(
                "UPDATE stock_level SET on_hand = -1 WHERE product_id = ?", p.getId()))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("ck_stock_level_on_hand");
    }

    @Test
    void movementsAreAppendOnlyAndCustomersCannotBeDeleted() {
        Product p = product("PAST", "149.00", List.of());
        stock.receive(p.getId(), hk.getId(), 3, null);
        long customerId = customer();

        assertThatThrownBy(() -> jdbc.update("UPDATE stock_movement SET quantity = 30"))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("not allowed");
        assertThatThrownBy(() -> jdbc.update("DELETE FROM stock_movement"))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("not allowed");
        assertThatThrownBy(() -> jdbc.update("DELETE FROM customer WHERE id = ?", customerId))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("not allowed");
    }

    @Test
    void turnoverCountsProductInEachOfItsCategories() {
        long toys = catalog.createCategory("Hračky", null).getId();
        long gifts = catalog.createCategory("Dárky", null).getId();
        Product kaca = product("KAC", "100.00", List.of(toys, gifts));
        Product jojo = product("JOJO", "50.00", List.of(toys));
        stock.receive(kaca.getId(), hk.getId(), 10, null);
        stock.receive(jojo.getId(), hk.getId(), 10, null);

        long orderId = orders.create(customer(), null).getId();
        orders.addItem(orderId, kaca.getId(), 2, null);
        orders.addItem(orderId, jojo.getId(), 1, null);
        orders.confirm(orderId);
        orders.markPaid(orderId);
        orders.ship(orderId);
        // změna ceníku po expedici report nezmění (R2)
        catalog.updateProduct(kaca.getId(), new CatalogService.ProductData("KAC", "Káča", null,
                new BigDecimal("10.00"), new BigDecimal("999.00"), 2, List.of(toys, gifts)));

        ReportService.TurnoverReport report = reports.turnover(YearMonth.now(ZoneId.of("Europe/Prague")));

        assertThat(report.rows()).extracting(CategoryTurnover::category, r -> r.turnover().intValue())
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple("Hračky", 250),
                        org.assertj.core.groups.Tuple.tuple("Dárky", 200));
        assertThat(report.total()).isEqualByComparingTo("250.00");      // každá položka jednou (O7)
        assertThat(report.categorySum()).isEqualByComparingTo("450.00");
        assertThat(report.returns().quantity()).isZero();

        // vratka obrat nemění, ukáže se zvlášť v ceně, za kterou se prodalo (I14)
        long itemId = orders.getDetail(orderId).order().getItems().getFirst().getId();
        orders.returnItem(orderId, itemId, 1, hk.getId(), "reklamace");
        report = reports.turnover(YearMonth.now(ZoneId.of("Europe/Prague")));
        assertThat(report.total()).isEqualByComparingTo("250.00");
        assertThat(report.returns().quantity()).isEqualTo(1);
        assertThat(report.returns().value()).isEqualByComparingTo("100.00");
        assertThat(report.totalAfterReturns()).isEqualByComparingTo("150.00");
    }

    /** Dvě souběžná potvrzení o poslední kus: zámek řádku stavu (T5) pustí jen jedno. */
    @Test
    void concurrentConfirmationsDoNotSellTheSamePieceTwice() throws Exception {
        Product konik = product("KONIK", "3290.00", List.of());
        stock.receive(konik.getId(), hk.getId(), 1, null);
        long customerId = customer();
        long first = order(customerId, konik, 1);
        long second = order(customerId, konik, 1);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        Callable<Boolean> confirmFirst = () -> { start.await(); return orders.confirm(first).confirmed(); };
        Callable<Boolean> confirmSecond = () -> { start.await(); return orders.confirm(second).confirmed(); };
        Future<Boolean> a = pool.submit(confirmFirst);
        Future<Boolean> b = pool.submit(confirmSecond);
        start.countDown();
        List<Boolean> results = List.of(a.get(30, TimeUnit.SECONDS), b.get(30, TimeUnit.SECONDS));
        pool.shutdown();

        assertThat(results).containsExactlyInAnyOrder(true, false);
        assertThat(reserved(konik.getId(), hk.getId())).isEqualTo(1);
        assertThat(onHand(konik.getId(), hk.getId())).isEqualTo(1);
        assertThat(List.of(orders.getDetail(first).order().getStatus(), orders.getDetail(second).order().getStatus()))
                .containsExactlyInAnyOrder(OrderStatus.CONFIRMED, OrderStatus.REJECTED);
    }
}
