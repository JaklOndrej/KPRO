package cz.jakl.kppro.persistence;

import cz.jakl.kppro.domain.Warehouse;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WarehouseRepository extends JpaRepository<Warehouse, Long> {

    /** Sklady v pořadí preference (O1, I4). */
    List<Warehouse> findAllByOrderByPriorityAscIdAsc();
}
