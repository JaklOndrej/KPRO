package cz.jakl.kppro.web;

import cz.jakl.kppro.domain.MovementType;
import cz.jakl.kppro.domain.OrderStatus;
import cz.jakl.kppro.domain.report.StockAlert;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Pomocník pro šablony ({@code ${@ui.money(x)}}): formátování a barvy. */
@Component("ui")
public class Ui {

    private static final Locale CS = Locale.forLanguageTag("cs-CZ");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("d. M. yyyy HH:mm", CS);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d. M. yyyy", CS);

    public String money(BigDecimal value) {
        if (value == null) {
            return "";
        }
        NumberFormat f = NumberFormat.getNumberInstance(CS);
        f.setMinimumFractionDigits(2);
        f.setMaximumFractionDigits(2);
        return f.format(value) + " Kč";
    }

    public String dateTime(OffsetDateTime t) {
        return t == null ? "" : t.format(DATE_TIME);
    }

    public String date(OffsetDateTime t) {
        return t == null ? "" : t.format(DATE);
    }

    public String statusBadge(OrderStatus s) {
        return switch (s) {
            case NEW -> "tag-new";
            case CONFIRMED -> "tag-confirmed";
            case PAID -> "tag-paid";
            case SHIPPED -> "tag-shipped";
            case CANCELLED -> "tag-cancelled";
            case REJECTED -> "tag-rejected";
        };
    }

    /** Barva řádku podle zásoby („ať vidím, co hoří“). */
    public String alertRow(StockAlert alert) {
        if (alert == null) {
            return "";
        }
        return switch (alert) {
            case OUT -> "table-danger";
            case LOW -> "table-warning";
            case OK -> "";
        };
    }

    public String alertBadge(StockAlert alert) {
        if (alert == null) {
            return "";
        }
        return switch (alert) {
            case OUT -> "tag-out";
            case LOW -> "tag-low";
            case OK -> "tag-ok";
        };
    }

    public String alertLabel(StockAlert alert) {
        if (alert == null) {
            return "";
        }
        return switch (alert) {
            case OUT -> "Není skladem";
            case LOW -> "Pod minimem";
            case OK -> "OK";
        };
    }

    /**
     * Šířka měřáku „kolik z minima mám“ v procentech (0–100).
     * Plný měřák = dostupné množství dosahuje minimální zásoby.
     */
    public long meterPercent(long available, int minStock) {
        if (minStock <= 0) {
            return available > 0 ? 100 : 0;
        }
        long pct = Math.round(available * 100.0 / minStock);
        return Math.clamp(pct, 0, 100);
    }

    public String meterClass(StockAlert alert) {
        if (alert == null) {
            return "";
        }
        return switch (alert) {
            case OUT -> "out";
            case LOW -> "low";
            case OK -> "ok";
        };
    }

    public String movementClass(MovementType type) {
        return switch (type) {
            case RECEIPT, TRANSFER_IN, RETURN -> "text-success";
            case ISSUE, TRANSFER_OUT -> "text-danger";
            case ADJUSTMENT -> "text-warning-emphasis";
        };
    }

    public String signed(int quantity) {
        return quantity > 0 ? "+" + quantity : String.valueOf(quantity);
    }
}
