package cz.jakl.kppro.service;

import cz.jakl.kppro.domain.*;
import cz.jakl.kppro.domain.report.ProductStockSummary;
import cz.jakl.kppro.persistence.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Produkty a kategorie (F1). */
@Service
@Transactional
public class CatalogService {

    private final ProductRepository products;
    private final CategoryRepository categories;
    private final WarehouseRepository warehouses;
    private final StockLevelRepository stockLevels;
    private final StockMovementRepository movements;

    public CatalogService(ProductRepository products, CategoryRepository categories, WarehouseRepository warehouses,
                          StockLevelRepository stockLevels, StockMovementRepository movements) {
        this.products = products;
        this.categories = categories;
        this.warehouses = warehouses;
        this.stockLevels = stockLevels;
        this.movements = movements;
    }

    // ------------------------------------------------------------------ produkty — čtení

    @Transactional(readOnly = true)
    public List<ProductRow> searchProducts(Long categoryId, String text, boolean includeInactive) {
        String pattern = text == null || text.isBlank() ? null : "%" + text.trim().toLowerCase(Locale.ROOT) + "%";
        Map<Long, ProductStockSummary> summaries = stockLevels.summarizeActiveProducts().stream()
                .collect(Collectors.toMap(ProductStockSummary::productId, Function.identity()));
        return products.search(categoryId, pattern, includeInactive).stream()
                .map(p -> new ProductRow(p, summaries.get(p.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Product> activeProducts() {
        return products.findAllByActiveTrueOrderByNameAsc();
    }

    /** Detail: stav po skladech (F2) a historie pohybů („kde je ta káča“). */
    @Transactional(readOnly = true)
    public ProductDetail getProductDetail(long productId) {
        Product product = products.findWithCategories(productId)
                .orElseThrow(() -> new NotFoundException("Produkt", productId));
        List<StockLevel> levels = stockLevels.findByProductId(productId);
        List<StockMovement> history = movements.search(productId, null, null, PageRequest.of(0, 200));
        return new ProductDetail(product, levels, history);
    }

    // ------------------------------------------------------------------ produkty — změny

    public Product createProduct(ProductData data) {
        validate(data);
        requireUniqueCode(data.code(), null);
        Product product = products.save(new Product(data.code().trim(), data.name().trim(), blankToNull(data.description()),
                data.purchasePrice(), data.salePrice(), data.minStock()));
        product.replaceCategories(loadCategories(data.categoryIds()));
        // řádek stavu pro každý sklad (I3)
        for (Warehouse w : warehouses.findAll()) {
            stockLevels.save(new StockLevel(product, w));
        }
        return product;
    }

    /** Změna ceníku neovlivní ceny v existujících objednávkách — ty mají snapshot (R2). */
    public Product updateProduct(long productId, ProductData data) {
        validate(data);
        Product product = products.findWithCategories(productId)
                .orElseThrow(() -> new NotFoundException("Produkt", productId));
        requireUniqueCode(data.code(), productId);
        product.update(data.code().trim(), data.name().trim(), blankToNull(data.description()),
                data.purchasePrice(), data.salePrice(), data.minStock());
        product.replaceCategories(loadCategories(data.categoryIds()));
        return product;
    }

    /** Produkt se nemaže, jen deaktivuje (O12). */
    public void setProductActive(long productId, boolean active) {
        Product product = products.findById(productId).orElseThrow(() -> new NotFoundException("Produkt", productId));
        if (active) {
            product.activate();
        } else {
            product.deactivate();
        }
    }

    // ------------------------------------------------------------------ kategorie

    @Transactional(readOnly = true)
    public List<Category> categories() {
        return categories.findAllByOrderByNameAsc();
    }

    @Transactional(readOnly = true)
    public Map<Long, Long> productCountsByCategory() {
        Map<Long, Long> result = new HashMap<>();
        for (Category c : categories.findAll()) {
            result.put(c.getId(), categories.countProducts(c.getId()));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public Category getCategory(long id) {
        return categories.findById(id).orElseThrow(() -> new NotFoundException("Kategorie", id));
    }

    public Category createCategory(String name, String description) {
        String n = requireName(name);
        requireUniqueCategory(n, null);
        return categories.save(new Category(n, blankToNull(description)));
    }

    public void updateCategory(long id, String name, String description) {
        Category category = getCategory(id);
        String n = requireName(name);
        requireUniqueCategory(n, id);
        category.update(n, blankToNull(description));
    }

    /** Smazat lze jen prázdnou kategorii, aby se nezměnily reporty obratu. */
    public void deleteCategory(long id) {
        Category category = getCategory(id);
        if (categories.countProducts(id) > 0) {
            throw new BusinessRuleException("Kategorii „" + category.getName() + "“ nelze smazat, obsahuje produkty.");
        }
        categories.delete(category);
    }

    // ------------------------------------------------------------------ pomocné

    private void validate(ProductData d) {
        if (d.code() == null || d.code().isBlank()) {
            throw new BusinessRuleException("Kód produktu je povinný.");
        }
        requireName(d.name());
        if (d.purchasePrice() == null || d.purchasePrice().signum() < 0
                || d.salePrice() == null || d.salePrice().signum() < 0) {
            throw new BusinessRuleException("Ceny musí být zadané a nezáporné.");
        }
        if (d.minStock() < 0) {
            throw new BusinessRuleException("Minimální zásoba nesmí být záporná.");
        }
    }

    private void requireUniqueCode(String code, Long exceptId) {
        products.findByCodeIgnoreCase(code.trim())
                .filter(p -> !p.getId().equals(exceptId))
                .ifPresent(p -> {
                    throw new BusinessRuleException("Produkt s kódem " + code.trim() + " už existuje.");
                });
    }

    private void requireUniqueCategory(String name, Long exceptId) {
        categories.findByNameIgnoreCase(name)
                .filter(c -> !c.getId().equals(exceptId))
                .ifPresent(c -> {
                    throw new BusinessRuleException("Kategorie „" + name + "“ už existuje.");
                });
    }

    private Set<Category> loadCategories(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Set.of();
        }
        List<Category> found = categories.findAllById(ids);
        if (found.size() != new HashSet<>(ids).size()) {
            throw new BusinessRuleException("Některá z vybraných kategorií neexistuje.");
        }
        return new LinkedHashSet<>(found);
    }

    private static String requireName(String name) {
        if (name == null || name.isBlank()) {
            throw new BusinessRuleException("Název je povinný.");
        }
        return name.trim();
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    // ------------------------------------------------------------------ typy

    public record ProductData(String code, String name, String description, BigDecimal purchasePrice,
                              BigDecimal salePrice, int minStock, Collection<Long> categoryIds) {
    }

    /** Řádek seznamu produktů; {@code stock} je null u neaktivního produktu. */
    public record ProductRow(Product product, ProductStockSummary stock) {
    }

    public record ProductDetail(Product product, List<StockLevel> levels, List<StockMovement> movements) {

        public int totalOnHand() {
            return levels.stream().mapToInt(StockLevel::getOnHand).sum();
        }

        public int totalAvailable() {
            return levels.stream().mapToInt(StockLevel::getAvailable).sum();
        }
    }
}
