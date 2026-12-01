package cz.jakl.kppro.domain;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Invarianty hlídané přímo entitami. */
class DomainRulesTest {

    private StockLevel level(int onHand, int reserved) {
        Product p = new Product("P", "P", null, BigDecimal.ONE, BigDecimal.TEN, 0);
        Warehouse w = new Warehouse("HK", "HK", null, 1);
        ReflectionTestUtils.setField(p, "id", 1L);
        ReflectionTestUtils.setField(w, "id", 1L);
        StockLevel level = new StockLevel(p, w);
        ReflectionTestUtils.setField(level, "onHand", onHand);
        ReflectionTestUtils.setField(level, "reserved", reserved);
        return level;
    }

    @Test
    void cannotReserveMoreThanAvailable() {
        StockLevel level = level(5, 3);
        assertThatThrownBy(() -> level.reserve(3)).isInstanceOf(BusinessRuleException.class);
        level.reserve(2);
        assertThat(level.getAvailable()).isZero();
    }

    @Test
    void cannotTakeReservedGoodsWithoutReservation() {
        StockLevel level = level(5, 4);
        assertThatThrownBy(() -> level.decreaseUnreserved(2)).isInstanceOf(BusinessRuleException.class);
        assertThat(level.getOnHand()).isEqualTo(5);
    }

    @Test
    void issueReservedLowersBothOnHandAndReserved() {
        StockLevel level = level(5, 2);
        level.issueReserved(2);
        assertThat(level.getOnHand()).isEqualTo(3);
        assertThat(level.getReserved()).isZero();
    }

    @Test
    void orderStatusTransitionsFollowLifecycle() {
        assertThat(OrderStatus.NEW.canMoveTo(OrderStatus.CONFIRMED)).isTrue();
        assertThat(OrderStatus.NEW.canMoveTo(OrderStatus.SHIPPED)).isFalse();
        assertThat(OrderStatus.CONFIRMED.canMoveTo(OrderStatus.SHIPPED)).isFalse();
        assertThat(OrderStatus.PAID.canMoveTo(OrderStatus.SHIPPED)).isTrue();
        assertThat(OrderStatus.SHIPPED.canMoveTo(OrderStatus.CANCELLED)).isFalse();
        assertThat(OrderStatus.SHIPPED.allowedNext()).isEmpty();
    }

    @Test
    void illegalTransitionThrows() {
        CustomerOrder order = new CustomerOrder("X", null, null, OffsetDateTime.now());
        assertThatThrownBy(() -> order.changeStatus(OrderStatus.SHIPPED, OffsetDateTime.now(), "expedovat"))
                .isInstanceOf(InvalidOrderStateException.class);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.NEW);
    }

    @Test
    void movementSignFollowsType() {
        Product p = new Product("P", "P", null, BigDecimal.ONE, BigDecimal.TEN, 0);
        Warehouse w = new Warehouse("HK", "HK", null, 1);
        assertThat(StockMovement.receipt(p, w, 3, OffsetDateTime.now(), null).getQuantity()).isEqualTo(3);
        assertThatThrownBy(() -> StockMovement.receipt(p, w, -3, OffsetDateTime.now(), null))
                .isInstanceOf(BusinessRuleException.class);
    }
}
