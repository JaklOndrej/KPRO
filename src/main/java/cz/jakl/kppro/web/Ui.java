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
            case NEW -> "text-bg-secondary";
            case CONFIRMED -> "text-bg-info";
            case PAID -> "text-bg-primary";
            case SHIPPED -> "text-bg-success";
            case CANCELLED -> "text-bg-dark";
            case REJECTED -> "text-bg-danger";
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
            case OUT -> "text-bg-danger";
            case LOW -> "text-bg-warning";
            case OK -> "text-bg-success";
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
