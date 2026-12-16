package cz.jakl.kppro.persistence;

import cz.jakl.kppro.domain.Product;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    Optional<Product> findByCodeIgnoreCase(String code);

    List<Product> findAllByActiveTrueOrderByNameAsc();

    List<Product> findAllByOrderByNameAsc();

    /** Seznam s filtrem podle kategorie a textu (kód / název); null = bez omezení. */
    @Query("""
            select distinct p from Product p
            left join fetch p.categories
            where (:categoryId is null or exists (
                       select 1 from Product p2 join p2.categories c2 where p2 = p and c2.id = :categoryId))
              and (:text is null or lower(p.code) like :text escape '\\' or lower(p.name) like :text escape '\\')
              and (:includeInactive = true or p.active = true)
            order by p.name
            """)
    List<Product> search(Long categoryId, String text, boolean includeInactive);

    @Query("select p from Product p left join fetch p.categories where p.id = :id")
    Optional<Product> findWithCategories(Long id);

    /** Zamkne produkt pro změnu ({@code FOR UPDATE}) — úprava, (de)aktivace. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id = :id")
    Optional<Product> lockForUpdate(Long id);

    /**
     * Sdílený zámek ({@code FOR SHARE}): produkt se nesmí změnit (např. deaktivovat), dokud transakce,
     * která na jeho stavu závisí (přidání do objednávky, příjem), neskončí.
     */
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select p from Product p where p.id = :id")
    Optional<Product> lockForShare(Long id);
}
