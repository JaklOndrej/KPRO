package cz.jakl.kppro.domain.report;

import java.math.BigDecimal;

/** Zboží vrácené zákazníky za období: kusy a hodnota v cenách objednávky. */
public record ReturnSummary(long quantity, BigDecimal value) {
}
