package ru.airline.booking.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.airline.booking.entity.*;
import ru.airline.booking.repository.*;
import ru.airline.booking.security.Session;
import java.util.*;
import static ru.airline.booking.security.Session.Role.*;
import static ru.airline.booking.service.Rules.*;
import java.time.LocalDate;
import ru.airline.booking.dto.Views.*;

@Service
@Transactional(readOnly = true)
public class FlightService {
    private final FlightRepository flights;
    private final FlightSeatRepository seats;
    private final AircraftTypeRepository types;
    private final AirportRepository airports;
    private final SeatManager manager;
    private final Session session;
    private final Audit audit;

    public FlightService(FlightRepository flights, FlightSeatRepository seats, AircraftTypeRepository types,
                         AirportRepository airports, SeatManager manager, Session session, Audit audit) {
        this.flights = flights;
        this.seats = seats;
        this.types = types;
        this.airports = airports;
        this.manager = manager;
        this.session = session;
        this.audit = audit;
    }

    public record Filter(LocalDate from, LocalDate to, Port origin, Port destination, Plane type, String number) {}

    public List<Trip> schedule(Filter filter) {
        dates(filter.from(), filter.to());
        return flights.schedule(filter.from().atStartOfDay(), filter.to().plusDays(1).atStartOfDay(),
                filter.origin() == null ? null : filter.origin().id(),
                filter.destination() == null ? null : filter.destination().id(),
                filter.type() == null ? null : filter.type().id(),
                filter.number().strip().toUpperCase(Locale.ROOT)).stream().map(Trip::new).toList();
    }

    @Transactional(readOnly = true, isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public List<Load> occupancy(Filter filter) {
        session.staffId();
        var trips = schedule(filter);
        if (trips.isEmpty()) return List.of();
        var totals = new HashMap<Integer, FlightSeatRepository.Counts>();
        for (var counts : seats.counts(trips.stream().map(Trip::id).toList())) {
            totals.put(counts.getFlightId(), counts);
        }
        return trips.stream().map(trip -> {
            var c = totals.get(trip.id());
            return new Load(trip, c.getTotal(), c.getOccupied());
        }).toList();
    }

    public List<Seat> seats(int flight) {
        return seats.listSeats(flight).stream().map(Seat::new).toList();
    }

    @Transactional
    public Trip save(Trip input) {
        session.require(ADMIN);
        String number = text(input.number(), 10, "Номер рейса").toUpperCase(Locale.ROOT);
        check(input.origin() != null && input.destination() != null && input.type() != null,
                "Выберите оба аэропорта и тип самолёта.");
        check(!Objects.equals(input.origin().id(), input.destination().id()), "Аэропорты должны различаться.");
        check(input.departure() != null && input.arrival() != null && input.arrival().isAfter(input.departure()),
                "Прилёт должен быть позже вылета.");

        // Сначала блокируем оба типа по ID, затем рейс и повторно сверяем его тип.
        Integer id = input.id();
        int next = input.type().id();
        int previous = id == null ? next : flights.typeOf(id).orElseThrow(Rules::stale);
        var locked = types.lockTypes(List.of(previous, next));
        var type = locked.stream().filter(t -> t.getId() == next).findFirst().orElseThrow(Rules::stale);
        Flight flight = id == null ? null : lockedFlight(id, previous);
        check(flights.duplicate(number, input.departure()).filter(other -> !other.equals(id)).isEmpty(),
                "Рейс с таким номером и временем вылета уже существует.");
        var origin = airports.findById(input.origin().id()).orElseThrow(Rules::stale);
        var destination = airports.findById(input.destination().id()).orElseThrow(Rules::stale);
        if (flight == null) {
            flight = flights.save(new Flight(number, origin, destination, input.departure(), input.arrival(), type));
            manager.resize(flight.getId(), 0, type.getCapacity());
        } else {
            manager.resize(id, flight.getAircraftType().getCapacity(), type.getCapacity());
            flight.setAircraftType(type);
            flight.setDepartureAirport(origin);
            flight.setDestinationAirport(destination);
            flight.setFlightNumber(number);
            flight.setDepartureDatetime(input.departure());
            flight.setArrivalDatetime(input.arrival());
        }
        audit.log(id == null ? "CREATE" : "UPDATE", "flight", flight.getId());
        return new Trip(flight);
    }

    private Flight lockedFlight(int id, int expectedType) {
        var flight = flights.lockFlights(List.of(id)).stream().findFirst().orElseThrow(Rules::stale);
        if (flight.getAircraftType().getId() != expectedType) throw stale();
        return flight;
    }

    @Transactional
    public void delete(int id) {
        session.require(ADMIN);
        int type = flights.typeOf(id).orElseThrow(Rules::stale);
        types.lockTypes(List.of(type));
        Flight flight = lockedFlight(id, type);
        check(seats.removeFree(id, 0) == flight.getAircraftType().getCapacity(),
                "Нельзя удалить рейс с действующими бронированиями.");
        flights.delete(flight);
        audit.log("DELETE", "flight", id);
    }
}
