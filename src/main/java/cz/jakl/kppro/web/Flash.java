package cz.jakl.kppro.web;

import cz.jakl.kppro.domain.DomainException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.HashMap;
import java.util.Map;

/** Provede akci a výsledek (úspěch / doménovou chybu) předá jako hlášku po redirectu. */
final class Flash {

    private Flash() {
    }

    static String run(RedirectAttributes ra, String redirectTo, String successMessage, Runnable action) {
        try {
            action.run();
            if (successMessage != null) {
                ra.addFlashAttribute("success", successMessage);
            }
        } catch (DomainException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:" + redirectTo;
    }

    /** Po chybě vrátí do formuláře, co uživatel vyplnil (v šabloně {@code entered}). */
    static void keepInput(RedirectAttributes ra, Map<String, String> params) {
        Map<String, String> entered = new HashMap<>(params);
        entered.remove("_csrf");
        ra.addFlashAttribute("entered", entered);
    }

    static void error(RedirectAttributes ra, String message) {
        ra.addFlashAttribute("error", message);
    }

    static void success(RedirectAttributes ra, String message) {
        ra.addFlashAttribute("success", message);
    }
}
