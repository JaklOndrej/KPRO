package cz.jakl.kppro.service;

import cz.jakl.kppro.domain.*;
import cz.jakl.kppro.domain.report.OrderSummary;
import cz.jakl.kppro.persistence.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Životní cyklus objednávky (README 5.1). Každá veřejná metoda = jeden use-case = jedna transakce.
 * Rezervace při potvrzení, fyzický odečet ({@code ISSUE}) až při expedici (O2).
 * Každá změna začíná zámkem řádku objednávky ({@link #loadForUpdate}); pořadí zámků je vždy
 * objednávka → stavy zásob, takže souběžné transakce nemohou uváznout (T5).
 */
@Service
@Transactional
public class OrderService {

    static final int PAGE_SIZE = 50;

    /** Sloupec unit_price je NUMERIC(12, 2). */
    private static final BigDecimal MAX_PRICE = new BigDecimal("9999999999.99");

    private final CustomerOrderRepository orders;
    private final CustomerRepository customers;
    private final ProductRepository products;
    private final WarehouseRepository warehouses;
    private final StockLevelRepository stockLevels;
    private final StockMovementRepository movements;
    private final OrderItemAllocationRepository allocations;
    private final OrderStatusHistoryRepository history;
    private final Clock clock;

    public OrderService(CustomerOrderRepository orders, CustomerRepository customers, ProductRepository products,
                        WarehouseRepository warehouses, StockLevelRepository stockLevels,
                        StockMovementRepository movements, OrderItemAllocationRepository allocations,
                        OrderStatusHistoryRepository history, Clock clock) {
        this.orders = orders;
        this.customers = customers;
        this.products = products;
        this.warehouses = warehouses;
        this.stockLevels = stockLevels;
        this.movements = movements;
        this.allocations = allocations;
        this.history = history;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ čtení

    /** Detail objednávky včetně alokací (F5), historie stavů a u nové i upozornění na chybějící zboží. */
    @Transactional(readOnly = true)
    public OrderDetail getDetail(long orderId) {
        CustomerOrder order = load(orderId);
        Map<Long, List<OrderItemAllocation>> byItem = allocations.findByOrderId(orderId).stream()
                .collect(Collectors.groupingBy(a -> a.getOrderItem().getId(), LinkedHashMap::new, Collectors.toList()));
        return new OrderDetail(order, byItem, history.findByOrderIdOrderByChangedAtAscIdAsc(orderId),
                order.getStatus() == OrderStatus.NEW ? currentShortages(order) : List.of());
    }

    /**
     * Vychystávací list: co vzít ze kterého skladu pro objednávku s rezervovaným zbožím (F5).
     * Sklady v pořadí podle priority, stornované položky chybí.
     */
    @Transactional(readOnly = true)
    public PickingList pickingList(long orderId) {
        CustomerOrder order = load(orderId);
        if (!order.getStatus().holdsReservation()) {
            throw new InvalidOrderStateException(order.getStatus(), "vychystat");
        }
        Map<Long, List<OrderItemAllocation>> byWarehouse = allocations.findByOrderId(orderId).stream()
                .filter(a -> !a.getOrderItem().isCancelled())
                .collect(Collectors.groupingBy(a -> a.getWarehouse().getId()));
        List<PickingGroup> groups = warehouses.findAllByOrderByPriorityAscIdAsc().stream()
                .filter(w -> byWarehouse.containsKey(w.getId()))
                .map(w -> new PickingGroup(w, byWarehouse.get(w.getId())))
                .toList();
        return new PickingList(order, groups);
    }

    @Transactional(readOnly = true)
    public PageResult<OrderSummary> search(OrderStatus status, String text, int page) {
        return PageResult.of(orders.search(status, null, SearchText.pattern(text),
                PageResult.request(page, PAGE_SIZE)));
    }

    // ------------------------------------------------------------------ založení a položky

    public CustomerOrder create(long customerId, String note) {
        return create(customerId, note, "Založení");
    }

    /**
     * Odmítnutí je konečné (I10); po naskladnění tahle metoda založí novou objednávku se stejným zákazníkem,
     * poznámkou, položkami i cenami. Odmítnutá objednávka se nemění.
     */
    public CustomerOrder recreateRejected(long orderId) {
        CustomerOrder rejected = load(orderId);
        requireStatus(rejected, OrderStatus.REJECTED, "založit znovu");
        CustomerOrder copy = create(rejected.getCustomer().getId(), rejected.getNote(),
                "Založení podle odmítnuté " + rejected.getNumber());
        for (OrderItem item : rejected.getActiveItems()) {
            copy.addItem(orderableProduct(item.getProduct().getId()), item.getQuantity(), item.getUnitPrice());
        }
        return copy;
    }

    private CustomerOrder create(long customerId, String note, String historyNote) {
        Customer customer = customers.lockForShare(customerId)
                .orElseThrow(() -> new NotFoundException("Zákazník", customerId));
        if (!customer.isActive()) {
            throw new BusinessRuleException("Neaktivní zákazník nemůže vytvořit objednávku.");
        }
        OffsetDateTime now = now();
        String number = "OBJ-%d-%06d".formatted(now.getYear(), orders.nextNumber());
        CustomerOrder order = orders.save(new CustomerOrder(number, customer, blankToNull(note), now));
        recordHistory(order, null, OrderStatus.NEW, now, historyNote);
        return order;
    }

    /**
     * Přidá položku. Cena se zkopíruje z ceníku (snapshot, R2), případně ji lze zadat ručně
     * (sleva); pozdější změna ceníku ji už neovlivní.
     */
    public OrderItem addItem(long orderId, long productId, int quantity, BigDecimal unitPrice) {
        CustomerOrder order = loadForUpdate(orderId);
        requireStatus(order, OrderStatus.NEW, "upravovat");
        Product product = orderableProduct(productId);
        if (quantity <= 0) {
            throw new BusinessRuleException("Množství musí být kladné.");
        }
        BigDecimal price = unitPrice != null ? unitPrice : product.getSalePrice();
        if (price.signum() < 0) {
            throw new BusinessRuleException("Cena nesmí být záporná.");
        }
        if (price.compareTo(MAX_PRICE) > 0 || price.stripTrailingZeros().scale() > 2) {
            throw new BusinessRuleException("Cena může mít nejvýše 10 míst před a 2 za desetinnou čárkou.");
        }
        return order.addItem(product, quantity, price);
    }

    public void removeItem(long orderId, long itemId) {
        CustomerOrder order = loadForUpdate(orderId);
        requireStatus(order, OrderStatus.NEW, "upravovat");
        order.removeItem(findItem(order, itemId));
    }

    // ------------------------------------------------------------------ přechody stavů

    /**
     * Potvrzení: zamkne stavy dotčených produktů, vybere sklady (O1) a zarezervuje.
     * Pokud kterákoli položka nevyjde, objednávka se odmítne celá a nic se nerezervuje (F4).
     * Odmítnutí není výjimka, protože stav REJECTED se musí uložit.
     */
    public ConfirmationResult confirm(long orderId) {
        CustomerOrder order = loadForUpdate(orderId);
        requireTransition(order, OrderStatus.CONFIRMED, "potvrdit");
        List<OrderItem> items = order.getActiveItems();
        if (items.isEmpty()) {
            throw new BusinessRuleException("Objednávka nemá žádné položky.");
        }

        Set<Long> productIds = items.stream().map(i -> i.getProduct().getId()).collect(Collectors.toSet());
        Map<StockLevelId, StockLevel> levels = lockLevels(productIds);
        List<Warehouse> whs = warehouses.findAllByOrderByPriorityAscIdAsc();

        Map<AllocationPlanner.Key, Integer> available = new HashMap<>();
        levels.forEach((id, level) ->
                available.put(new AllocationPlanner.Key(id.getProductId(), id.getWarehouseId()), level.getAvailable()));
        List<AllocationPlanner.Line> lines = items.stream()
                .map(i -> new AllocationPlanner.Line(i, i.getProduct().getId(), i.getQuantity()))
                .toList();
        AllocationPlanner.Plan plan = AllocationPlanner.plan(lines, whs.stream().map(Warehouse::getId).toList(), available);

        OffsetDateTime now = now();
        if (!plan.feasible()) {
            List<Shortage> shortages = toShortages(plan.missing(), items);
            OrderStatus from = order.changeStatus(OrderStatus.REJECTED, now, "odmítnout");
            recordHistory(order, from, OrderStatus.REJECTED, now, new InsufficientStockException(shortages).getMessage());
            return ConfirmationResult.rejected(shortages);
        }

        Map<Long, Warehouse> whById = whs.stream().collect(Collectors.toMap(Warehouse::getId, w -> w));
        for (AllocationPlanner.Allocation a : plan.allocations()) {
            OrderItem item = (OrderItem) a.itemKey();
            item.allocate(whById.get(a.warehouseId()), a.quantity());
            levels.get(new StockLevelId(item.getProduct().getId(), a.warehouseId())).reserve(a.quantity());
        }
        OrderStatus from = order.changeStatus(OrderStatus.CONFIRMED, now, "potvrdit");
        recordHistory(order, from, OrderStatus.CONFIRMED, now, "Potvrzení, zboží rezervováno");
        return ConfirmationResult.ok();
    }

    public void markPaid(long orderId) {
        CustomerOrder order = loadForUpdate(orderId);
        OffsetDateTime now = now();
        OrderStatus from = order.changeStatus(OrderStatus.PAID, now, "označit jako zaplacenou");
        recordHistory(order, from, OrderStatus.PAID, now, "Zaplaceno");
    }

    /** Expedice: pro každou alokaci pohyb ISSUE, sníží se fyzický stav i rezervace (O2, F5). */
    public void ship(long orderId) {
        CustomerOrder order = loadForUpdate(orderId);
        requireTransition(order, OrderStatus.SHIPPED, "expedovat");
        List<OrderItemAllocation> toIssue = activeAllocations(order);
        Map<StockLevelId, StockLevel> levels = lockLevels(productIdsOf(toIssue));

        OffsetDateTime now = now();
        OrderStatus from = order.changeStatus(OrderStatus.SHIPPED, now, "expedovat");
        for (OrderItemAllocation a : toIssue) {
            levelFor(levels, a).issueReserved(a.getQuantity());
            movements.save(StockMovement.issue(a, now));
        }
        recordHistory(order, from, OrderStatus.SHIPPED, now, "Expedováno");
    }

    /** Storno celé objednávky; uvolní rezervace. Po expedici už jen vratka (O5). */
    public void cancel(long orderId, String reason) {
        CustomerOrder order = loadForUpdate(orderId);
        requireTransition(order, OrderStatus.CANCELLED, "stornovat");
        if (order.getStatus().holdsReservation()) {
            releaseReservations(activeAllocations(order));
        }
        OffsetDateTime now = now();
        OrderStatus from = order.changeStatus(OrderStatus.CANCELLED, now, "stornovat");
        recordHistory(order, from, OrderStatus.CANCELLED, now, reasonOr(reason, "Storno"));
    }

    /**
     * Storno jedné položky potvrzené / zaplacené objednávky (O5). Uvolní její rezervaci;
     * když nezbude žádná aktivní položka, stornuje se celá objednávka.
     */
    public void cancelItem(long orderId, long itemId, String reason) {
        CustomerOrder order = loadForUpdate(orderId);
        if (!order.getStatus().holdsReservation()) {
            throw new InvalidOrderStateException(order.getStatus(), "stornovat položku");
        }
        OrderItem item = findItem(order, itemId);
        if (item.isCancelled()) {
            throw new BusinessRuleException("Položka už je stornovaná.");
        }
        releaseReservations(List.copyOf(item.getAllocations()));
        item.cancel();
        OffsetDateTime now = now();
        String note = "Storno položky " + item.getProduct().getCode() + " (" + item.getQuantity() + " ks)"
                + (reason == null || reason.isBlank() ? "" : ": " + reason.trim());
        if (order.getActiveItems().isEmpty()) {
            OrderStatus from = order.changeStatus(OrderStatus.CANCELLED, now, "stornovat");
            recordHistory(order, from, OrderStatus.CANCELLED, now, note + "; žádná položka nezbyla");
        } else {
            recordHistory(order, order.getStatus(), order.getStatus(), now, note);
        }
    }

    /** Vratka expedovaného zboží (reklamace): pohyb RETURN do zvoleného skladu. */
    public void returnItem(long orderId, long itemId, int quantity, long warehouseId, String reason) {
        CustomerOrder order = loadForUpdate(orderId);
        requireStatus(order, OrderStatus.SHIPPED, "vracet");
        if (reason == null || reason.isBlank()) {
            throw new BusinessRuleException("Vratka musí mít důvod.");
        }
        OrderItem item = findItem(order, itemId);
        if (item.isCancelled()) {
            throw new BusinessRuleException("Stornovanou položku nelze vrátit.");
        }
        Warehouse warehouse = warehouses.findById(warehouseId)
                .orElseThrow(() -> new NotFoundException("Sklad", warehouseId));
        item.registerReturn(quantity);
        StockLevel level = lockLevels(Set.of(item.getProduct().getId()))
                .get(new StockLevelId(item.getProduct().getId(), warehouseId));
        level.increase(quantity);
        OffsetDateTime now = now();
        movements.save(StockMovement.returned(item, warehouse, quantity, now,
                "Vratka " + order.getNumber() + ": " + reason.trim()));
        recordHistory(order, order.getStatus(), order.getStatus(), now,
                "Vratka " + item.getProduct().getCode() + " (" + quantity + " ks) do skladu " + warehouse.getCode());
    }

    // ------------------------------------------------------------------ pomocné

    /** Aktivní produkt se sdíleným zámkem — nejde ho deaktivovat, dokud se položka nezapíše. */
    private Product orderableProduct(long productId) {
        Product product = products.lockForShare(productId)
                .orElseThrow(() -> new NotFoundException("Produkt", productId));
        if (!product.isActive()) {
            throw new BusinessRuleException("Neaktivní produkt " + product.getCode() + " nelze objednat.");
        }
        return product;
    }

    /**
     * Co by teď chybělo při potvrzení (součet přes řádky i sklady). Jen informace pro uživatele bez zámku;
     * závazně rozhodne až {@link #confirm}.
     */
    private List<Shortage> currentShortages(CustomerOrder order) {
        Map<Product, Integer> requested = new LinkedHashMap<>();
        order.getActiveItems().forEach(i -> requested.merge(i.getProduct(), i.getQuantity(), Math::addExact));
        if (requested.isEmpty()) {
            return List.of();
        }
        Map<Long, Integer> available = stockLevels.findByProductIds(requested.keySet().stream().map(Product::getId).toList())
                .stream()
                .collect(Collectors.groupingBy(l -> l.getId().getProductId(), Collectors.summingInt(StockLevel::getAvailable)));
        return requested.entrySet().stream()
                .filter(e -> e.getValue() > available.getOrDefault(e.getKey().getId(), 0))
                .map(e -> new Shortage(e.getKey().getCode(), e.getKey().getName(), e.getValue(),
                        available.getOrDefault(e.getKey().getId(), 0)))
                .toList();
    }

    private CustomerOrder load(long orderId) {
        return orders.findWithItems(orderId).orElseThrow(() -> new NotFoundException("Objednávka", orderId));
    }

    /** Zamkne řádek objednávky a teprve pak ji načte i s položkami — vidí tedy vždy poslední stav. */
    private CustomerOrder loadForUpdate(long orderId) {
        orders.lockById(orderId).orElseThrow(() -> new NotFoundException("Objednávka", orderId));
        return load(orderId);
    }

    private static OrderItem findItem(CustomerOrder order, long itemId) {
        return order.getItems().stream()
                .filter(i -> i.getId() != null && i.getId() == itemId)
                .findFirst()
                .orElseThrow(() -> new NotFoundException("Položka", itemId));
    }

    private static void requireStatus(CustomerOrder order, OrderStatus required, String action) {
        if (order.getStatus() != required) {
            throw new InvalidOrderStateException(order.getStatus(), action);
        }
    }

    private static void requireTransition(CustomerOrder order, OrderStatus next, String action) {
        if (!order.getStatus().canMoveTo(next)) {
            throw new InvalidOrderStateException(order.getStatus(), action);
        }
    }

    private static List<OrderItemAllocation> activeAllocations(CustomerOrder order) {
        return order.getActiveItems().stream().flatMap(i -> i.getAllocations().stream()).toList();
    }

    private void releaseReservations(List<OrderItemAllocation> toRelease) {
        Map<StockLevelId, StockLevel> levels = lockLevels(productIdsOf(toRelease));
        for (OrderItemAllocation a : toRelease) {
            levelFor(levels, a).releaseReservation(a.getQuantity());
        }
    }

    private static Set<Long> productIdsOf(List<OrderItemAllocation> list) {
        return list.stream().map(a -> a.getOrderItem().getProduct().getId()).collect(Collectors.toSet());
    }

    private static StockLevel levelFor(Map<StockLevelId, StockLevel> levels, OrderItemAllocation a) {
        StockLevel level = levels.get(new StockLevelId(a.getOrderItem().getProduct().getId(), a.getWarehouse().getId()));
        if (level == null) {
            throw new IllegalStateException("Chybí stav zásob pro alokaci " + a.getId());
        }
        return level;
    }

    private Map<StockLevelId, StockLevel> lockLevels(Set<Long> productIds) {
        if (productIds.isEmpty()) {
            return Map.of();
        }
        return stockLevels.lockByProductIds(productIds).stream()
                .collect(Collectors.toMap(StockLevel::getId, l -> l));
    }

    private static List<Shortage> toShortages(List<AllocationPlanner.Missing> missing, List<OrderItem> items) {
        Map<Long, Product> byId = new HashMap<>();
        items.forEach(i -> byId.put(i.getProduct().getId(), i.getProduct()));
        return missing.stream()
                .map(m -> new Shortage(byId.get(m.productId()).getCode(), byId.get(m.productId()).getName(),
                        m.requested(), m.available()))
                .toList();
    }

    private void recordHistory(CustomerOrder order, OrderStatus from, OrderStatus to, OffsetDateTime at, String note) {
        history.save(new OrderStatusHistory(order, from, to, at, note));
    }

    private OffsetDateTime now() {
        return OffsetDateTime.now(clock);
    }

    private static String reasonOr(String reason, String fallback) {
        return reason == null || reason.isBlank() ? fallback : fallback + ": " + reason.trim();
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    // ------------------------------------------------------------------ výsledky

    public record ConfirmationResult(boolean confirmed, List<Shortage> shortages) {

        static ConfirmationResult ok() {
            return new ConfirmationResult(true, List.of());
        }

        static ConfirmationResult rejected(List<Shortage> shortages) {
            return new ConfirmationResult(false, List.copyOf(shortages));
        }
    }

    public record OrderDetail(CustomerOrder order, Map<Long, List<OrderItemAllocation>> allocationsByItem,
                              List<OrderStatusHistory> history, List<Shortage> currentShortages) {

        public List<OrderItemAllocation> allocationsOf(OrderItem item) {
            return allocationsByItem.getOrDefault(item.getId(), List.of());
        }
    }

    public record PickingList(CustomerOrder order, List<PickingGroup> groups) {
    }

    /** Co vzít z jednoho skladu. */
    public record PickingGroup(Warehouse warehouse, List<OrderItemAllocation> lines) {
    }
}
