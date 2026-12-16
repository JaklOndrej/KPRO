package cz.jakl.kppro.service;

import cz.jakl.kppro.domain.OrderStatus;
import cz.jakl.kppro.domain.report.CategoryTurnover;
import cz.jakl.kppro.domain.report.OrderSummary;
import cz.jakl.kppro.domain.report.ProductStockSummary;
import cz.jakl.kppro.domain.report.ReturnSummary;
import cz.jakl.kppro.persistence.CustomerOrderRepository;
import cz.jakl.kppro.persistence.ReportRepository;
import cz.jakl.kppro.persistence.StockLevelRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class ReportService {

    private final StockLevelRepository stockLevels;
    private final CustomerOrderRepository orders;
    private final ReportRepository reports;
    private final Clock clock;

    public ReportService(StockLevelRepository stockLevels, CustomerOrderRepository orders,
                         ReportRepository reports, Clock clock) {
        this.stockLevels = stockLevels;
        this.orders = orders;
        this.reports = reports;
        this.clock = clock;
    }

    /** Úvodní stránka: co doobjednat (F7), objednávky k vyřízení a poslední objednávky. */
    public Dashboard dashboard() {
        Map<OrderStatus, Long> counts = new EnumMap<>(OrderStatus.class);
        orders.countByStatus().forEach(c -> counts.put(c.status(), c.count()));
        return new Dashboard(stockLevels.findBelowMinimum(), counts,
                orders.search(null, null, null, PageRequest.of(0, 10)).getContent());
    }

    /** Obrat po kategoriích za měsíc (F8, O7, O8). */
    public TurnoverReport turnover(YearMonth month) {
        OffsetDateTime from = month.atDay(1).atStartOfDay(clock.getZone()).toOffsetDateTime();
        OffsetDateTime to = month.plusMonths(1).atDay(1).atStartOfDay(clock.getZone()).toOffsetDateTime();
        List<CategoryTurnover> rows = reports.turnoverByCategory(from, to);
        BigDecimal categorySum = rows.stream().map(CategoryTurnover::turnover).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new TurnoverReport(month, rows, reports.totalTurnover(from, to), categorySum,
                reports.returns(from, to));
    }

    public YearMonth currentMonth() {
        return YearMonth.now(clock);
    }

    public record Dashboard(List<ProductStockSummary> belowMinimum, Map<OrderStatus, Long> orderCounts,
                            List<OrderSummary> recentOrders) {

        /** Počet objednávek ve stavu; 0, když žádná není. */
        public long count(OrderStatus status) {
            return orderCounts.getOrDefault(status, 0L);
        }
    }

    /**
     * @param total       skutečný obrat (každá položka jednou)
     * @param categorySum součet řádků — může být vyšší než {@code total}, produkt ve více kategoriích
     *                    se započítá do každé (O7)
     * @param returns     vratky přijaté v tomto měsíci; od obratu se neodečítají, ukazují se zvlášť (I14)
     */
    public record TurnoverReport(YearMonth month, List<CategoryTurnover> rows, BigDecimal total,
                                 BigDecimal categorySum, ReturnSummary returns) {

        public BigDecimal totalAfterReturns() {
            return total.subtract(returns.value());
        }
    }
}
