package cz.jakl.kppro.service;

import cz.jakl.kppro.domain.BusinessRuleException;
import cz.jakl.kppro.domain.Customer;
import cz.jakl.kppro.domain.NotFoundException;
import cz.jakl.kppro.domain.report.OrderSummary;
import cz.jakl.kppro.persistence.CustomerOrderRepository;
import cz.jakl.kppro.persistence.CustomerRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;

/** Zákazníci. Mazání záměrně neexistuje — jen deaktivace (R4). */
@Service
@Transactional
public class CustomerService {

    private final CustomerRepository customers;
    private final CustomerOrderRepository orders;
    private final Clock clock;

    public CustomerService(CustomerRepository customers, CustomerOrderRepository orders, Clock clock) {
        this.customers = customers;
        this.orders = orders;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<Customer> search(String text, boolean includeInactive) {
        String pattern = text == null || text.isBlank() ? null : "%" + text.trim().toLowerCase(Locale.ROOT) + "%";
        return customers.search(pattern, includeInactive);
    }

    @Transactional(readOnly = true)
    public List<Customer> activeCustomers() {
        return customers.findAllByActiveTrueOrderByNameAsc();
    }

    @Transactional(readOnly = true)
    public Customer get(long id) {
        return customers.findById(id).orElseThrow(() -> new NotFoundException("Zákazník", id));
    }

    @Transactional(readOnly = true)
    public List<OrderSummary> ordersOf(long customerId) {
        return orders.search(null, customerId, null, PageRequest.of(0, 500)).getContent();
    }

    public Customer create(CustomerData data) {
        validate(data);
        return customers.save(new Customer(data.name().trim(), blankToNull(data.email()), blankToNull(data.phone()),
                blankToNull(data.address()), OffsetDateTime.now(clock)));
    }

    public void update(long id, CustomerData data) {
        validate(data);
        lockForUpdate(id).update(data.name().trim(), blankToNull(data.email()), blankToNull(data.phone()),
                blankToNull(data.address()));
    }

    public void setActive(long id, boolean active) {
        Customer customer = lockForUpdate(id);
        if (active) {
            customer.activate();
        } else {
            customer.deactivate();
        }
    }

    private Customer lockForUpdate(long id) {
        return customers.lockForUpdate(id).orElseThrow(() -> new NotFoundException("Zákazník", id));
    }

    private static void validate(CustomerData data) {
        if (data.name() == null || data.name().isBlank()) {
            throw new BusinessRuleException("Jméno zákazníka je povinné.");
        }
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    public record CustomerData(String name, String email, String phone, String address) {
    }
}
