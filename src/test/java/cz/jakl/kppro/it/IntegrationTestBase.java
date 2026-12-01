package cz.jakl.kppro.it;

import cz.jakl.kppro.domain.Warehouse;
import cz.jakl.kppro.persistence.WarehouseRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Integrační testy proti skutečnému PostgreSQL v Dockeru (Testcontainers). Jeden kontejner pro
 * všechny testy; schéma z Flyway migrací bez demo dat (I1); před každým testem se tabulky vyprázdní.
 */
@SpringBootTest(properties = {
        "spring.flyway.locations=classpath:db/migration",
        "app.security.admin-password=test-admin",
        "app.security.warehouse-password=test-sklad"
})
abstract class IntegrationTestBase {

    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    static {
        POSTGRES.start();
    }

    @Autowired
    protected JdbcTemplate jdbc;

    @Autowired
    protected WarehouseRepository warehouseRepository;

    protected Warehouse hk;
    protected Warehouse trb;

    @BeforeEach
    void cleanDatabase() {
        // TRUNCATE nespouští řádkové triggery proti mazání — jen pro testy
        jdbc.execute("""
                TRUNCATE stock_movement, stock_count_line, stock_count, stock_transfer,
                         order_status_history, order_item_allocation, order_item, customer_order,
                         stock_level, product_category, product, category, customer, warehouse
                RESTART IDENTITY CASCADE
                """);
        hk = warehouseRepository.save(new Warehouse("HK", "Hradec", null, 1));
        trb = warehouseRepository.save(new Warehouse("TRB", "Třebechovice", null, 2));
    }

    /** Invariant z README 4.4: on_hand = SUM(pohyby) pro každou dvojici (produkt, sklad). */
    protected int invariantViolations() {
        Integer n = jdbc.queryForObject("""
                SELECT count(*) FROM stock_level sl
                LEFT JOIN (SELECT product_id, warehouse_id, SUM(quantity) AS s
                           FROM stock_movement GROUP BY product_id, warehouse_id) m
                       USING (product_id, warehouse_id)
                WHERE sl.on_hand <> COALESCE(m.s, 0)
                """, Integer.class);
        return n == null ? -1 : n;
    }

    protected int onHand(long productId, long warehouseId) {
        return jdbc.queryForObject("SELECT on_hand FROM stock_level WHERE product_id = ? AND warehouse_id = ?",
                Integer.class, productId, warehouseId);
    }

    protected int reserved(long productId, long warehouseId) {
        return jdbc.queryForObject("SELECT reserved FROM stock_level WHERE product_id = ? AND warehouse_id = ?",
                Integer.class, productId, warehouseId);
    }
}
