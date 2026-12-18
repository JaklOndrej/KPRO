package cz.jakl.kppro.it;

import cz.jakl.kppro.domain.OrderStatus;
import cz.jakl.kppro.domain.Product;
import cz.jakl.kppro.service.CatalogService;
import cz.jakl.kppro.service.CustomerService;
import cz.jakl.kppro.service.OrderService;
import cz.jakl.kppro.service.StockService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Stránky se vykreslí proti skutečné DB a jsou za přihlášením. */
@AutoConfigureMockMvc
class WebIntegrationTest extends IntegrationTestBase {

    @Autowired MockMvc mvc;
    @Autowired CatalogService catalog;
    @Autowired CustomerService customers;
    @Autowired StockService stock;
    @Autowired OrderService orders;

    private Product stockedProduct(int quantity) {
        Product p = catalog.createProduct(new CatalogService.ProductData("WEB-1", "Webová káča", null,
                new BigDecimal("10.00"), new BigDecimal("129.00"), 0, List.of()));
        stock.receive(p.getId(), hk.getId(), quantity, null);
        return p;
    }

    @Test
    void pagesRequireLogin() throws Exception {
        mvc.perform(get("/")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    @WithMockUser
    void mainPagesRender() throws Exception {
        for (String url : new String[]{"/", "/products", "/products/new", "/categories", "/stock",
                "/stock/receipt", "/stock/transfer", "/stock/count", "/stock/movements", "/customers",
                "/customers/new", "/orders", "/orders/new", "/reports/turnover"}) {
            mvc.perform(get(url)).andExpect(status().isOk());
        }
    }

    @Test
    @WithMockUser
    void unknownOrderGives404() throws Exception {
        mvc.perform(get("/orders/12345")).andExpect(status().isNotFound());
    }

    @Test
    void createProductThroughForm() throws Exception {
        mvc.perform(post("/products/new").with(user("admin")).with(csrf())
                        .param("code", "TEST-1").param("name", "Testovací hračka")
                        .param("purchasePrice", "10").param("salePrice", "20").param("minStock", "1"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/products/*"));
        mvc.perform(get("/products").with(user("admin")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("TEST-1")));
    }

    @Test
    void invalidProductFormIsRenderedWithErrors() throws Exception {
        mvc.perform(post("/products/new").with(user("admin")).with(csrf())
                        .param("code", "").param("name", "").param("salePrice", "-5"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("form", "code", "name", "salePrice"));
    }

    /** Celý průchod objednávky přes formuláře: založení → položka → potvrzení → zaplacení → expedice. */
    @Test
    void orderLifecycleThroughUi() throws Exception {
        Product p = stockedProduct(5);
        long customerId = customers.create(new CustomerService.CustomerData("Webový zákazník", null, null, null)).getId();

        String location = mvc.perform(post("/orders/new").with(user("admin")).with(csrf())
                        .param("customerId", String.valueOf(customerId)))
                .andExpect(status().is3xxRedirection())
                .andReturn().getResponse().getRedirectedUrl();
        long orderId = Long.parseLong(location.substring(location.lastIndexOf('/') + 1));

        mvc.perform(post("/orders/{id}/items", orderId).with(user("admin")).with(csrf())
                        .param("productId", String.valueOf(p.getId())).param("quantity", "2"))
                .andExpect(flash().attribute("success", "Položka byla přidána."));
        for (String action : new String[]{"confirm", "pay", "ship"}) {
            mvc.perform(post("/orders/{id}/" + action, orderId).with(user("admin")).with(csrf()))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(flash().attributeExists("success"));
        }

        assertThat(orders.getDetail(orderId).order().getStatus()).isEqualTo(OrderStatus.SHIPPED);
        assertThat(onHand(p.getId(), hk.getId())).isEqualTo(3);
        mvc.perform(get("/orders/{id}", orderId).with(user("admin")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("WEB-1")));
    }

    /** Nová objednávka nabízí produkty v našeptávači (kód, název, dostupnost), ne v rozbalovacím seznamu. */
    @Test
    void newOrderOffersProductsInPicker() throws Exception {
        Product p = stockedProduct(5);
        long customerId = customers.create(new CustomerService.CustomerData("Našeptávaný zákazník", null, null, null)).getId();
        long orderId = orders.create(customerId, null).getId();

        mvc.perform(get("/orders/{id}", orderId).with(user("admin")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-picker-input")))
                .andExpect(content().string(containsString("data-id=\"" + p.getId() + "\"")))
                .andExpect(content().string(containsString("data-code=\"WEB-1\"")))
                .andExpect(content().string(containsString("5 ks")))
                .andExpect(content().string(containsString("/js/product-picker.js")))
                .andExpect(content().string(not(containsString("<select name=\"productId\""))));
    }

    @Test
    void secondConfirmShowsMessageInsteadOfError() throws Exception {
        Product p = stockedProduct(5);
        long customerId = customers.create(new CustomerService.CustomerData("Webový zákazník", null, null, null)).getId();
        long orderId = orders.create(customerId, null).getId();
        orders.addItem(orderId, p.getId(), 1, null);
        orders.confirm(orderId);

        mvc.perform(post("/orders/{id}/confirm", orderId).with(user("admin")).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("error"));
        assertThat(reserved(p.getId(), hk.getId())).isEqualTo(1);
    }

    @Test
    void transferToSameWarehouseShowsMessageInsteadOfError() throws Exception {
        Product p = stockedProduct(5);

        mvc.perform(post("/stock/transfer").with(user("admin")).with(csrf())
                        .param("fromWarehouseId", String.valueOf(hk.getId()))
                        .param("toWarehouseId", String.valueOf(hk.getId()))
                        .param("productId", String.valueOf(p.getId())).param("quantity", "1"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("error", "Zdrojový a cílový sklad musí být různé."));
        assertThat(onHand(p.getId(), hk.getId())).isEqualTo(5);
    }

    @Test
    void duplicateProductCodeInDifferentCaseShowsFormError() throws Exception {
        stockedProduct(1);

        mvc.perform(post("/products/new").with(user("admin")).with(csrf())
                        .param("code", "web-1").param("name", "Kopie")
                        .param("purchasePrice", "10").param("salePrice", "20").param("minStock", "1"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("už existuje")));
    }

    /** Nesmyslný vstup nesmí skončit chybou 500. */
    @Test
    @WithMockUser
    void badInputIsReportedInsteadOfServerError() throws Exception {
        Product p = stockedProduct(5);
        String product = String.valueOf(p.getId());
        String warehouse = String.valueOf(hk.getId());

        mvc.perform(post("/categories").with(csrf()).param("name", "x".repeat(101)))
                .andExpect(status().is3xxRedirection()).andExpect(flash().attributeExists("error"));
        mvc.perform(post("/stock/receipt").with(csrf()).param("productId", product)
                        .param("warehouseId", warehouse).param("quantity", "2147483647"))
                .andExpect(status().is3xxRedirection()).andExpect(flash().attributeExists("error"));
        mvc.perform(post("/stock/receipt").with(csrf()).param("productId", product)
                        .param("warehouseId", warehouse).param("quantity", ""))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("Některý údaj chybí")));
        mvc.perform(get("/orders").param("status", "FOO")).andExpect(status().isBadRequest());
        mvc.perform(get("/reports/turnover").param("month", "+999999999-12")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Neplatný měsíc")));
        mvc.perform(get("/stock/movements").param("from", "+999999999-12-31").param("to", "")).andExpect(status().isOk());
        mvc.perform(get("/stock/movements").param("page", "-5")).andExpect(status().isOk());
        mvc.perform(get("/stock/movements").param("page", "2147483647")).andExpect(status().isOk());
        mvc.perform(get("/orders").param("page", "2147483647")).andExpect(status().isOk());
        assertThat(onHand(p.getId(), hk.getId())).isEqualTo(5);
    }

    /** Chyba u jednoho produktu nesmí smazat celou vyplněnou inventuru. */
    @Test
    @WithMockUser
    void failedStockCountKeepsEnteredValues() throws Exception {
        Product p = stockedProduct(5);
        String counted = "counted_" + p.getId();

        var result = mvc.perform(post("/stock/count").with(csrf()).param("warehouseId", String.valueOf(hk.getId()))
                        .param(counted, "1000001").param("expected_" + p.getId(), "5").param("note", "prosincová inventura"))
                .andExpect(status().is3xxRedirection()).andExpect(flash().attributeExists("error", "entered"))
                .andReturn();
        mvc.perform(get("/stock/count").param("warehouseId", String.valueOf(hk.getId()))
                        .flashAttrs(result.getFlashMap()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"1000001\"")))
                .andExpect(content().string(containsString("prosincová inventura")));
        assertThat(onHand(p.getId(), hk.getId())).isEqualTo(5);
    }

    @Test
    void ordersAreSearchableAndPagedWithTotals() {
        Product p = stockedProduct(5);
        long jana = customers.create(new CustomerService.CustomerData("Jana Žďárská", null, null, null)).getId();
        long petr = customers.create(new CustomerService.CustomerData("Petr", null, null, null)).getId();
        long first = orders.create(jana, "ESHOP-77").getId();
        orders.addItem(first, p.getId(), 2, new BigDecimal("100.50"));
        for (int i = 0; i < 50; i++) {
            orders.create(petr, null);
        }

        assertThat(orders.search(null, "žďár", 0).items()).singleElement().satisfies(o -> {
            assertThat(o.id()).isEqualTo(first);
            assertThat(o.total()).isEqualByComparingTo("201.00");
        });
        assertThat(orders.search(null, "eshop-77", 0).items()).hasSize(1);
        assertThat(orders.search(null, "%", 0).items()).isEmpty();       // zástupné znaky se hledají doslova
        assertThat(customers.search("_", false)).isEmpty();
        assertThat(catalog.searchProducts(null, "\\", false)).isEmpty();
        assertThat(orders.search(OrderStatus.PAID, null, 0).items()).isEmpty();
        assertThat(orders.search(null, null, 0).items()).hasSize(50);
        assertThat(orders.search(null, null, 0).hasNext()).isTrue();
        assertThat(orders.search(null, null, 1).items()).singleElement().satisfies(o -> assertThat(o.id()).isEqualTo(first));
    }

    /** Migrace V3: Š patří za S, ne až za Z; á před o. */
    @Test
    void namesAreSortedByCzechAlphabet() {
        for (String name : List.of("Xylofon", "Šachy", "Kuchyňka", "Káča", "Saně", "Čáp", "Chodítko", "Houpačka")) {
            customers.create(new CustomerService.CustomerData(name, null, null, null));
        }

        assertThat(customers.activeCustomers()).extracting(c -> c.getName())
                .containsExactly("Čáp", "Houpačka", "Chodítko", "Káča", "Kuchyňka", "Saně", "Šachy", "Xylofon");
    }

    @Test
    @WithMockUser
    void movementsOfInactiveProductStayTraceable() throws Exception {
        Product p = stockedProduct(5);
        catalog.setProductActive(p.getId(), false);

        mvc.perform(get("/stock/movements").param("productId", String.valueOf(p.getId())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("(neaktivní)")));
        assertThat(stock.movements(p.getId(), null, null, LocalDate.of(2100, 1, 1), null, 0).items()).isEmpty();
    }

    /** Stav se změnil během počítání: staré číslo se nesmí předvyplnit, druhé uložení by ho zapsalo. */
    @Test
    @WithMockUser
    void countedValueIsClearedWhenStockChangedMeanwhile() throws Exception {
        Product p = stockedProduct(5);
        var result = mvc.perform(post("/stock/count").with(csrf()).param("warehouseId", String.valueOf(hk.getId()))
                        .param("counted_" + p.getId(), "4321").param("expected_" + p.getId(), "9").param("note", "inventura"))
                .andExpect(flash().attributeExists("error", "entered"))
                .andReturn();

        mvc.perform(get("/stock/count").param("warehouseId", String.valueOf(hk.getId()))
                        .flashAttrs(result.getFlashMap()))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("value=\"4321\""))))
                .andExpect(content().string(containsString("Stav se změnil z 9 na 5 ks")));
    }

    /** Nedostatek → varování → odmítnutí → naskladnění → založení znovu → vychystání. */
    @Test
    @WithMockUser
    void rejectedOrderIsRecreatedAndPicked() throws Exception {
        Product p = stockedProduct(1);
        long customerId = customers.create(new CustomerService.CustomerData("Webový zákazník", null, null, "Testovací 1")).getId();
        long orderId = orders.create(customerId, null).getId();
        orders.addItem(orderId, p.getId(), 4, new BigDecimal("99.00"));

        mvc.perform(get("/orders/{id}", orderId)).andExpect(status().isOk())
                .andExpect(content().string(containsString("teď není dost zboží")));
        mvc.perform(get("/orders/{id}/picking", orderId)).andExpect(status().isConflict());
        mvc.perform(post("/orders/{id}/confirm", orderId).with(csrf())).andExpect(flash().attributeExists("shortages"));
        stock.receive(p.getId(), hk.getId(), 10, null);

        String location = mvc.perform(post("/orders/{id}/recreate", orderId).with(csrf()))
                .andExpect(flash().attributeExists("success")).andReturn().getResponse().getRedirectedUrl();
        long copyId = Long.parseLong(location.substring(location.lastIndexOf('/') + 1));

        assertThat(copyId).isNotEqualTo(orderId);
        assertThat(orders.getDetail(copyId).order().getTotal()).isEqualByComparingTo("396.00");
        mvc.perform(get("/orders/{id}", copyId)).andExpect(status().isOk())
                .andExpect(content().string(not(containsString("teď není dost zboží"))));
        assertThat(orders.confirm(copyId).confirmed()).isTrue();
        mvc.perform(get("/orders/{id}/picking", copyId)).andExpect(status().isOk())
                .andExpect(content().string(containsString("WEB-1")))
                .andExpect(content().string(containsString("4 ks")));
    }
}
