package cz.jakl.kppro.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Úvodní stránka. Zatím jen zástupná, dashboard (F7) přibude v kroku UI. */
@Controller
public class HomeController {

    @GetMapping("/")
    public String home() {
        return "home";
    }
}
