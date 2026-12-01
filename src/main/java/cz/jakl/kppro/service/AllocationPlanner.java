package cz.jakl.kppro.service;

import java.util.*;

/**
 * Výběr skladu pro položky objednávky (rozhodnutí O1). Čistá funkce bez závislostí:
 * <ol>
 *     <li>pokud celkové dostupné množství některého produktu nestačí → nedostatek (objednávka se odmítne celá);</li>
 *     <li>jinak celá objednávka z prvního skladu podle priority, ve kterém je všechno;</li>
 *     <li>jinak rozdělit: každá položka postupně ze skladů podle priority.</li>
 * </ol>
 */
public final class AllocationPlanner {

    /** Požadavek: položka {@code itemKey} chce {@code quantity} ks produktu. */
    public record Line(Object itemKey, long productId, int quantity) {
    }

    public record Allocation(Object itemKey, long warehouseId, int quantity) {
    }

    public record Missing(long productId, int requested, int available) {
    }

    public record Plan(List<Allocation> allocations, List<Missing> missing) {

        public boolean feasible() {
            return missing.isEmpty();
        }
    }

    /** Klíč dostupnosti (produkt, sklad). */
    public record Key(long productId, long warehouseId) {
    }

    private AllocationPlanner() {
    }

    /**
     * @param lines         požadované položky
     * @param warehouseIds  sklady seřazené podle priority (preferovaný první)
     * @param available     dostupné množství (on_hand − reserved) pro (produkt, sklad); chybějící klíč = 0
     */
    public static Plan plan(List<Line> lines, List<Long> warehouseIds, Map<Key, Integer> available) {
        Map<Long, Integer> demand = new LinkedHashMap<>();
        for (Line line : lines) {
            if (line.quantity() <= 0) {
                throw new IllegalArgumentException("Množství musí být kladné.");
            }
            demand.merge(line.productId(), line.quantity(), Integer::sum);
        }

        List<Missing> missing = new ArrayList<>();
        demand.forEach((productId, requested) -> {
            int total = warehouseIds.stream().mapToInt(w -> avail(available, productId, w)).sum();
            if (total < requested) {
                missing.add(new Missing(productId, requested, total));
            }
        });
        if (!missing.isEmpty()) {
            return new Plan(List.of(), missing);
        }

        for (Long warehouseId : warehouseIds) {
            boolean coversAll = demand.entrySet().stream()
                    .allMatch(e -> avail(available, e.getKey(), warehouseId) >= e.getValue());
            if (coversAll) {
                List<Allocation> all = lines.stream()
                        .map(l -> new Allocation(l.itemKey(), warehouseId, l.quantity()))
                        .toList();
                return new Plan(all, List.of());
            }
        }

        Map<Key, Integer> remaining = new HashMap<>(available);
        List<Allocation> split = new ArrayList<>();
        for (Line line : lines) {
            int toAllocate = line.quantity();
            for (Long warehouseId : warehouseIds) {
                if (toAllocate == 0) {
                    break;
                }
                Key key = new Key(line.productId(), warehouseId);
                int take = Math.min(toAllocate, remaining.getOrDefault(key, 0));
                if (take > 0) {
                    split.add(new Allocation(line.itemKey(), warehouseId, take));
                    remaining.put(key, remaining.get(key) - take);
                    toAllocate -= take;
                }
            }
            if (toAllocate > 0) {
                // nemůže nastat — celková dostupnost byla ověřena výše
                throw new IllegalStateException("Nekonzistentní plán alokace.");
            }
        }
        return new Plan(split, List.of());
    }

    private static int avail(Map<Key, Integer> available, long productId, long warehouseId) {
        return Math.max(0, available.getOrDefault(new Key(productId, warehouseId), 0));
    }
}
