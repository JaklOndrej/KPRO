package cz.jakl.kppro.web;

import cz.jakl.kppro.service.ReportService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

    private final ReportService reports;

    public HomeController(ReportService reports) {
        this.reports = reports;
    }

    /** Úvodní stránka: co doobjednat (F7) a poslední objednávky. */
    @GetMapping("/")
    public String dashboard(Model model) {
        model.addAttribute("dashboard", reports.dashboard());
        return "dashboard";
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }
}
