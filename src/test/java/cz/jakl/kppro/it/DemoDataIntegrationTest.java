package cz.jakl.kppro.it;

import cz.jakl.kppro.domain.OrderStatus;
import cz.jakl.kppro.service.OrderService;
import cz.jakl.kppro.service.ReportService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.PostgreSQLContainer;

import java.time.YearMonth;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Demo data (T6) se nahrají spolu se schématem stejně jako v {@code docker compose up} a musí splňovat
 * invarianty z README 4.4 — jinak by je pojistky v DB (V2) odmítly při první změně stavu.
 * Vlastní kontejner, protože ostatní integrační testy běží nad DB bez demo dat (I1).
 */
@SpringBootTest(properties = {
        "app.security.admin-password=test-admin",
        "app.security.warehouse-password=test-sklad"
})
class DemoDataIntegrationTest {

    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    static {
        POSTGRES.start();
    }

    @Autowired JdbcTemplate jdbc;
    @Autowired OrderService orders;
    @Autowired ReportService reports;

    private int count(String sql) {
        return jdbc.queryForObject(sql, Integer.class);
    }

    @Test
    void stockLevelsMatchMovementsAndReservations() {
        assertThat(count("""
                SELECT count(*) FROM stock_level sl
                WHERE sl.on_hand <> (SELECT COALESCE(SUM(m.quantity), 0) FROM stock_movement m
                                     WHERE m.product_id = sl.product_id AND m.warehouse_id = sl.warehouse_id)
                   OR sl.reserved <> (SELECT COALESCE(SUM(a.quantity), 0)
                                      FROM order_item_allocation a
                                      JOIN order_item oi ON oi.id = a.order_item_id
                                      JOIN customer_order o ON o.id = oi.order_id
                                      WHERE oi.product_id = sl.product_id AND a.warehouse_id = sl.warehouse_id
                                        AND NOT oi.cancelled AND o.status IN ('CONFIRMED', 'PAID'))
                """)).isZero();
        assertThat(count("SELECT count(*) FROM product p CROSS JOIN warehouse w "
                + "WHERE NOT EXISTS (SELECT 1 FROM stock_level s WHERE s.product_id = p.id AND s.warehouse_id = w.id)"))
                .isZero();   // I3
    }

    @Test
    void allocationsCoverItemsOfConfirmedOrders() {
        assertThat(count("""
                SELECT count(*) FROM order_item oi
                JOIN customer_order o ON o.id = oi.order_id
                WHERE o.status IN ('CONFIRMED', 'PAID', 'SHIPPED')
                  AND oi.quantity <> (SELECT COALESCE(SUM(a.quantity), 0)
                                      FROM order_item_allocation a WHERE a.order_item_id = oi.id)
                """)).isZero();
    }

    @Test
    void demoCoversEveryOrderStatus() {
        Map<OrderStatus, Long> byStatus = orders.search(null, null, 0).items().stream()
                .collect(Collectors.groupingBy(o -> o.status(), Collectors.counting()));
        assertThat(byStatus.keySet()).containsExactlyInAnyOrder(OrderStatus.values());
    }

    @Test
    void demoHasTurnoverAndReorderList() {
        assertThat(reports.turnover(YearMonth.of(2026, 11)).total()).isPositive();
        assertThat(reports.turnover(YearMonth.of(2026, 10)).total()).isPositive();
        assertThat(reports.dashboard().belowMinimum()).isNotEmpty();
    }

    @Test
    void newOrderFromDemoCanBeConfirmedUnderDatabaseChecks() {
        long id = jdbc.queryForObject("SELECT id FROM customer_order WHERE number = 'OBJ-2026-000014'", Long.class);

        assertThat(orders.confirm(id).confirmed()).isTrue();
    }
}
