package cz.jakl.kppro.web;

import cz.jakl.kppro.domain.Customer;
import cz.jakl.kppro.service.CustomerService;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class CustomerForm {

    @NotBlank(message = "Jméno je povinné")
    @Size(max = 200)
    private String name;

    @Email(message = "Neplatný e-mail")
    @Size(max = 200)
    private String email;

    @Size(max = 50)
    private String phone;

    @Size(max = 255)
    private String address;

    public static CustomerForm of(Customer c) {
        CustomerForm f = new CustomerForm();
        f.name = c.getName();
        f.email = c.getEmail();
        f.phone = c.getPhone();
        f.address = c.getAddress();
        return f;
    }

    public CustomerService.CustomerData toData() {
        return new CustomerService.CustomerData(name, email, phone, address);
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
}
