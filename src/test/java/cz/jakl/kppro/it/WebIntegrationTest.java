package cz.jakl.kppro.it;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Stránky se vykreslí proti skutečné DB a jsou za přihlášením. */
@AutoConfigureMockMvc
class WebIntegrationTest extends IntegrationTestBase {

    @Autowired MockMvc mvc;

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
}
