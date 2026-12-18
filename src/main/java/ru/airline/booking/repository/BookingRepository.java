package ru.airline.booking.repository;

import ru.airline.booking.entity.Booking;
import org.springframework.data.jpa.repository.*;
import java.time.LocalDateTime;
import java.util.*;

public interface BookingRepository extends JpaRepository<Booking, Integer> {
    boolean existsByFlightSeatId(int id);

    @Query("""
            select b from Booking b join fetch b.passenger p join fetch b.flightSeat s
            join fetch s.flight f join fetch f.departureAirport join fetch f.destinationAirport join fetch f.aircraftType
            where b.bookingDatetime >= :start and b.bookingDatetime < :end
            and (locate(upper(:text), b.bookingCode) > 0 or locate(lower(:text), lower(p.fullName)) > 0
                 or locate(upper(:text), f.flightNumber) > 0)
            order by b.bookingDatetime desc, b.id desc
            """)
    List<Booking> search(LocalDateTime start, LocalDateTime end, String text);

    Optional<Booking> findByBookingCodeAndPassengerDocumentTypeAndPassengerDocumentNumber(
            String code, String type, String number);
}
