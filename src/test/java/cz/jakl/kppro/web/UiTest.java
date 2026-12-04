package cz.jakl.kppro.web;

import cz.jakl.kppro.domain.report.StockAlert;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class UiTest {

    private final Ui ui = new Ui();

    @Test
    void meterShowsShareOfMinimum() {
        assertThat(ui.meterPercent(3, 10)).isEqualTo(30);
        assertThat(ui.meterPercent(2, 3)).isEqualTo(67);
    }

    @Test
    void meterIsEmptyWhenNothingAvailable() {
        assertThat(ui.meterPercent(0, 10)).isZero();
        assertThat(ui.meterPercent(-2, 10)).isZero();
    }

    @Test
    void meterIsCappedAtMinimum() {
        assertThat(ui.meterPercent(25, 10)).isEqualTo(100);
    }

    @Test
    void meterWithoutMinimumIsFullWhenAnythingAvailable() {
        assertThat(ui.meterPercent(1, 0)).isEqualTo(100);
        assertThat(ui.meterPercent(0, 0)).isZero();
    }

    @Test
    void meterClassFollowsAlert() {
        assertThat(ui.meterClass(StockAlert.OUT)).isEqualTo("out");
        assertThat(ui.meterClass(StockAlert.LOW)).isEqualTo("low");
        assertThat(ui.meterClass(null)).isEmpty();
    }
}
