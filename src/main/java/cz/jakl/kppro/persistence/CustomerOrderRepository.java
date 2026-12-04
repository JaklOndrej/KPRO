package cz.jakl.kppro.persistence;

import cz.jakl.kppro.domain.CustomerOrder;
import cz.jakl.kppro.domain.OrderStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface CustomerOrderRepository extends JpaRepository<CustomerOrder, Long> {

    @Query(value = "select nextval('customer_order_number_seq')", nativeQuery = true)
    long nextNumber();

    /**
     * Zamkne řádek objednávky ({@code SELECT … FOR UPDATE}) do konce transakce. Každá změna objednávky
     * začíná tímto zámkem, takže dvě souběžné akce nad stejnou objednávkou (dvojklik na „Potvrdit“)
     * proběhnou za sebou a druhá už vidí nový stav.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from CustomerOrder o where o.id = :id")
    Optional<CustomerOrder> lockById(Long id);

    /** Objednávka se zákazníkem, položkami a produkty (detail, změny stavu). */
    @Query("""
            select distinct o from CustomerOrder o
            join fetch o.customer
            left join fetch o.items i
            left join fetch i.product
            where o.id = :id
            """)
    Optional<CustomerOrder> findWithItems(Long id);

    @Query("""
            select o from CustomerOrder o join fetch o.customer c
            where (:status is null or o.status = :status)
              and (:customerId is null or c.id = :customerId)
            order by o.createdAt desc, o.id desc
            """)
    List<CustomerOrder> search(OrderStatus status, Long customerId, Pageable page);
}
