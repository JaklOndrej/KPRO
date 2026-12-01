package cz.jakl.kppro.web;

import cz.jakl.kppro.domain.Category;
import cz.jakl.kppro.domain.Product;
import cz.jakl.kppro.service.CatalogService;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Formulář produktu (validace vstupu v prezentační vrstvě). */
public class ProductForm {

    @NotBlank(message = "Kód je povinný")
    @Size(max = 50)
    private String code;

    @NotBlank(message = "Název je povinný")
    @Size(max = 200)
    private String name;

    private String description;

    @NotNull(message = "Zadejte nákupní cenu")
    @DecimalMin(value = "0", message = "Cena nesmí být záporná")
    @Digits(integer = 10, fraction = 2)
    private BigDecimal purchasePrice;

    @NotNull(message = "Zadejte prodejní cenu")
    @DecimalMin(value = "0", message = "Cena nesmí být záporná")
    @Digits(integer = 10, fraction = 2)
    private BigDecimal salePrice;

    @NotNull(message = "Zadejte minimální zásobu")
    @Min(value = 0, message = "Minimální zásoba nesmí být záporná")
    private Integer minStock = 0;

    private List<Long> categoryIds = new ArrayList<>();

    public static ProductForm of(Product p) {
        ProductForm f = new ProductForm();
        f.code = p.getCode();
        f.name = p.getName();
        f.description = p.getDescription();
        f.purchasePrice = p.getPurchasePrice();
        f.salePrice = p.getSalePrice();
        f.minStock = p.getMinStock();
        f.categoryIds = new ArrayList<>(p.getCategories().stream().map(Category::getId).toList());
        return f;
    }

    public CatalogService.ProductData toData() {
        return new CatalogService.ProductData(code, name, description, purchasePrice, salePrice,
                minStock == null ? 0 : minStock, categoryIds);
    }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public BigDecimal getPurchasePrice() { return purchasePrice; }
    public void setPurchasePrice(BigDecimal purchasePrice) { this.purchasePrice = purchasePrice; }
    public BigDecimal getSalePrice() { return salePrice; }
    public void setSalePrice(BigDecimal salePrice) { this.salePrice = salePrice; }
    public Integer getMinStock() { return minStock; }
    public void setMinStock(Integer minStock) { this.minStock = minStock; }
    public List<Long> getCategoryIds() { return categoryIds; }
    public void setCategoryIds(List<Long> categoryIds) { this.categoryIds = categoryIds == null ? new ArrayList<>() : categoryIds; }
}
