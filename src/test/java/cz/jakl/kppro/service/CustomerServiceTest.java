package cz.jakl.kppro.service;

import cz.jakl.kppro.domain.BusinessRuleException;
import cz.jakl.kppro.domain.Customer;
import cz.jakl.kppro.domain.NotFoundException;
import cz.jakl.kppro.persistence.CustomerOrderRepository;
import cz.jakl.kppro.persistence.CustomerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.Optional;

import static cz.jakl.kppro.service.Fixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CustomerServiceTest {

    @Mock CustomerRepository customers;
    @Mock CustomerOrderRepository orders;

    CustomerService service;

    @BeforeEach
    void setUp() {
        service = new CustomerService(customers, orders, CLOCK);
    }

    @Test
    void createTrimsInputAndStoresBlankAsNull() {
        when(customers.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Customer c = service.create(new CustomerService.CustomerData("  Jana Testovací ", " ", "", " Ukázková 1 "));

        assertThat(c.getName()).isEqualTo("Jana Testovací");
        assertThat(c.getEmail()).isNull();
        assertThat(c.getPhone()).isNull();
        assertThat(c.getAddress()).isEqualTo("Ukázková 1");
        assertThat(c.getCreatedAt()).isEqualTo(OffsetDateTime.now(CLOCK));
        assertThat(c.isActive()).isTrue();
    }

    @Test
    void nameIsRequired() {
        assertThatThrownBy(() -> service.create(new CustomerService.CustomerData(" ", null, null, null)))
                .isInstanceOf(BusinessRuleException.class);
        verifyNoInteractions(customers);
    }

    @Test
    void deactivationLocksRowAndDoesNotDelete() {
        Customer c = customer(100, true);
        when(customers.lockForUpdate(100L)).thenReturn(Optional.of(c));

        service.setActive(100, false);

        assertThat(c.isActive()).isFalse();
        verify(customers, never()).delete(any());   // R4
    }

    @Test
    void updateOfUnknownCustomerIsNotFound() {
        when(customers.lockForUpdate(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(7, new CustomerService.CustomerData("X", null, null, null)))
                .isInstanceOf(NotFoundException.class);
    }
}
