package cz.jakl.kppro.service;

import cz.jakl.kppro.domain.*;
import cz.jakl.kppro.domain.report.ProductStockSummary;
import cz.jakl.kppro.persistence.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.*;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Produkty a kategorie (F1). Unikátnost kódu produktu a názvu kategorie (bez ohledu na velikost
 * písmen) hlídá DB index; kontrola zde jen dává hezčí hlášku, při souběhu rozhodne DB.
 */
@Service
@Transactional
public class CatalogService {

    private static final int DETAIL_MOVEMENTS = 50;
    private static final int MAX_CATEGORY_NAME = 100;

    /** Unikátní indexy z migrace V2 (bez ohledu na velikost písmen). */
    static final String UX_PRODUCT_CODE = "ux_product_code_ci";
    static final String UX_CATEGORY_NAME = "ux_category_name_ci";

    private final ProductRepository products;
    private final CategoryRepository categories;
    private final WarehouseRepository warehouses;
    private final StockLevelRepository stockLevels;
    private final StockMovementRepository movements;
    private final Clock clock;

    public CatalogService(ProductRepository products, CategoryRepository categories, WarehouseRepository warehouses,
                          StockLevelRepository stockLevels, StockMovementRepository movements, Clock clock) {
        this.products = products;
        this.categories = categories;
        this.warehouses = warehouses;
        this.stockLevels = stockLevels;
        this.movements = movements;
        this.clock = clock;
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

    /** Všechny produkty včetně neaktivních — jejich pohyby musí jít v deníku dohledat (R3). */
    @Transactional(readOnly = true)
    public List<Product> allProducts() {
        return products.findAllByOrderByNameAsc();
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
        Period all = Period.all(clock.getZone());
        PageResult<StockMovement> history = PageResult.of(movements.search(productId, null, null,
                all.from(), all.to(), PageRequest.of(0, DETAIL_MOVEMENTS)));
        return new ProductDetail(product, levels, history.items(), history.hasNext());
    }

    // ------------------------------------------------------------------ produkty — změny

    public Product createProduct(ProductData data) {
        validate(data);
        requireUniqueCode(data.code(), null);
        Product product = guardUnique(UX_PRODUCT_CODE, duplicateCode(data.code()),
                () -> products.save(new Product(data.code().trim(), data.name().trim(), blankToNull(data.description()),
                        data.purchasePrice(), data.salePrice(), data.minStock())));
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
        products.lockForUpdate(productId).orElseThrow(() -> new NotFoundException("Produkt", productId));
        Product product = products.findWithCategories(productId)
                .orElseThrow(() -> new NotFoundException("Produkt", productId));
        requireUniqueCode(data.code(), productId);
        product.update(data.code().trim(), data.name().trim(), blankToNull(data.description()),
                data.purchasePrice(), data.salePrice(), data.minStock());
        product.replaceCategories(loadCategories(data.categoryIds()));
        return guardUnique(UX_PRODUCT_CODE, duplicateCode(data.code()), () -> {
            products.flush();
            return product;
        });
    }

    /** Produkt se nemaže, jen deaktivuje (O12). */
    public void setProductActive(long productId, boolean active) {
        Product product = products.lockForUpdate(productId).orElseThrow(() -> new NotFoundException("Produkt", productId));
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
        String n = requireCategoryName(name);
        requireUniqueCategory(n, null);
        return guardUnique(UX_CATEGORY_NAME, duplicateCategory(n),
                () -> categories.save(new Category(n, blankToNull(description))));
    }

    public void updateCategory(long id, String name, String description) {
        Category category = lockCategory(id);
        String n = requireCategoryName(name);
        requireUniqueCategory(n, id);
        category.update(n, blankToNull(description));
        guardUnique(UX_CATEGORY_NAME, duplicateCategory(n), () -> {
            categories.flush();
            return category;
        });
    }

    /** Smazat lze jen prázdnou kategorii, aby se nezměnily reporty obratu. */
    public void deleteCategory(long id) {
        Category category = lockCategory(id);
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
                    throw new BusinessRuleException(duplicateCode(code));
                });
    }

    private void requireUniqueCategory(String name, Long exceptId) {
        categories.findByNameIgnoreCase(name)
                .filter(c -> !c.getId().equals(exceptId))
                .ifPresent(c -> {
                    throw new BusinessRuleException(duplicateCategory(name));
                });
    }

    private static String duplicateCode(String code) {
        return "Produkt s kódem " + code.trim() + " už existuje.";
    }

    private static String duplicateCategory(String name) {
        return "Kategorie „" + name + "“ už existuje.";
    }

    /**
     * Provede zápis; když ho DB odmítne kvůli danému unikátnímu indexu (souběžné založení stejného
     * kódu), převede chybu na doménovou výjimku. Jiná porušení integrity propustí dál.
     */
    private static <T> T guardUnique(String constraint, String message, Supplier<T> write) {
        try {
            return write.get();
        } catch (DataIntegrityViolationException e) {
            if (String.valueOf(e.getMostSpecificCause().getMessage()).contains(constraint)) {
                throw new BusinessRuleException(message);
            }
            throw e;
        }
    }

    private Category lockCategory(long id) {
        return categories.lockForUpdate(id).orElseThrow(() -> new NotFoundException("Kategorie", id));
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

    private static String requireCategoryName(String name) {
        String n = requireName(name);
        if (n.length() > MAX_CATEGORY_NAME) {
            throw new BusinessRuleException("Název kategorie může mít nejvýše " + MAX_CATEGORY_NAME + " znaků.");
        }
        return n;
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

    /** {@code moreMovements} = detail ukazuje jen poslední pohyby, starší jsou v deníku. */
    public record ProductDetail(Product product, List<StockLevel> levels, List<StockMovement> movements,
                                boolean moreMovements) {

        public int totalOnHand() {
            return levels.stream().mapToInt(StockLevel::getOnHand).sum();
        }

        public int totalAvailable() {
            return levels.stream().mapToInt(StockLevel::getAvailable).sum();
        }
    }
}
