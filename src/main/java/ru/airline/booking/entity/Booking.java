package ru.airline.booking.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "bookings")
public class Booking {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Passenger passenger;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private FlightSeat flightSeat;
    private String bookingCode;
    private LocalDateTime bookingDatetime;

    protected Booking() {}

    public Booking(Passenger passenger, FlightSeat flightSeat, String bookingCode, LocalDateTime bookingDatetime) {
        this.passenger = passenger;
        this.flightSeat = flightSeat;
        this.bookingCode = bookingCode;
        this.bookingDatetime = bookingDatetime;
    }

    public Integer getId() { return id; }
    public Passenger getPassenger() { return passenger; }
    public FlightSeat getFlightSeat() { return flightSeat; }
    public String getBookingCode() { return bookingCode; }
    public LocalDateTime getBookingDatetime() { return bookingDatetime; }

    public void setPassenger(Passenger passenger) { this.passenger = passenger; }
    public void setFlightSeat(FlightSeat flightSeat) { this.flightSeat = flightSeat; }
}
