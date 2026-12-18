package ru.airline.booking.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "aircraft_types")
public class AircraftType {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    private String typeName;
    private int capacity;

    protected AircraftType() {}

    public AircraftType(String typeName, int capacity) {
        this.typeName = typeName;
        this.capacity = capacity;
    }

    public Integer getId() { return id; }
    public String getTypeName() { return typeName; }
    public int getCapacity() { return capacity; }

    public void setTypeName(String typeName) { this.typeName = typeName; }
    public void setCapacity(int capacity) { this.capacity = capacity; }
}
