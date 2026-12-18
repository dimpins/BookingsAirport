package ru.airline.booking.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.airline.booking.entity.*;
import ru.airline.booking.repository.*;
import ru.airline.booking.security.Session;
import java.util.*;
import static ru.airline.booking.security.Session.Role.*;
import static ru.airline.booking.service.Rules.*;
import ru.airline.booking.dto.Views.*;

@Service
@Transactional(readOnly = true)
public class CatalogService {
    private final AirportRepository airports;
    private final AircraftTypeRepository types;
    private final FlightRepository flights;
    private final SeatManager seats;
    private final Session session;
    private final Audit audit;

    public CatalogService(AirportRepository airports, AircraftTypeRepository types, FlightRepository flights,
                          SeatManager seats, Session session, Audit audit) {
        this.airports = airports;
        this.types = types;
        this.flights = flights;
        this.seats = seats;
        this.session = session;
        this.audit = audit;
    }

    public List<Port> airports(String query) {
        String q = query.strip().toLowerCase(Locale.ROOT);
        return airports.findAllByOrderByIataCode().stream().map(Port::new)
                .filter(p -> (p.code() + " " + p.name() + " " + p.city()).toLowerCase(Locale.ROOT).contains(q))
                .toList();
    }

    public List<Plane> planes() {
        return types.findAllByOrderByTypeName().stream().map(Plane::new).toList();
    }

    @Transactional
    public Port save(Port input) {
        session.require(ADMIN);
        String code = text(input.code(), 3, "IATA").toUpperCase(Locale.ROOT);
        check(code.matches("[A-Z]{3}"), "Код IATA должен состоять из трёх латинских букв.");
        String name = text(input.name(), 150, "Название");
        String city = text(input.city(), 100, "Город");
        check(airports.findByIataCode(code).map(Airport::getId).filter(id -> !id.equals(input.id())).isEmpty(),
                "Этот код аэропорта уже используется.");
        Airport airport;
        if (input.id() == null) {
            airport = airports.save(new Airport(code, name, city));
        } else {
            airport = airports.findById(input.id()).orElseThrow(Rules::stale);
            airport.setIataCode(code);
            airport.setName(name);
            airport.setCity(city);
        }
        audit.log(input.id() == null ? "CREATE" : "UPDATE", "airport", airport.getId());
        return new Port(airport);
    }

    @Transactional
    public void deleteAirport(int id) {
        session.require(ADMIN);
        check(!flights.existsByDepartureAirportIdOrDestinationAirportId(id, id), "Аэропорт используется в расписании.");
        airports.delete(airports.findById(id).orElseThrow(Rules::stale));
        audit.log("DELETE", "airport", id);
    }

    @Transactional
    public Plane save(Plane input) {
        session.require(ADMIN);
        String name = text(input.name(), 80, "Тип самолёта");
        int capacity = input.capacity();
        check(capacity > 0 && capacity <= 65535, "Вместимость должна быть от 1 до 65535.");
        AircraftType type = input.id() == null ? null : locked(input.id());
        check(types.findByTypeName(name).map(AircraftType::getId).filter(id -> !id.equals(input.id())).isEmpty(),
                "Тип с таким названием уже существует.");
        if (type == null) {
            type = types.save(new AircraftType(name, capacity));
        } else {
            if (capacity != type.getCapacity()) {
                for (Flight f : flights.lockByType(type.getId())) {
                    seats.resize(f.getId(), type.getCapacity(), capacity);
                }
            }
            type.setTypeName(name);
            type.setCapacity(capacity);
        }
        audit.log(input.id() == null ? "CREATE" : "UPDATE", "aircraft_type", type.getId());
        return new Plane(type);
    }

    private AircraftType locked(int id) {
        return types.lockTypes(List.of(id)).stream().findFirst().orElseThrow(Rules::stale);
    }

    @Transactional
    public void deletePlane(int id) {
        session.require(ADMIN);
        var type = locked(id);
        check(!flights.existsByAircraftTypeId(id), "Тип самолёта используется в расписании.");
        types.delete(type);
        audit.log("DELETE", "aircraft_type", id);
    }
}
