package cz.jakl.kppro.domain;

import jakarta.persistence.*;

import java.time.OffsetDateTime;

/** Zákazník se nemaže, jen deaktivuje (R4). */
@Entity
@Table(name = "customer")
public class Customer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String name;

    private String email;
    private String phone;
    private String address;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected Customer() {
    }

    public Customer(String name, String email, String phone, String address, OffsetDateTime createdAt) {
        update(name, email, phone, address);
        this.createdAt = createdAt;
    }

    public void update(String name, String email, String phone, String address) {
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.address = address;
    }

    public void deactivate() { active = false; }
    public void activate() { active = true; }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public String getAddress() { return address; }
    public boolean isActive() { return active; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}
