package cz.jakl.kppro.persistence;

import cz.jakl.kppro.domain.StockLevel;
import cz.jakl.kppro.domain.StockLevelId;
import cz.jakl.kppro.domain.report.ProductStockSummary;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;

public interface StockLevelRepository extends JpaRepository<StockLevel, StockLevelId> {

    /**
     * Zamkne řádky stavu daných produktů ve všech skladech ({@code SELECT … FOR UPDATE}, T5).
     * Pevné pořadí zamykání (produkt, sklad) brání deadlocku dvou souběžných transakcí.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select s from StockLevel s
            where s.id.productId in :productIds
            order by s.id.productId, s.id.warehouseId
            """)
    List<StockLevel> lockByProductIds(Collection<Long> productIds);

    /** Stavy daných produktů bez zámku — jen pro zobrazení, ne pro rozhodování. */
    @Query("select s from StockLevel s where s.id.productId in :productIds")
    List<StockLevel> findByProductIds(Collection<Long> productIds);

    @Query("""
            select s from StockLevel s join fetch s.warehouse w
            where s.id.productId = :productId
            order by w.priority, w.id
            """)
    List<StockLevel> findByProductId(Long productId);

    @Query("""
            select s from StockLevel s join fetch s.product p join fetch s.warehouse w
            where p.active = true
            order by p.name, w.priority
            """)
    List<StockLevel> findAllActiveWithProductAndWarehouse();

    @Query("""
            select s from StockLevel s join fetch s.product p
            where s.id.warehouseId = :warehouseId and p.active = true
            order by p.name
            """)
    List<StockLevel> findActiveByWarehouseId(Long warehouseId);

    /** Souhrn přes sklady pro všechny aktivní produkty. */
    @Query("""
            select new cz.jakl.kppro.domain.report.ProductStockSummary(
                       p.id, p.code, p.name, p.minStock, sum(s.onHand), sum(s.reserved))
            from StockLevel s join s.product p
            where p.active = true
            group by p.id, p.code, p.name, p.minStock
            order by p.name
            """)
    List<ProductStockSummary> summarizeActiveProducts();

    /** Produkty, jejichž dostupné množství je pod minimem (F7). */
    @Query("""
            select new cz.jakl.kppro.domain.report.ProductStockSummary(
                       p.id, p.code, p.name, p.minStock, sum(s.onHand), sum(s.reserved))
            from StockLevel s join s.product p
            where p.active = true
            group by p.id, p.code, p.name, p.minStock
            having sum(s.onHand) - sum(s.reserved) < p.minStock
            order by sum(s.onHand) - sum(s.reserved), p.name
            """)
    List<ProductStockSummary> findBelowMinimum();
}
