package cz.jakl.kppro.service;

import cz.jakl.kppro.domain.*;
import cz.jakl.kppro.persistence.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static cz.jakl.kppro.service.Fixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock CustomerOrderRepository orders;
    @Mock CustomerRepository customers;
    @Mock ProductRepository products;
    @Mock WarehouseRepository warehouses;
    @Mock StockLevelRepository stockLevels;
    @Mock StockMovementRepository movements;
    @Mock OrderItemAllocationRepository allocations;
    @Mock OrderStatusHistoryRepository history;

    OrderService service;

    Warehouse hk = warehouse(1, "HK", 1);
    Warehouse trb = warehouse(2, "TRB", 2);
    Product kaca = product(10, "KAC-CER", "129.00");
    Customer customer = customer(100, true);

    @BeforeEach
    void setUp() {
        service = new OrderService(orders, customers, products, warehouses, stockLevels, movements,
                allocations, history, CLOCK);
    }

    private CustomerOrder newOrderWith(int quantity) {
        CustomerOrder order = order(1, customer);
        item(order, 11, kaca, quantity);
        when(orders.lockById(1L)).thenReturn(Optional.of(order));
        when(orders.findWithItems(1L)).thenReturn(Optional.of(order));
        return order;
    }

    @Test
    void confirmReservesStockFromPreferredWarehouse() {
        CustomerOrder order = newOrderWith(3);
        StockLevel hkLevel = level(kaca, hk, 5, 0);
        StockLevel trbLevel = level(kaca, trb, 10, 0);
        when(stockLevels.lockByProductIds(anyCollection())).thenReturn(List.of(hkLevel, trbLevel));
        when(warehouses.findAllByOrderByPriorityAscIdAsc()).thenReturn(List.of(hk, trb));

        OrderService.ConfirmationResult result = service.confirm(1);

        assertThat(result.confirmed()).isTrue();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(hkLevel.getReserved()).isEqualTo(3);
        assertThat(hkLevel.getOnHand()).isEqualTo(5);          // fyzicky se nic neodečetlo (O2)
        assertThat(trbLevel.getReserved()).isZero();
        assertThat(order.getItems().getFirst().getAllocations())
                .singleElement()
                .satisfies(a -> {
                    assertThat(a.getWarehouse()).isSameAs(hk);
                    assertThat(a.getQuantity()).isEqualTo(3);
                });
        verifyNoInteractions(movements);                       // rezervace se nelogují jako pohyb (O13)
    }

    @Test
    void confirmLocksOrderRowBeforeStockLevels() {
        newOrderWith(1);
        when(stockLevels.lockByProductIds(anyCollection())).thenReturn(List.of(level(kaca, hk, 5, 0)));
        when(warehouses.findAllByOrderByPriorityAscIdAsc()).thenReturn(List.of(hk));

        service.confirm(1);

        // pevné pořadí zámků objednávka → stav zásob brání dvojímu potvrzení i deadlocku (T5)
        var inOrder = inOrder(orders, stockLevels);
        inOrder.verify(orders).lockById(1L);
        inOrder.verify(orders).findWithItems(1L);
        inOrder.verify(stockLevels).lockByProductIds(anyCollection());
    }

    @Test
    void unknownOrderIsNotFoundBeforeAnythingElseHappens() {
        when(orders.lockById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.confirm(99)).isInstanceOf(NotFoundException.class);
        verifyNoInteractions(stockLevels, history);
    }

    @Test
    void confirmRejectsWholeOrderWhenStockIsInsufficient() {
        CustomerOrder order = newOrderWith(20);
        StockLevel hkLevel = level(kaca, hk, 5, 2);
        StockLevel trbLevel = level(kaca, trb, 10, 0);
        when(stockLevels.lockByProductIds(anyCollection())).thenReturn(List.of(hkLevel, trbLevel));
        when(warehouses.findAllByOrderByPriorityAscIdAsc()).thenReturn(List.of(hk, trb));

        OrderService.ConfirmationResult result = service.confirm(1);

        assertThat(result.confirmed()).isFalse();
        assertThat(result.shortages()).singleElement()
                .satisfies(s -> {
                    assertThat(s.productCode()).isEqualTo("KAC-CER");
                    assertThat(s.requested()).isEqualTo(20);
                    assertThat(s.available()).isEqualTo(13);
                });
        assertThat(order.getStatus()).isEqualTo(OrderStatus.REJECTED);
        assertThat(hkLevel.getReserved()).isEqualTo(2);
        assertThat(trbLevel.getReserved()).isZero();
        assertThat(order.getItems().getFirst().getAllocations()).isEmpty();
    }

    @Test
    void shipIssuesFromAllocatedWarehouseAndWritesMovement() {
        CustomerOrder order = newOrderWith(3);
        OrderItem item = order.getItems().getFirst();
        item.allocate(trb, 3);
        setStatus(order, OrderStatus.PAID);
        StockLevel trbLevel = level(kaca, trb, 10, 3);
        when(stockLevels.lockByProductIds(anyCollection())).thenReturn(List.of(level(kaca, hk, 0, 0), trbLevel));

        service.ship(1);

        assertThat(order.getStatus()).isEqualTo(OrderStatus.SHIPPED);
        assertThat(order.getShippedAt()).isNotNull();
        assertThat(trbLevel.getOnHand()).isEqualTo(7);
        assertThat(trbLevel.getReserved()).isZero();
        ArgumentCaptor<StockMovement> captor = ArgumentCaptor.forClass(StockMovement.class);
        verify(movements).save(captor.capture());
        StockMovement m = captor.getValue();
        assertThat(m.getType()).isEqualTo(MovementType.ISSUE);
        assertThat(m.getQuantity()).isEqualTo(-3);
        assertThat(m.getWarehouse()).isSameAs(trb);            // F5: je vidět, odkud se vydalo
        assertThat(m.getAllocation()).isSameAs(item.getAllocations().getFirst());
    }

    @Test
    void cannotShipUnpaidOrder() {
        CustomerOrder order = newOrderWith(1);
        setStatus(order, OrderStatus.CONFIRMED);

        assertThatThrownBy(() -> service.ship(1)).isInstanceOf(InvalidOrderStateException.class);
        verifyNoInteractions(movements);
    }

    @Test
    void cancelReleasesReservation() {
        CustomerOrder order = newOrderWith(3);
        order.getItems().getFirst().allocate(hk, 3);
        setStatus(order, OrderStatus.PAID);
        StockLevel hkLevel = level(kaca, hk, 5, 3);
        when(stockLevels.lockByProductIds(anyCollection())).thenReturn(List.of(hkLevel));

        service.cancel(1, "zákazník si to rozmyslel");

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(hkLevel.getReserved()).isZero();
        assertThat(hkLevel.getOnHand()).isEqualTo(5);
        verifyNoInteractions(movements);
    }

    @Test
    void cancellingLastItemCancelsOrder() {
        CustomerOrder order = newOrderWith(2);
        order.getItems().getFirst().allocate(hk, 2);
        setStatus(order, OrderStatus.CONFIRMED);
        StockLevel hkLevel = level(kaca, hk, 5, 2);
        when(stockLevels.lockByProductIds(anyCollection())).thenReturn(List.of(hkLevel));

        service.cancelItem(1, 11, null);

        assertThat(order.getItems().getFirst().isCancelled()).isTrue();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(hkLevel.getReserved()).isZero();
    }

    @Test
    void addItemCopiesCurrentPriceAndLaterPriceChangeDoesNotAffectIt() {
        CustomerOrder order = order(1, customer);
        when(orders.lockById(1L)).thenReturn(Optional.of(order));
        when(orders.findWithItems(1L)).thenReturn(Optional.of(order));
        when(products.lockForShare(10L)).thenReturn(Optional.of(kaca));

        OrderItem item = service.addItem(1, 10, 2, null);
        kaca.update(kaca.getCode(), kaca.getName(), null, kaca.getPurchasePrice(), new BigDecimal("199.00"), 0);

        assertThat(item.getUnitPrice()).isEqualByComparingTo("129.00");   // R2
        assertThat(order.getTotal()).isEqualByComparingTo("258.00");
    }

    @Test
    void cannotAddItemToConfirmedOrder() {
        CustomerOrder order = newOrderWith(1);
        setStatus(order, OrderStatus.CONFIRMED);

        assertThatThrownBy(() -> service.addItem(1, 10, 1, null)).isInstanceOf(InvalidOrderStateException.class);
    }

    @Test
    void inactiveProductCannotBeOrdered() {
        newOrderWith(1);
        kaca.deactivate();
        when(products.lockForShare(10L)).thenReturn(Optional.of(kaca));

        assertThatThrownBy(() -> service.addItem(1, 10, 1, null)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void inactiveCustomerCannotOrder() {
        when(customers.lockForShare(100L)).thenReturn(Optional.of(customer(100, false)));

        assertThatThrownBy(() -> service.create(100, null)).isInstanceOf(BusinessRuleException.class);
        verify(orders, never()).save(any());
    }

    @Test
    void returnAddsStockBackWithReturnMovement() {
        CustomerOrder order = newOrderWith(2);
        setStatus(order, OrderStatus.SHIPPED);
        StockLevel hkLevel = level(kaca, hk, 0, 0);
        when(warehouses.findById(1L)).thenReturn(Optional.of(hk));
        when(stockLevels.lockByProductIds(anyCollection())).thenReturn(List.of(hkLevel));

        service.returnItem(1, 11, 1, 1, "reklamace");

        assertThat(hkLevel.getOnHand()).isEqualTo(1);
        assertThat(order.getItems().getFirst().getReturnedQuantity()).isEqualTo(1);
        ArgumentCaptor<StockMovement> captor = ArgumentCaptor.forClass(StockMovement.class);
        verify(movements).save(captor.capture());
        assertThat(captor.getValue().getType()).isEqualTo(MovementType.RETURN);
        assertThat(captor.getValue().getQuantity()).isEqualTo(1);
    }

    @Test
    void itemWithUnstorablePriceOrQuantityIsRejected() {
        CustomerOrder order = newOrderWith(1);
        when(products.lockForShare(10L)).thenReturn(Optional.of(kaca));

        for (String price : new String[]{"10.005", "99999999999999"}) {
            assertThatThrownBy(() -> service.addItem(1, 10, 1, new BigDecimal(price)))
                    .isInstanceOf(BusinessRuleException.class).hasMessageContaining("Cena");
        }
        assertThatThrownBy(() -> service.addItem(1, 10, Integer.MAX_VALUE, null))
                .isInstanceOf(BusinessRuleException.class);
        assertThat(order.getItems()).hasSize(1);
    }
}
