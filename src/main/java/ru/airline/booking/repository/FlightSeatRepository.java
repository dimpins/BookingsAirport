package ru.airline.booking.repository;

import ru.airline.booking.entity.FlightSeat;
import org.springframework.data.jpa.repository.*;
import java.util.*;

public interface FlightSeatRepository extends JpaRepository<FlightSeat, Integer> {
    @Query("select s from FlightSeat s where s.flight.id = :flight order by cast(s.seatNumber as integer)")
    List<FlightSeat> listSeats(int flight);

    @Modifying
    @Query(value = """
            insert into flight_seats(flight_id, seat_number, status)
            select :flight, cast(n as varchar), 'free' from generate_series(:first, :last) as n
            """, nativeQuery = true)
    void addRange(int flight, int first, int last);

    @Modifying
    @Query("delete from FlightSeat s where s.flight.id = :flight and cast(s.seatNumber as integer) > :capacity and s.status = 'free'")
    int removeFree(int flight, int capacity);

    @Query("""
            select s.flight.id as flightId, count(s) as total,
                   sum(case when s.status = 'booked' then 1 else 0 end) as occupied
            from FlightSeat s where s.flight.id in :ids group by s.flight.id
            """)
    List<Counts> counts(Collection<Integer> ids);

    interface Counts {
        int getFlightId();
        long getTotal();
        long getOccupied();
    }
}
