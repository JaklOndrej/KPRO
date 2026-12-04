package cz.jakl.kppro.persistence;

import cz.jakl.kppro.domain.Category;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    List<Category> findAllByOrderByNameAsc();

    Optional<Category> findByNameIgnoreCase(String name);

    @Query("select count(p) from Product p join p.categories c where c.id = :categoryId")
    long countProducts(Long categoryId);

    /**
     * Zamkne kategorii ({@code FOR UPDATE}). Přiřazení produktu do kategorie bere na její řádek
     * zámek cizího klíče, takže po zamčení se počet produktů v kategorii nemůže změnit.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Category c where c.id = :id")
    Optional<Category> lockForUpdate(Long id);
}
