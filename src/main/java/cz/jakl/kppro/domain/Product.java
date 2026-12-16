package cz.jakl.kppro.domain;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.text.Collator;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Produkt = skladová položka; varianta (barva) je samostatný produkt (O4). Nemaže se (O12). */
@Entity
@Table(name = "product")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String code;

    @Column(nullable = false, length = 200)
    private String name;

    private String description;

    @Column(name = "purchase_price", nullable = false)
    private BigDecimal purchasePrice;

    @Column(name = "sale_price", nullable = false)
    private BigDecimal salePrice;

    @Column(name = "min_stock", nullable = false)
    private int minStock;

    @Column(nullable = false)
    private boolean active = true;

    /** Vazba M:N produkt ↔ kategorie (F1). */
    @ManyToMany
    @JoinTable(name = "product_category",
            joinColumns = @JoinColumn(name = "product_id"),
            inverseJoinColumns = @JoinColumn(name = "category_id"))
    private Set<Category> categories = new LinkedHashSet<>();

    protected Product() {
    }

    public Product(String code, String name, String description, BigDecimal purchasePrice,
                   BigDecimal salePrice, int minStock) {
        this.code = code;
        update(code, name, description, purchasePrice, salePrice, minStock);
    }

    public void update(String code, String name, String description, BigDecimal purchasePrice,
                       BigDecimal salePrice, int minStock) {
        this.code = code;
        this.name = name;
        this.description = description;
        this.purchasePrice = purchasePrice;
        this.salePrice = salePrice;
        this.minStock = minStock;
    }

    public void replaceCategories(Set<Category> newCategories) {
        categories.clear();
        categories.addAll(newCategories);
    }

    public void deactivate() { active = false; }
    public void activate() { active = true; }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public BigDecimal getPurchasePrice() { return purchasePrice; }
    public BigDecimal getSalePrice() { return salePrice; }
    public int getMinStock() { return minStock; }
    public boolean isActive() { return active; }
    public Set<Category> getCategories() { return categories; }

    public List<Category> getSortedCategories() {
        Collator czech = Collator.getInstance(Locale.forLanguageTag("cs-CZ"));
        return categories.stream().sorted(Comparator.comparing(Category::getName, czech)).toList();
    }
}
