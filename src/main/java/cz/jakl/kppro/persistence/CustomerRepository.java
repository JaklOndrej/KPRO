package cz.jakl.kppro.persistence;

import cz.jakl.kppro.domain.Customer;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

/** Záměrně bez mazání — zákazník se jen deaktivuje (R4); v DB to hlídá trigger. */
public interface CustomerRepository extends JpaRepository<Customer, Long> {

    @Query("""
            select c from Customer c
            where (:text is null or lower(c.name) like :text escape '\\' or lower(c.email) like :text escape '\\')
              and (:includeInactive = true or c.active = true)
            order by c.name
            """)
    List<Customer> search(String text, boolean includeInactive);

    List<Customer> findAllByActiveTrueOrderByNameAsc();

    /** Zamkne zákazníka pro změnu ({@code FOR UPDATE}) — úprava, (de)aktivace. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Customer c where c.id = :id")
    Optional<Customer> lockForUpdate(Long id);

    /** Sdílený zámek ({@code FOR SHARE}): zákazníka nejde deaktivovat, dokud se mu zakládá objednávka. */
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select c from Customer c where c.id = :id")
    Optional<Customer> lockForShare(Long id);
}
