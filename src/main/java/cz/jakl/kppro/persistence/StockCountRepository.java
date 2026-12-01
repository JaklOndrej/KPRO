package cz.jakl.kppro.persistence;

import cz.jakl.kppro.domain.StockCount;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StockCountRepository extends JpaRepository<StockCount, Long> {
}
