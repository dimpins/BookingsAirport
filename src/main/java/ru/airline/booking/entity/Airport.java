package ru.airline.booking.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "airports")
public class Airport {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @org.hibernate.annotations.JdbcTypeCode(java.sql.Types.CHAR)
    @Column(length = 3)
    private String iataCode;
    private String name;
    private String city;

    protected Airport() {}

    public Airport(String iataCode, String name, String city) {
        this.iataCode = iataCode;
        this.name = name;
        this.city = city;
    }

    public Integer getId() { return id; }
    public String getIataCode() { return iataCode; }
    public String getName() { return name; }
    public String getCity() { return city; }

    public void setIataCode(String iataCode) { this.iataCode = iataCode; }
    public void setName(String name) { this.name = name; }
    public void setCity(String city) { this.city = city; }
}
