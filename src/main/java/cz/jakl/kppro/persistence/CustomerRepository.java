package cz.jakl.kppro.persistence;

import cz.jakl.kppro.domain.Customer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

/** Záměrně bez mazání — zákazník se jen deaktivuje (R4); v DB to hlídá trigger. */
public interface CustomerRepository extends JpaRepository<Customer, Long> {

    @Query("""
            select c from Customer c
            where (:text is null or lower(c.name) like :text or lower(c.email) like :text)
              and (:includeInactive = true or c.active = true)
            order by c.name
            """)
    List<Customer> search(String text, boolean includeInactive);

    List<Customer> findAllByActiveTrueOrderByNameAsc();
}
