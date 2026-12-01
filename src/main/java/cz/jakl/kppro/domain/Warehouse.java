package cz.jakl.kppro.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "warehouse")
public class Warehouse {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 10)
    private String code;

    @Column(nullable = false, length = 100)
    private String name;

    private String address;

    /** Nižší = preferovaný sklad při výběru pro objednávku (O1, I4). */
    @Column(nullable = false)
    private int priority;

    protected Warehouse() {
    }

    public Warehouse(String code, String name, String address, int priority) {
        this.code = code;
        this.name = name;
        this.address = address;
        this.priority = priority;
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public String getAddress() { return address; }
    public int getPriority() { return priority; }
}
