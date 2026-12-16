package cz.jakl.kppro.service;

import cz.jakl.kppro.domain.*;
import cz.jakl.kppro.domain.report.ProductStockSummary;
import cz.jakl.kppro.persistence.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Skladové operace mimo objednávky: příjem, přesun (F6), inventura (O3) a přehledy.
 * Stav zásob se mění vždy jen spolu se zápisem pohybu v jedné transakci (R3).
 */
@Service
@Transactional
public class StockService {

    static final int MOVEMENTS_PAGE_SIZE = 100;

    private final StockLevelRepository stockLevels;
    private final StockMovementRepository movements;
    private final WarehouseRepository warehouses;
    private final ProductRepository products;
    private final StockTransferRepository transfers;
    private final StockCountRepository counts;
    private final Clock clock;

    public StockService(StockLevelRepository stockLevels, StockMovementRepository movements,
                        WarehouseRepository warehouses, ProductRepository products,
                        StockTransferRepository transfers, StockCountRepository counts, Clock clock) {
        this.stockLevels = stockLevels;
        this.movements = movements;
        this.warehouses = warehouses;
        this.products = products;
        this.transfers = transfers;
        this.counts = counts;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ čtení

    @Transactional(readOnly = true)
    public List<Warehouse> warehouses() {
        return warehouses.findAllByOrderByPriorityAscIdAsc();
    }

    /** Matice produkt × sklad pro přehled skladů. */
    @Transactional(readOnly = true)
    public StockOverview overview() {
        List<Warehouse> whs = warehouses.findAllByOrderByPriorityAscIdAsc();
        Map<Long, ProductStockSummary> summaries = new LinkedHashMap<>();
        stockLevels.summarizeActiveProducts().forEach(s -> summaries.put(s.productId(), s));
        Map<Long, Map<Long, StockLevel>> levels = new HashMap<>();
        for (StockLevel l : stockLevels.findAllActiveWithProductAndWarehouse()) {
            levels.computeIfAbsent(l.getId().getProductId(), k -> new HashMap<>()).put(l.getId().getWarehouseId(), l);
        }
        return new StockOverview(whs, List.copyOf(summaries.values()), levels);
    }

    @Transactional(readOnly = true)
    public List<StockLevel> levelsInWarehouse(long warehouseId) {
        return stockLevels.findActiveByWarehouseId(warehouseId);
    }

    @Transactional(readOnly = true)
    public PageResult<StockMovement> movements(Long productId, Long warehouseId, MovementType type,
                                               LocalDate from, LocalDate to, int page) {
        Period period = Period.ofDays(from, to, clock.getZone());
        return PageResult.of(movements.search(productId, warehouseId, type, period.from(), period.to(),
                PageResult.request(page, MOVEMENTS_PAGE_SIZE)));
    }

    // ------------------------------------------------------------------ operace

    /** Příjem zboží od dodavatele (O10): pohyb RECEIPT. */
    public void receive(long productId, long warehouseId, int quantity, String note) {
        Product product = activeProduct(productId);
        Warehouse warehouse = warehouse(warehouseId);
        lock(Set.of(productId)).get(new StockLevelId(productId, warehouseId)).increase(quantity);
        movements.save(StockMovement.receipt(product, warehouse, quantity, now(), blankToNull(note)));
    }

    /** Přesun mezi sklady (F6): v jedné transakci TRANSFER_OUT a TRANSFER_IN se stejným transfer_id. */
    public StockTransfer transfer(long fromWarehouseId, long toWarehouseId, List<TransferLine> lines, String note) {
        if (lines.isEmpty()) {
            throw new BusinessRuleException("Přesun nemá žádné položky.");
        }
        if (fromWarehouseId == toWarehouseId) {
            throw new BusinessRuleException("Zdrojový a cílový sklad musí být různé.");
        }
        Warehouse from = warehouse(fromWarehouseId);
        Warehouse to = warehouse(toWarehouseId);
        StockTransfer transfer = transfers.save(new StockTransfer(from, to, now(), blankToNull(note)));

        Map<Long, Integer> qtyByProduct = new LinkedHashMap<>();
        for (TransferLine line : lines) {
            if (line.quantity() <= 0) {
                throw new BusinessRuleException("Množství musí být kladné.");
            }
            qtyByProduct.merge(line.productId(), line.quantity(), Integer::sum);
        }
        Map<Long, Product> productsById = new HashMap<>();
        qtyByProduct.keySet().forEach(id -> productsById.put(id, activeProduct(id)));
        Map<StockLevelId, StockLevel> levels = lock(qtyByProduct.keySet());
        qtyByProduct.forEach((productId, qty) -> {
            Product product = productsById.get(productId);
            StockLevel source = levels.get(new StockLevelId(productId, fromWarehouseId));
            if (source.getAvailable() < qty) {
                throw new InsufficientStockException(List.of(
                        new Shortage(product.getCode(), product.getName(), qty, source.getAvailable())));
            }
            source.decreaseUnreserved(qty);
            levels.get(new StockLevelId(productId, toWarehouseId)).increase(qty);
            movements.save(StockMovement.transferOut(transfer, product, qty));
            movements.save(StockMovement.transferIn(transfer, product, qty));
        });
        return transfer;
    }

    /**
     * Inventura (O3): rozdíl napočítaného proti {@code on_hand} se zapíše jako ADJUSTMENT s důvodem.
     * Napočítat méně, než je rezervováno, nelze — nejdřív je třeba upravit objednávky.
     *
     * @param counted  produkt → napočítané množství (jen zadané produkty)
     * @param expected produkt → stav v evidenci, který uživatel při počítání viděl. Když se mezitím změnil
     *                 (např. expedice), inventura se odmítne — korekce by jinak vrátila už vydané zboží.
     *                 Chybějící produkt = nekontroluje se.
     */
    public StockCount count(long warehouseId, Map<Long, Integer> counted, Map<Long, Integer> expected, String note) {
        if (counted.isEmpty()) {
            throw new BusinessRuleException("Inventura neobsahuje žádný produkt.");
        }
        if (note == null || note.isBlank()) {
            throw new BusinessRuleException("Inventura musí mít poznámku (důvod korekce).");
        }
        if (counted.values().stream().anyMatch(qty -> qty == null || qty < 0)) {
            throw new BusinessRuleException("Napočítané množství nesmí být záporné.");
        }
        Warehouse warehouse = warehouse(warehouseId);
        StockCount count = counts.save(new StockCount(warehouse, now(), note.trim()));
        Map<StockLevelId, StockLevel> levels = lock(counted.keySet());
        requireUnchanged(warehouseId, counted.keySet(), expected, levels);

        counted.forEach((productId, qty) -> {
            Product product = products.findById(productId)
                    .orElseThrow(() -> new NotFoundException("Produkt", productId));
            StockLevel level = levels.get(new StockLevelId(productId, warehouseId));
            if (qty < level.getReserved()) {
                throw new BusinessRuleException("Produkt " + product.getCode() + ": napočítáno " + qty
                        + " ks, ale " + level.getReserved() + " ks je rezervováno pro objednávky.");
            }
            count.addLine(product, level.getOnHand(), qty);
            int delta = qty - level.getOnHand();
            if (delta > 0) {
                level.increase(delta);
            } else if (delta < 0) {
                level.decreaseUnreserved(-delta);
            }
            if (delta != 0) {
                movements.save(StockMovement.adjustment(count, product, delta,
                        "Inventura " + warehouse.getCode() + ": " + note.trim()));
            }
        });
        return count;
    }

    // ------------------------------------------------------------------ pomocné

    /** Vypíše najednou všechny produkty, jejichž stav se od zobrazení formuláře změnil. */
    private static void requireUnchanged(long warehouseId, Set<Long> productIds, Map<Long, Integer> expected,
                                         Map<StockLevelId, StockLevel> levels) {
        String changed = productIds.stream()
                .map(id -> levels.get(new StockLevelId(id, warehouseId)))
                .filter(level -> {
                    Integer seen = expected.get(level.getId().getProductId());
                    return seen != null && seen != level.getOnHand();
                })
                .map(level -> level.getProduct().getCode() + " (z " + expected.get(level.getId().getProductId())
                        + " na " + level.getOnHand() + " ks)")
                .collect(Collectors.joining(", "));
        if (!changed.isEmpty()) {
            throw new BusinessRuleException("Stav v evidenci se během inventury změnil: " + changed
                    + ". Tyto produkty přepočítejte a uložte znovu.");
        }
    }

    private Map<StockLevelId, StockLevel> lock(Collection<Long> productIds) {
        Map<StockLevelId, StockLevel> levels = stockLevels.lockByProductIds(productIds).stream()
                .collect(Collectors.toMap(StockLevel::getId, l -> l));
        // řádek stavu existuje pro každou dvojici produkt × sklad (I3)
        for (Long productId : productIds) {
            if (levels.keySet().stream().noneMatch(id -> id.getProductId().equals(productId))) {
                throw new NotFoundException("Produkt", productId);
            }
        }
        return levels;
    }

    /** Načte aktivní produkt se sdíleným zámkem — nejde ho deaktivovat, dokud operace neskončí. */
    private Product activeProduct(long productId) {
        Product product = products.lockForShare(productId).orElseThrow(() -> new NotFoundException("Produkt", productId));
        if (!product.isActive()) {
            throw new BusinessRuleException("Produkt " + product.getCode() + " je neaktivní.");
        }
        return product;
    }

    private Warehouse warehouse(long id) {
        return warehouses.findById(id).orElseThrow(() -> new NotFoundException("Sklad", id));
    }

    private OffsetDateTime now() {
        return OffsetDateTime.now(clock);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    // ------------------------------------------------------------------ typy

    public record TransferLine(long productId, int quantity) {
    }

    public record StockOverview(List<Warehouse> warehouses, List<ProductStockSummary> products,
                                Map<Long, Map<Long, StockLevel>> levels) {

        public StockLevel level(long productId, long warehouseId) {
            return levels.getOrDefault(productId, Map.of()).get(warehouseId);
        }

        /** Např. „HK: 23, TRB: 0“ — dostupné množství produktu po skladech. */
        public String availabilityLabel(long productId) {
            return warehouses.stream()
                    .map(w -> {
                        StockLevel l = level(productId, w.getId());
                        return w.getCode() + ": " + (l == null ? 0 : l.getAvailable());
                    })
                    .collect(Collectors.joining(", "));
        }
    }
}
