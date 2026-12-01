package cz.jakl.kppro.domain.report;

import java.math.BigDecimal;

/** Obrat jedné kategorie za období (F8). */
public record CategoryTurnover(String category, long quantity, BigDecimal turnover) {
}
