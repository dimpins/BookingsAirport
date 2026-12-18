package ru.airline.booking.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "flight_seats")
public class FlightSeat {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Flight flight;
    private String seatNumber;
    private String status;

    protected FlightSeat() {}

    public FlightSeat(Flight flight, String seatNumber, String status) {
        this.flight = flight;
        this.seatNumber = seatNumber;
        this.status = status;
    }

    public Integer getId() { return id; }
    public Flight getFlight() { return flight; }
    public String getSeatNumber() { return seatNumber; }
    public String getStatus() { return status; }

    public void setStatus(String status) { this.status = status; }
}
