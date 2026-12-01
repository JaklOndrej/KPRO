package cz.jakl.kppro.web;

import cz.jakl.kppro.domain.DomainException;
import cz.jakl.kppro.domain.Product;
import cz.jakl.kppro.service.CatalogService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/products")
public class ProductController {

    private final CatalogService catalog;

    public ProductController(CatalogService catalog) {
        this.catalog = catalog;
    }

    @GetMapping
    public String list(@RequestParam(required = false) Long categoryId,
                       @RequestParam(required = false) String q,
                       @RequestParam(defaultValue = "false") boolean inactive,
                       Model model) {
        model.addAttribute("rows", catalog.searchProducts(categoryId, q, inactive));
        model.addAttribute("categories", catalog.categories());
        model.addAttribute("categoryId", categoryId);
        model.addAttribute("q", q);
        model.addAttribute("inactive", inactive);
        return "products/list";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable long id, Model model) {
        model.addAttribute("detail", catalog.getProductDetail(id));
        return "products/detail";
    }

    @GetMapping("/new")
    public String createForm(Model model) {
        return form(model, new ProductForm(), null);
    }

    @PostMapping("/new")
    public String create(@Valid @ModelAttribute("form") ProductForm form, BindingResult binding,
                         Model model, RedirectAttributes ra) {
        if (binding.hasErrors()) {
            return form(model, form, null);
        }
        try {
            Product p = catalog.createProduct(form.toData());
            Flash.success(ra, "Produkt " + p.getCode() + " byl založen.");
            return "redirect:/products/" + p.getId();
        } catch (DomainException e) {
            model.addAttribute("error", e.getMessage());
            return form(model, form, null);
        }
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable long id, Model model) {
        return form(model, ProductForm.of(catalog.getProductDetail(id).product()), id);
    }

    @PostMapping("/{id}/edit")
    public String update(@PathVariable long id, @Valid @ModelAttribute("form") ProductForm form,
                         BindingResult binding, Model model, RedirectAttributes ra) {
        if (binding.hasErrors()) {
            return form(model, form, id);
        }
        try {
            catalog.updateProduct(id, form.toData());
            Flash.success(ra, "Produkt byl uložen.");
            return "redirect:/products/" + id;
        } catch (DomainException e) {
            model.addAttribute("error", e.getMessage());
            return form(model, form, id);
        }
    }

    @PostMapping("/{id}/active")
    public String setActive(@PathVariable long id, @RequestParam boolean active, RedirectAttributes ra) {
        return Flash.run(ra, "/products/" + id, active ? "Produkt je opět aktivní." : "Produkt byl deaktivován.",
                () -> catalog.setProductActive(id, active));
    }

    private String form(Model model, ProductForm form, Long id) {
        model.addAttribute("form", form);
        model.addAttribute("productId", id);
        model.addAttribute("categories", catalog.categories());
        return "products/form";
    }
}
