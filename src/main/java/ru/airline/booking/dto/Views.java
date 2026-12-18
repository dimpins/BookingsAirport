package ru.airline.booking.dto;

import ru.airline.booking.entity.*;
import java.time.LocalDateTime;

public final class Views {
    private Views() {}

    public record Port(Integer id, String code, String name, String city) {
        public Port(Airport a) {
            this(a.getId(), a.getIataCode(), a.getName(), a.getCity());
        }

        public String toString() { return code + " • " + city; }
    }

    public record Plane(Integer id, String name, int capacity) {
        public Plane(AircraftType t) {
            this(t.getId(), t.getTypeName(), t.getCapacity());
        }

        public String toString() { return name + " (" + capacity + ")"; }
    }

    public record Trip(Integer id, String number, Port origin, Port destination,
                       LocalDateTime departure, LocalDateTime arrival, Plane type) {
        public Trip(Flight f) {
            this(f.getId(), f.getFlightNumber(), new Port(f.getDepartureAirport()),
                    new Port(f.getDestinationAirport()), f.getDepartureDatetime(),
                    f.getArrivalDatetime(), new Plane(f.getAircraftType()));
        }
    }

    public record Seat(int id, int flight, int number, boolean free) {
        public Seat(FlightSeat s) {
            this(s.getId(), s.getFlight().getId(), Integer.parseInt(s.getSeatNumber()), s.getStatus().equals("free"));
        }
    }

    public record Person(Integer id, String name, String type, String number) {}

    public record Ticket(int id, String code, LocalDateTime created, Trip trip, Seat seat, Person passenger) {}

    public record Load(Trip trip, long total, long occupied) {
        public long free() { return total - occupied; }
        public double percent() { return 100.0 * occupied / total; }
    }
}
