package cz.jakl.kppro.web;

import cz.jakl.kppro.domain.Customer;
import cz.jakl.kppro.domain.DomainException;
import cz.jakl.kppro.service.CustomerService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Zákazníci — bez mazání, jen deaktivace (R4). */
@Controller
@RequestMapping("/customers")
public class CustomerController {

    private final CustomerService customers;

    public CustomerController(CustomerService customers) {
        this.customers = customers;
    }

    @GetMapping
    public String list(@RequestParam(required = false) String q,
                       @RequestParam(defaultValue = "false") boolean inactive, Model model) {
        model.addAttribute("customers", customers.search(q, inactive));
        model.addAttribute("q", q);
        model.addAttribute("inactive", inactive);
        return "customers/list";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable long id, Model model) {
        model.addAttribute("customer", customers.get(id));
        model.addAttribute("orders", customers.ordersOf(id));
        return "customers/detail";
    }

    @GetMapping("/new")
    public String createForm(Model model) {
        return form(model, new CustomerForm(), null);
    }

    @PostMapping("/new")
    public String create(@Valid @ModelAttribute("form") CustomerForm form, BindingResult binding,
                         Model model, RedirectAttributes ra) {
        if (binding.hasErrors()) {
            return form(model, form, null);
        }
        try {
            Customer c = customers.create(form.toData());
            Flash.success(ra, "Zákazník byl založen.");
            return "redirect:/customers/" + c.getId();
        } catch (DomainException e) {
            model.addAttribute("error", e.getMessage());
            return form(model, form, null);
        }
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable long id, Model model) {
        return form(model, CustomerForm.of(customers.get(id)), id);
    }

    @PostMapping("/{id}/edit")
    public String update(@PathVariable long id, @Valid @ModelAttribute("form") CustomerForm form,
                         BindingResult binding, Model model, RedirectAttributes ra) {
        if (binding.hasErrors()) {
            return form(model, form, id);
        }
        return Flash.run(ra, "/customers/" + id, "Zákazník byl uložen.", () -> customers.update(id, form.toData()));
    }

    @PostMapping("/{id}/active")
    public String setActive(@PathVariable long id, @RequestParam boolean active, RedirectAttributes ra) {
        return Flash.run(ra, "/customers/" + id, active ? "Zákazník je opět aktivní." : "Zákazník byl deaktivován.",
                () -> customers.setActive(id, active));
    }

    private String form(Model model, CustomerForm form, Long id) {
        model.addAttribute("form", form);
        model.addAttribute("customerId", id);
        return "customers/form";
    }
}
