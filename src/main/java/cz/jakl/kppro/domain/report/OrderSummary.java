package cz.jakl.kppro.domain.report;

import cz.jakl.kppro.domain.OrderStatus;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/** Řádek seznamu objednávek; {@code total} = součet nestornovaných položek. */
public record OrderSummary(Long id, String number, String customerName, OffsetDateTime createdAt,
                           OffsetDateTime statusChangedAt, OrderStatus status, BigDecimal total) {
}
