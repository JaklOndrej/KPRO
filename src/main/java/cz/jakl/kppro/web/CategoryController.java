package cz.jakl.kppro.web;

import cz.jakl.kppro.service.CatalogService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/categories")
public class CategoryController {

    private final CatalogService catalog;

    public CategoryController(CatalogService catalog) {
        this.catalog = catalog;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("categories", catalog.categories());
        model.addAttribute("counts", catalog.productCountsByCategory());
        return "categories/list";
    }

    @PostMapping
    public String create(@RequestParam String name, @RequestParam(required = false) String description,
                         RedirectAttributes ra) {
        return Flash.run(ra, "/categories", "Kategorie byla přidána.",
                () -> catalog.createCategory(name, description));
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable long id, Model model) {
        model.addAttribute("category", catalog.getCategory(id));
        return "categories/form";
    }

    @PostMapping("/{id}/edit")
    public String update(@PathVariable long id, @RequestParam String name,
                         @RequestParam(required = false) String description, RedirectAttributes ra) {
        return Flash.run(ra, "/categories", "Kategorie byla uložena.",
                () -> catalog.updateCategory(id, name, description));
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable long id, RedirectAttributes ra) {
        return Flash.run(ra, "/categories", "Kategorie byla smazána.", () -> catalog.deleteCategory(id));
    }
}
