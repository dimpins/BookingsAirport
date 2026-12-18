package ru.airline.booking.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "passengers")
public class Passenger {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    private String fullName;
    private String documentType;
    private String documentNumber;

    protected Passenger() {}

    public Passenger(String fullName, String documentType, String documentNumber) {
        this.fullName = fullName;
        this.documentType = documentType;
        this.documentNumber = documentNumber;
    }

    public Integer getId() { return id; }
    public String getFullName() { return fullName; }
    public String getDocumentType() { return documentType; }
    public String getDocumentNumber() { return documentNumber; }

    public void setFullName(String fullName) { this.fullName = fullName; }
    public void setDocumentType(String documentType) { this.documentType = documentType; }
    public void setDocumentNumber(String documentNumber) { this.documentNumber = documentNumber; }
}
