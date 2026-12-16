package cz.jakl.kppro.persistence;

import cz.jakl.kppro.domain.MovementType;
import cz.jakl.kppro.domain.StockMovement;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.OffsetDateTime;

public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {

    /** Deník pohybů s volitelnými filtry; nejnovější první. */
    @Query("""
            select m from StockMovement m
            join fetch m.product p
            join fetch m.warehouse w
            left join fetch m.allocation a
            left join fetch a.orderItem ai
            left join fetch ai.order ao
            left join fetch m.orderItem ri
            left join fetch ri.order ro
            where (:productId is null or p.id = :productId)
              and (:warehouseId is null or w.id = :warehouseId)
              and (:type is null or m.type = :type)
              and m.createdAt >= :from and m.createdAt < :to
            order by m.createdAt desc, m.id desc
            """)
    Slice<StockMovement> search(Long productId, Long warehouseId, MovementType type,
                                OffsetDateTime from, OffsetDateTime to, Pageable page);

    /** Součet pohybů pro (produkt, sklad) — kontrola invariantu on_hand = SUM(pohyby). */
    @Query("""
            select coalesce(sum(m.quantity), 0) from StockMovement m
            where m.product.id = :productId and m.warehouse.id = :warehouseId
            """)
    long sumQuantity(Long productId, Long warehouseId);
}
