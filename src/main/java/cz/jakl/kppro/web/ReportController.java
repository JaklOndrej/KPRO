package cz.jakl.kppro.web;

import cz.jakl.kppro.service.ReportService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.YearMonth;
import java.time.format.DateTimeParseException;

@Controller
@RequestMapping("/reports")
public class ReportController {

    private final ReportService reports;

    public ReportController(ReportService reports) {
        this.reports = reports;
    }

    /** Obrat po kategoriích za měsíc (F8); parametr {@code month} ve tvaru 2026-11. */
    @GetMapping("/turnover")
    public String turnover(@RequestParam(required = false) String month, Model model) {
        YearMonth ym;
        try {
            ym = month == null || month.isBlank() ? reports.currentMonth() : YearMonth.parse(month);
            if (ym.getYear() < 2000 || ym.getYear() > 2100) {
                throw new DateTimeParseException("Rok mimo rozsah", month, 0);
            }
        } catch (DateTimeParseException e) {
            ym = reports.currentMonth();
            model.addAttribute("error", "Neplatný měsíc, zobrazuji aktuální.");
        }
        model.addAttribute("report", reports.turnover(ym));
        model.addAttribute("month", ym.toString());
        model.addAttribute("prev", ym.minusMonths(1).toString());
        model.addAttribute("next", ym.plusMonths(1).toString());
        return "reports/turnover";
    }
}
