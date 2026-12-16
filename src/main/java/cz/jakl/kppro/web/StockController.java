package cz.jakl.kppro.web;

import cz.jakl.kppro.domain.DomainException;
import cz.jakl.kppro.domain.MovementType;
import cz.jakl.kppro.domain.StockLevel;
import cz.jakl.kppro.service.CatalogService;
import cz.jakl.kppro.service.StockService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Sklady: přehled, příjem, přesun (F6), inventura (O3) a deník pohybů (F5, R3). */
@Controller
@RequestMapping("/stock")
public class StockController {

    private final StockService stock;
    private final CatalogService catalog;

    public StockController(StockService stock, CatalogService catalog) {
        this.stock = stock;
        this.catalog = catalog;
    }

    @GetMapping
    public String overview(Model model) {
        model.addAttribute("overview", stock.overview());
        return "stock/overview";
    }

    @GetMapping("/receipt")
    public String receiptForm(@RequestParam(required = false) Long productId, Model model) {
        model.addAttribute("products", catalog.activeProducts());
        model.addAttribute("warehouses", stock.warehouses());
        model.addAttribute("productId", productId);
        return "stock/receipt";
    }

    @PostMapping("/receipt")
    public String receive(@RequestParam long productId, @RequestParam long warehouseId,
                          @RequestParam int quantity, @RequestParam(required = false) String note,
                          @RequestParam Map<String, String> params, RedirectAttributes ra) {
        try {
            stock.receive(productId, warehouseId, quantity, note);
            Flash.success(ra, "Příjem " + quantity + " ks byl zapsán.");
            return "redirect:/products/" + productId;
        } catch (DomainException e) {
            Flash.error(ra, e.getMessage());
            Flash.keepInput(ra, params);
            return "redirect:/stock/receipt?productId=" + productId;
        }
    }

    @GetMapping("/transfer")
    public String transferForm(@RequestParam(required = false) Long productId, Model model) {
        model.addAttribute("overview", stock.overview());
        model.addAttribute("productId", productId);
        return "stock/transfer";
    }

    @PostMapping("/transfer")
    public String transfer(@RequestParam long fromWarehouseId, @RequestParam long toWarehouseId,
                           @RequestParam long productId, @RequestParam int quantity,
                           @RequestParam(required = false) String note,
                           @RequestParam Map<String, String> params, RedirectAttributes ra) {
        try {
            stock.transfer(fromWarehouseId, toWarehouseId,
                    List.of(new StockService.TransferLine(productId, quantity)), note);
            Flash.success(ra, "Přesun " + quantity + " ks byl zapsán.");
            return "redirect:/products/" + productId;
        } catch (DomainException e) {
            Flash.error(ra, e.getMessage());
            Flash.keepInput(ra, params);
            return "redirect:/stock/transfer?productId=" + productId;
        }
    }

    @GetMapping("/count")
    public String countForm(@RequestParam(required = false) Long warehouseId, Model model) {
        var warehouses = stock.warehouses();
        long selected = warehouseId != null ? warehouseId : warehouses.getFirst().getId();
        model.addAttribute("warehouses", warehouses);
        model.addAttribute("warehouseId", selected);
        model.addAttribute("levels", stock.levelsInWarehouse(selected));
        return "stock/count";
    }

    /**
     * Pole {@code counted_<productId>} = napočítáno (prázdné = produkt se nepočítal),
     * {@code expected_<productId>} = stav v evidenci v okamžiku zobrazení formuláře.
     * Po chybě se vyplněné hodnoty vrátí do formuláře, aby se sklad nemusel počítat znovu.
     */
    @PostMapping("/count")
    public String count(@RequestParam long warehouseId, @RequestParam(required = false) String note,
                        @RequestParam Map<String, String> params, RedirectAttributes ra) {
        Map<Long, Integer> counted = new LinkedHashMap<>();
        Map<Long, Integer> expected = new HashMap<>();
        for (StockLevel level : stock.levelsInWarehouse(warehouseId)) {
            long productId = level.getId().getProductId();
            String raw = params.get("counted_" + productId);
            if (raw != null && !raw.isBlank()) {
                try {
                    counted.put(productId, Integer.parseInt(raw.trim()));
                    String seen = params.get("expected_" + productId);
                    if (seen != null) {
                        expected.put(productId, Integer.parseInt(seen));
                    }
                } catch (NumberFormatException e) {
                    Flash.error(ra, "Neplatné číslo u produktu " + level.getProduct().getCode() + ".");
                    Flash.keepInput(ra, params);
                    return "redirect:/stock/count?warehouseId=" + warehouseId;
                }
            }
        }
        try {
            var result = stock.count(warehouseId, counted, expected, note);
            long changed = result.getLines().stream().filter(l -> l.getDifference() != 0).count();
            Flash.success(ra, "Inventura uložena: " + result.getLines().size() + " produktů, "
                    + changed + " korekcí.");
            return "redirect:/stock/movements?warehouseId=" + warehouseId + "&type=ADJUSTMENT";
        } catch (DomainException e) {
            Flash.error(ra, e.getMessage());
            Flash.keepInput(ra, params);
            return "redirect:/stock/count?warehouseId=" + warehouseId;
        }
    }

    @GetMapping("/movements")
    public String movements(@RequestParam(required = false) Long productId,
                            @RequestParam(required = false) Long warehouseId,
                            @RequestParam(required = false) MovementType type,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                            @RequestParam(defaultValue = "0") int page,
                            Model model) {
        model.addAttribute("result", stock.movements(productId, warehouseId, type, from, to, page));
        model.addAttribute("from", from);
        model.addAttribute("to", to);
        model.addAttribute("products", catalog.allProducts());
        model.addAttribute("warehouses", stock.warehouses());
        model.addAttribute("types", MovementType.values());
        model.addAttribute("productId", productId);
        model.addAttribute("warehouseId", warehouseId);
        model.addAttribute("type", type);
        return "stock/movements";
    }
}
