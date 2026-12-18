package ru.airline.booking.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "flights")
public class Flight {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    private String flightNumber;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Airport departureAirport;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Airport destinationAirport;
    private LocalDateTime departureDatetime;
    private LocalDateTime arrivalDatetime;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private AircraftType aircraftType;

    protected Flight() {}

    public Flight(String flightNumber, Airport departureAirport, Airport destinationAirport, LocalDateTime departureDatetime, LocalDateTime arrivalDatetime, AircraftType aircraftType) {
        this.flightNumber = flightNumber;
        this.departureAirport = departureAirport;
        this.destinationAirport = destinationAirport;
        this.departureDatetime = departureDatetime;
        this.arrivalDatetime = arrivalDatetime;
        this.aircraftType = aircraftType;
    }

    public Integer getId() { return id; }
    public String getFlightNumber() { return flightNumber; }
    public Airport getDepartureAirport() { return departureAirport; }
    public Airport getDestinationAirport() { return destinationAirport; }
    public LocalDateTime getDepartureDatetime() { return departureDatetime; }
    public LocalDateTime getArrivalDatetime() { return arrivalDatetime; }
    public AircraftType getAircraftType() { return aircraftType; }

    public void setFlightNumber(String flightNumber) { this.flightNumber = flightNumber; }
    public void setDepartureAirport(Airport departureAirport) { this.departureAirport = departureAirport; }
    public void setDestinationAirport(Airport destinationAirport) { this.destinationAirport = destinationAirport; }
    public void setDepartureDatetime(LocalDateTime departureDatetime) { this.departureDatetime = departureDatetime; }
    public void setArrivalDatetime(LocalDateTime arrivalDatetime) { this.arrivalDatetime = arrivalDatetime; }
    public void setAircraftType(AircraftType aircraftType) { this.aircraftType = aircraftType; }
}
