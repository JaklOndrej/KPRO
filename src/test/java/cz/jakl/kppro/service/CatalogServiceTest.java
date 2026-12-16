package cz.jakl.kppro.service;

import cz.jakl.kppro.domain.*;
import cz.jakl.kppro.persistence.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

import static cz.jakl.kppro.service.Fixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CatalogServiceTest {

    @Mock ProductRepository products;
    @Mock CategoryRepository categories;
    @Mock WarehouseRepository warehouses;
    @Mock StockLevelRepository stockLevels;
    @Mock StockMovementRepository movements;

    CatalogService service;

    Warehouse hk = warehouse(1, "HK", 1);
    Warehouse trb = warehouse(2, "TRB", 2);
    Category toys = withId(new Category("Hračky", null), 5);

    @BeforeEach
    void setUp() {
        service = new CatalogService(products, categories, warehouses, stockLevels, movements, Fixtures.CLOCK);
    }

    private static CatalogService.ProductData data(String code, List<Long> categoryIds) {
        return new CatalogService.ProductData(code, " Káča ", "", new BigDecimal("45.00"),
                new BigDecimal("129.00"), 10, categoryIds);
    }

    /** Výjimka, jakou Spring vyhodí při porušení unikátního indexu v PostgreSQL. */
    private static DataIntegrityViolationException uniqueViolation(String constraint) {
        return new DataIntegrityViolationException("could not execute statement",
                new SQLException("ERROR: duplicate key value violates unique constraint \"" + constraint + "\""));
    }

    @Test
    void createProductCreatesStockLevelInEveryWarehouse() {
        when(products.save(any())).thenAnswer(inv -> withId(inv.getArgument(0), 10));
        when(categories.findAllById(List.of(5L))).thenReturn(List.of(toys));
        when(warehouses.findAll()).thenReturn(List.of(hk, trb));

        Product product = service.createProduct(data(" KAC-CER ", List.of(5L)));

        assertThat(product.getCode()).isEqualTo("KAC-CER");
        assertThat(product.getName()).isEqualTo("Káča");
        assertThat(product.getDescription()).isNull();
        assertThat(product.getCategories()).containsExactly(toys);
        ArgumentCaptor<StockLevel> captor = ArgumentCaptor.forClass(StockLevel.class);
        verify(stockLevels, times(2)).save(captor.capture());   // I3: řádek stavu pro každý sklad
        assertThat(captor.getAllValues()).extracting(StockLevel::getWarehouse).containsExactly(hk, trb);
    }

    @Test
    void duplicateCodeIsRejectedIgnoringCase() {
        when(products.findByCodeIgnoreCase("kac-cer")).thenReturn(Optional.of(product(10, "KAC-CER", "129.00")));

        assertThatThrownBy(() -> service.createProduct(data("kac-cer", List.of())))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("už existuje");
        verify(products, never()).save(any());
    }

    @Test
    void duplicateCodeRejectedByDatabaseBecomesBusinessError() {
        // souběžné založení: aplikační kontrola nic nenašla, ale DB index zápis odmítne
        when(products.save(any())).thenThrow(uniqueViolation(CatalogService.UX_PRODUCT_CODE));

        assertThatThrownBy(() -> service.createProduct(data("KAC-CER", List.of())))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("KAC-CER");
    }

    @Test
    void otherIntegrityViolationIsNotHidden() {
        DataIntegrityViolationException other = uniqueViolation("ck_product_something");
        when(products.save(any())).thenThrow(other);

        assertThatThrownBy(() -> service.createProduct(data("KAC-CER", List.of()))).isSameAs(other);
    }

    @Test
    void negativePriceIsRejected() {
        var invalid = new CatalogService.ProductData("X", "X", null, new BigDecimal("-1"), BigDecimal.TEN, 0, List.of());

        assertThatThrownBy(() -> service.createProduct(invalid)).isInstanceOf(BusinessRuleException.class);
        verifyNoInteractions(products);
    }

    @Test
    void unknownCategoryIsRejected() {
        when(products.save(any())).thenAnswer(inv -> withId(inv.getArgument(0), 10));
        when(categories.findAllById(List.of(5L, 6L))).thenReturn(List.of(toys));

        assertThatThrownBy(() -> service.createProduct(data("KAC-CER", List.of(5L, 6L))))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("neexistuje");
    }

    @Test
    void updateLocksProductAndKeepsUniqueCodeCheck() {
        Product kaca = product(10, "KAC-CER", "129.00");
        when(products.lockForUpdate(10L)).thenReturn(Optional.of(kaca));
        when(products.findWithCategories(10L)).thenReturn(Optional.of(kaca));
        when(products.findByCodeIgnoreCase("KAC-CER")).thenReturn(Optional.of(kaca));   // vlastní kód nevadí

        service.updateProduct(10, data("KAC-CER", List.of()));

        assertThat(kaca.getMinStock()).isEqualTo(10);
        var inOrder = inOrder(products);
        inOrder.verify(products).lockForUpdate(10L);
        inOrder.verify(products).flush();
    }

    @Test
    void deactivationLocksProductRow() {
        Product kaca = product(10, "KAC-CER", "129.00");
        when(products.lockForUpdate(10L)).thenReturn(Optional.of(kaca));

        service.setProductActive(10, false);

        assertThat(kaca.isActive()).isFalse();
        verify(products, never()).findById(any());
    }

    @Test
    void nonEmptyCategoryCannotBeDeleted() {
        when(categories.lockForUpdate(5L)).thenReturn(Optional.of(toys));
        when(categories.countProducts(5L)).thenReturn(2L);

        assertThatThrownBy(() -> service.deleteCategory(5)).isInstanceOf(BusinessRuleException.class);
        verify(categories, never()).delete(any());
    }

    @Test
    void emptyCategoryIsDeletedUnderLock() {
        when(categories.lockForUpdate(5L)).thenReturn(Optional.of(toys));
        when(categories.countProducts(5L)).thenReturn(0L);

        service.deleteCategory(5);

        var inOrder = inOrder(categories);
        inOrder.verify(categories).lockForUpdate(5L);
        inOrder.verify(categories).countProducts(5L);
        inOrder.verify(categories).delete(toys);
    }

    @Test
    void duplicateCategoryNameRejectedByDatabaseBecomesBusinessError() {
        when(categories.save(any())).thenThrow(uniqueViolation(CatalogService.UX_CATEGORY_NAME));

        assertThatThrownBy(() -> service.createCategory("Hračky", null))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("už existuje");
    }
}
