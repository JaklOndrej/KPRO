package cz.jakl.kppro.persistence;

import cz.jakl.kppro.domain.OrderItemAllocation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface OrderItemAllocationRepository extends JpaRepository<OrderItemAllocation, Long> {

    @Query("""
            select a from OrderItemAllocation a
            join fetch a.warehouse
            join fetch a.orderItem i
            where i.order.id = :orderId
            order by i.id, a.id
            """)
    List<OrderItemAllocation> findByOrderId(Long orderId);
}
