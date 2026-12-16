package cz.jakl.kppro.domain.report;

import cz.jakl.kppro.domain.OrderStatus;

/** Počet objednávek v jednom stavu (přehled „k vyřízení“). */
public record StatusCount(OrderStatus status, long count) {
}
