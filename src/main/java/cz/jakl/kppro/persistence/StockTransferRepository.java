package cz.jakl.kppro.persistence;

import cz.jakl.kppro.domain.StockTransfer;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StockTransferRepository extends JpaRepository<StockTransfer, Long> {
}
