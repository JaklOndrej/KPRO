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
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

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
                .andExpect(content().string(org.hamcrest.Matchers.containsString("TEST-1")));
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
                .andExpect(content().string(org.hamcrest.Matchers.containsString("WEB-1")));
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
                .andExpect(content().string(org.hamcrest.Matchers.containsString("už existuje")));
    }
}
