package cz.jakl.kppro.service;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;

/**
 * Období pro dotazy: od (včetně) do (bez). Nezadané nebo nesmyslně vzdálené datum se nahradí
 * krajní hodnotou, takže dotaz dostane vždy obě meze a nic nepřeteče.
 */
record Period(OffsetDateTime from, OffsetDateTime to) {

    private static final LocalDate MIN = LocalDate.of(2000, 1, 1);
    private static final LocalDate MAX = LocalDate.of(2200, 1, 1);

    /** Oba krajní dny včetně; null = bez omezení. */
    static Period ofDays(LocalDate from, LocalDate to, ZoneId zone) {
        LocalDate first = from == null || from.isBefore(MIN) ? MIN : from;
        LocalDate last = to == null || to.isAfter(MAX) ? MAX : to;
        return new Period(first.isAfter(MAX) ? start(MAX, zone) : start(first, zone),
                last.isBefore(MIN) ? start(MIN, zone) : start(last.plusDays(1), zone));
    }

    static Period all(ZoneId zone) {
        return ofDays(null, null, zone);
    }

    private static OffsetDateTime start(LocalDate day, ZoneId zone) {
        return day.atStartOfDay(zone).toOffsetDateTime();
    }
}
