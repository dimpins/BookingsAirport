package ru.airline.booking.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "booking_requests")
public class BookingRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    private String requestCode;
    @ManyToOne(fetch = FetchType.LAZY)
    private FlightSeat flightSeat;
    private String fullName;
    private String documentType;
    private String documentNumber;
    private LocalDateTime createdAt;
    private String status = "pending";
    @OneToOne(fetch = FetchType.LAZY)
    private Booking booking;

    protected BookingRequest() {}

    public BookingRequest(String code, FlightSeat seat, String name, String type, String number, LocalDateTime created) {
        requestCode = code;
        flightSeat = seat;
        fullName = name;
        documentType = type;
        documentNumber = number;
        createdAt = created;
    }

    public Integer getId() { return id; }
    public String getRequestCode() { return requestCode; }
    public FlightSeat getFlightSeat() { return flightSeat; }
    public String getFullName() { return fullName; }
    public String getDocumentType() { return documentType; }
    public String getDocumentNumber() { return documentNumber; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public String getStatus() { return status; }
    public Booking getBooking() { return booking; }

    public void approve(Booking booking) {
        this.booking = booking;
        status = "approved";
    }

    public void reject() {
        status = "rejected";
    }
}
