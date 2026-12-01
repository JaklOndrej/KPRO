package cz.jakl.kppro.web;

import cz.jakl.kppro.domain.DomainException;
import cz.jakl.kppro.domain.MovementType;
import cz.jakl.kppro.domain.StockLevel;
import cz.jakl.kppro.service.CatalogService;
import cz.jakl.kppro.service.StockService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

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
                          RedirectAttributes ra) {
        try {
            stock.receive(productId, warehouseId, quantity, note);
            Flash.success(ra, "Příjem " + quantity + " ks byl zapsán.");
            return "redirect:/products/" + productId;
        } catch (DomainException e) {
            Flash.error(ra, e.getMessage());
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
                           @RequestParam(required = false) String note, RedirectAttributes ra) {
        try {
            stock.transfer(fromWarehouseId, toWarehouseId,
                    List.of(new StockService.TransferLine(productId, quantity)), note);
            Flash.success(ra, "Přesun " + quantity + " ks byl zapsán.");
            return "redirect:/products/" + productId;
        } catch (DomainException e) {
            Flash.error(ra, e.getMessage());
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
     * Pole {@code counted_<productId>}; prázdné pole = produkt se nepočítal.
     */
    @PostMapping("/count")
    public String count(@RequestParam long warehouseId, @RequestParam(required = false) String note,
                        @RequestParam Map<String, String> params, RedirectAttributes ra) {
        Map<Long, Integer> counted = new LinkedHashMap<>();
        for (StockLevel level : stock.levelsInWarehouse(warehouseId)) {
            String raw = params.get("counted_" + level.getId().getProductId());
            if (raw != null && !raw.isBlank()) {
                try {
                    counted.put(level.getId().getProductId(), Integer.parseInt(raw.trim()));
                } catch (NumberFormatException e) {
                    Flash.error(ra, "Neplatné číslo u produktu " + level.getProduct().getCode() + ".");
                    return "redirect:/stock/count?warehouseId=" + warehouseId;
                }
            }
        }
        try {
            var result = stock.count(warehouseId, counted, note);
            long changed = result.getLines().stream().filter(l -> l.getDifference() != 0).count();
            Flash.success(ra, "Inventura uložena: " + result.getLines().size() + " produktů, "
                    + changed + " korekcí.");
            return "redirect:/stock/movements?warehouseId=" + warehouseId + "&type=ADJUSTMENT";
        } catch (DomainException e) {
            Flash.error(ra, e.getMessage());
            return "redirect:/stock/count?warehouseId=" + warehouseId;
        }
    }

    @GetMapping("/movements")
    public String movements(@RequestParam(required = false) Long productId,
                            @RequestParam(required = false) Long warehouseId,
                            @RequestParam(required = false) MovementType type,
                            Model model) {
        model.addAttribute("movements", stock.movements(productId, warehouseId, type, 500));
        model.addAttribute("products", catalog.activeProducts());
        model.addAttribute("warehouses", stock.warehouses());
        model.addAttribute("types", MovementType.values());
        model.addAttribute("productId", productId);
        model.addAttribute("warehouseId", warehouseId);
        model.addAttribute("type", type);
        return "stock/movements";
    }
}
