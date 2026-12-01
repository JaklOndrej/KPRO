package cz.jakl.kppro.persistence;

import cz.jakl.kppro.domain.Category;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    List<Category> findAllByOrderByNameAsc();

    Optional<Category> findByNameIgnoreCase(String name);

    @Query("select count(p) from Product p join p.categories c where c.id = :categoryId")
    long countProducts(Long categoryId);
}
