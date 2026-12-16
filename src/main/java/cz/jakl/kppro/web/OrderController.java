package cz.jakl.kppro.web;

import cz.jakl.kppro.domain.CustomerOrder;
import cz.jakl.kppro.domain.DomainException;
import cz.jakl.kppro.domain.OrderStatus;
import cz.jakl.kppro.service.CatalogService;
import cz.jakl.kppro.service.CustomerService;
import cz.jakl.kppro.service.OrderService;
import cz.jakl.kppro.service.StockService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;

@Controller
@RequestMapping("/orders")
public class OrderController {

    private final OrderService orders;
    private final CustomerService customers;
    private final CatalogService catalog;
    private final StockService stock;

    public OrderController(OrderService orders, CustomerService customers, CatalogService catalog, StockService stock) {
        this.orders = orders;
        this.customers = customers;
        this.catalog = catalog;
        this.stock = stock;
    }

    @GetMapping
    public String list(@RequestParam(required = false) OrderStatus status,
                       @RequestParam(required = false) String q,
                       @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("result", orders.search(status, q, page));
        model.addAttribute("q", q);
        model.addAttribute("statuses", OrderStatus.values());
        model.addAttribute("status", status);
        return "orders/list";
    }

    @GetMapping("/new")
    public String createForm(@RequestParam(required = false) Long customerId, Model model) {
        model.addAttribute("customers", customers.activeCustomers());
        model.addAttribute("customerId", customerId);
        return "orders/new";
    }

    @PostMapping("/new")
    public String create(@RequestParam long customerId, @RequestParam(required = false) String note,
                         RedirectAttributes ra) {
        try {
            CustomerOrder order = orders.create(customerId, note);
            Flash.success(ra, "Objednávka " + order.getNumber() + " byla založena. Přidejte položky.");
            return "redirect:/orders/" + order.getId();
        } catch (DomainException e) {
            Flash.error(ra, e.getMessage());
            return "redirect:/orders/new";
        }
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable long id, Model model) {
        OrderService.OrderDetail detail = orders.getDetail(id);
        model.addAttribute("detail", detail);
        model.addAttribute("order", detail.order());
        if (detail.order().getStatus() == OrderStatus.NEW) {
            model.addAttribute("productRows", catalog.searchProducts(null, null, false));
        }
        if (detail.order().getStatus() == OrderStatus.SHIPPED) {
            model.addAttribute("warehouses", stock.warehouses());
        }
        return "orders/detail";
    }

    /** Vychystávací list k vytištění. */
    @GetMapping("/{id}/picking")
    public String picking(@PathVariable long id, Model model) {
        model.addAttribute("list", orders.pickingList(id));
        return "orders/picking";
    }

    /** Nová objednávka podle odmítnuté. */
    @PostMapping("/{id}/recreate")
    public String recreate(@PathVariable long id, RedirectAttributes ra) {
        try {
            CustomerOrder copy = orders.recreateRejected(id);
            Flash.success(ra, "Nová objednávka " + copy.getNumber() + " má stejné položky a ceny. Zkontrolujte ji a potvrďte.");
            return "redirect:/orders/" + copy.getId();
        } catch (DomainException e) {
            Flash.error(ra, e.getMessage());
            return "redirect:/orders/" + id;
        }
    }

    @PostMapping("/{id}/items")
    public String addItem(@PathVariable long id, @RequestParam long productId, @RequestParam int quantity,
                          @RequestParam(required = false) BigDecimal unitPrice, RedirectAttributes ra) {
        return Flash.run(ra, "/orders/" + id, "Položka byla přidána.",
                () -> orders.addItem(id, productId, quantity, unitPrice));
    }

    @PostMapping("/{id}/items/{itemId}/remove")
    public String removeItem(@PathVariable long id, @PathVariable long itemId, RedirectAttributes ra) {
        return Flash.run(ra, "/orders/" + id, "Položka byla odebrána.", () -> orders.removeItem(id, itemId));
    }

    @PostMapping("/{id}/items/{itemId}/cancel")
    public String cancelItem(@PathVariable long id, @PathVariable long itemId,
                             @RequestParam(required = false) String reason, RedirectAttributes ra) {
        return Flash.run(ra, "/orders/" + id, "Položka byla stornována, rezervace uvolněna.",
                () -> orders.cancelItem(id, itemId, reason));
    }

    @PostMapping("/{id}/items/{itemId}/return")
    public String returnItem(@PathVariable long id, @PathVariable long itemId, @RequestParam int quantity,
                             @RequestParam long warehouseId, @RequestParam String reason, RedirectAttributes ra) {
        return Flash.run(ra, "/orders/" + id, "Vratka byla zapsána.",
                () -> orders.returnItem(id, itemId, quantity, warehouseId, reason));
    }

    @PostMapping("/{id}/confirm")
    public String confirm(@PathVariable long id, RedirectAttributes ra) {
        try {
            OrderService.ConfirmationResult result = orders.confirm(id);
            if (result.confirmed()) {
                Flash.success(ra, "Objednávka je potvrzena, zboží je rezervováno.");
            } else {
                ra.addFlashAttribute("shortages", result.shortages());
                Flash.error(ra, "Objednávka byla odmítnuta — nedostatek zásob.");
            }
        } catch (DomainException e) {
            Flash.error(ra, e.getMessage());
        }
        return "redirect:/orders/" + id;
    }

    @PostMapping("/{id}/pay")
    public String pay(@PathVariable long id, RedirectAttributes ra) {
        return Flash.run(ra, "/orders/" + id, "Objednávka je zaplacena.", () -> orders.markPaid(id));
    }

    @PostMapping("/{id}/ship")
    public String ship(@PathVariable long id, RedirectAttributes ra) {
        return Flash.run(ra, "/orders/" + id, "Objednávka byla expedována, zboží odepsáno ze skladu.",
                () -> orders.ship(id));
    }

    @PostMapping("/{id}/cancel")
    public String cancel(@PathVariable long id, @RequestParam(required = false) String reason,
                         RedirectAttributes ra) {
        return Flash.run(ra, "/orders/" + id, "Objednávka byla stornována.", () -> orders.cancel(id, reason));
    }
}
