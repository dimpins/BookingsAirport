package ru.airline.booking.repository;

import ru.airline.booking.entity.Flight;
import org.springframework.data.jpa.repository.*;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.*;

public interface FlightRepository extends JpaRepository<Flight, Integer> {
    boolean existsByDepartureAirportIdOrDestinationAirportId(int origin, int destination);
    boolean existsByAircraftTypeId(int type);

    @Query("select f.id from Flight f where f.flightNumber = :number and f.departureDatetime = :time")
    Optional<Integer> duplicate(String number, LocalDateTime time);

    @Query("select f.aircraftType.id from Flight f where f.id = :id")
    Optional<Integer> typeOf(int id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from Flight f where f.aircraftType.id = :type order by f.id")
    List<Flight> lockByType(int type);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from Flight f where f.id in :ids order by f.id")
    List<Flight> lockFlights(Collection<Integer> ids);

    @Query("""
            select f from Flight f join fetch f.departureAirport a
            join fetch f.destinationAirport b join fetch f.aircraftType t
            where f.departureDatetime >= :start and f.departureDatetime < :end
            and (:origin is null or a.id = :origin) and (:destination is null or b.id = :destination)
            and (:type is null or t.id = :type) and locate(:number, f.flightNumber) > 0
            order by f.departureDatetime, f.flightNumber
            """)
    List<Flight> schedule(LocalDateTime start, LocalDateTime end, Integer origin,
                          Integer destination, Integer type, String number);
}
