package cz.jakl.kppro.persistence;

import cz.jakl.kppro.domain.report.CategoryTurnover;
import cz.jakl.kppro.domain.report.ReturnSummary;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Dotazy pro reporty (nativní SQL). Obrat = množství × snapshot ceny u expedovaných
 * objednávek podle data expedice (O8); produkt ve více kategoriích se započítá do každé (O7).
 */
@Repository
public class ReportRepository {

    @PersistenceContext
    private EntityManager em;

    @SuppressWarnings("unchecked")
    public List<CategoryTurnover> turnoverByCategory(OffsetDateTime from, OffsetDateTime to) {
        List<Object[]> rows = em.createNativeQuery("""
                        SELECT COALESCE(c.name, 'Bez kategorie') AS category,
                               SUM(oi.quantity)                  AS quantity,
                               SUM(oi.quantity * oi.unit_price)  AS turnover
                        FROM order_item oi
                        JOIN customer_order o ON o.id = oi.order_id
                        LEFT JOIN product_category pc ON pc.product_id = oi.product_id
                        LEFT JOIN category c ON c.id = pc.category_id
                        WHERE o.status = 'SHIPPED' AND NOT oi.cancelled
                          AND o.shipped_at >= :from AND o.shipped_at < :to
                        GROUP BY COALESCE(c.name, 'Bez kategorie')
                        ORDER BY turnover DESC, category
                        """)
                .setParameter("from", from)
                .setParameter("to", to)
                .getResultList();
        return rows.stream()
                .map(r -> new CategoryTurnover((String) r[0], ((Number) r[1]).longValue(), (BigDecimal) r[2]))
                .toList();
    }

    /** Celkový obrat bez zdvojení přes kategorie (O7). */
    public BigDecimal totalTurnover(OffsetDateTime from, OffsetDateTime to) {
        Object result = em.createNativeQuery("""
                        SELECT COALESCE(SUM(oi.quantity * oi.unit_price), 0)
                        FROM order_item oi
                        JOIN customer_order o ON o.id = oi.order_id
                        WHERE o.status = 'SHIPPED' AND NOT oi.cancelled
                          AND o.shipped_at >= :from AND o.shipped_at < :to
                        """)
                .setParameter("from", from)
                .setParameter("to", to)
                .getSingleResult();
        return (BigDecimal) result;
    }

    /** Vratky podle data vrácení (pohyb RETURN) v cenách, za které se zboží prodalo. */
    public ReturnSummary returns(OffsetDateTime from, OffsetDateTime to) {
        Object[] row = (Object[]) em.createNativeQuery("""
                        SELECT COALESCE(SUM(m.quantity), 0), COALESCE(SUM(m.quantity * oi.unit_price), 0)
                        FROM stock_movement m
                        JOIN order_item oi ON oi.id = m.order_item_id
                        WHERE m.type = 'RETURN' AND m.created_at >= :from AND m.created_at < :to
                        """)
                .setParameter("from", from)
                .setParameter("to", to)
                .getSingleResult();
        return new ReturnSummary(((Number) row[0]).longValue(), (BigDecimal) row[1]);
    }
}
