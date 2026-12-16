package cz.jakl.kppro.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

class PeriodTest {

    private static final ZoneId PRAGUE = ZoneId.of("Europe/Prague");

    @Test
    void bothDaysAreIncluded() {
        LocalDate day = LocalDate.of(2026, 12, 4);

        Period period = Period.ofDays(day, day, PRAGUE);

        assertThat(period.from()).isEqualTo("2026-12-04T00:00+01:00");
        assertThat(period.to()).isEqualTo("2026-12-05T00:00+01:00");
    }

    @Test
    void missingOrExtremeDatesAreReplacedByLimits() {
        Period all = Period.all(PRAGUE);

        assertThat(Period.ofDays(LocalDate.MIN, LocalDate.MAX, PRAGUE)).isEqualTo(all);
        assertThat(all.from()).isBefore(all.to());
    }
}
