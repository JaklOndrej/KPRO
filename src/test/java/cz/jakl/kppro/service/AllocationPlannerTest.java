package cz.jakl.kppro.service;

import cz.jakl.kppro.service.AllocationPlanner.Allocation;
import cz.jakl.kppro.service.AllocationPlanner.Key;
import cz.jakl.kppro.service.AllocationPlanner.Line;
import cz.jakl.kppro.service.AllocationPlanner.Plan;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Pravidlo výběru skladu O1. Sklad 1 = Hradec (preferovaný), 2 = garáž. */
class AllocationPlannerTest {

    private static final List<Long> WAREHOUSES = List.of(1L, 2L);

    @Test
    void wholeOrderFromPreferredWarehouseWhenEverythingIsThere() {
        Plan plan = AllocationPlanner.plan(
                List.of(new Line("a", 10, 2), new Line("b", 20, 1)),
                WAREHOUSES,
                Map.of(new Key(10, 1), 5, new Key(20, 1), 1, new Key(10, 2), 9, new Key(20, 2), 9));

        assertThat(plan.feasible()).isTrue();
        assertThat(plan.allocations()).containsExactly(new Allocation("a", 1, 2), new Allocation("b", 1, 1));
    }

    @Test
    void wholeOrderFromSecondWarehouseWhenPreferredCannotCoverAll() {
        Plan plan = AllocationPlanner.plan(
                List.of(new Line("a", 10, 2), new Line("b", 20, 3)),
                WAREHOUSES,
                Map.of(new Key(10, 1), 5, new Key(20, 1), 1, new Key(10, 2), 2, new Key(20, 2), 3));

        assertThat(plan.allocations()).containsExactly(new Allocation("a", 2, 2), new Allocation("b", 2, 3));
    }

    @Test
    void splitsBetweenWarehousesOnlyAsLastResort() {
        Plan plan = AllocationPlanner.plan(
                List.of(new Line("a", 10, 4)),
                WAREHOUSES,
                Map.of(new Key(10, 1), 3, new Key(10, 2), 2));

        assertThat(plan.allocations()).containsExactly(new Allocation("a", 1, 3), new Allocation("a", 2, 1));
    }

    @Test
    void reportsShortageWhenTotalAvailabilityIsNotEnough() {
        Plan plan = AllocationPlanner.plan(
                List.of(new Line("a", 10, 4), new Line("b", 20, 1)),
                WAREHOUSES,
                Map.of(new Key(10, 1), 1, new Key(10, 2), 2, new Key(20, 1), 1));

        assertThat(plan.feasible()).isFalse();
        assertThat(plan.allocations()).isEmpty();
        assertThat(plan.missing()).containsExactly(new AllocationPlanner.Missing(10, 4, 3));
    }

    @Test
    void sameProductOnTwoLinesIsCheckedTogether() {
        Plan plan = AllocationPlanner.plan(
                List.of(new Line("a", 10, 2), new Line("b", 10, 2)),
                WAREHOUSES,
                Map.of(new Key(10, 1), 3));

        assertThat(plan.feasible()).isFalse();
        assertThat(plan.missing()).containsExactly(new AllocationPlanner.Missing(10, 4, 3));
    }
}
