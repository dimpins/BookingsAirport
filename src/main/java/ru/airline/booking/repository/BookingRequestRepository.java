package ru.airline.booking.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import ru.airline.booking.entity.BookingRequest;
import java.util.List;
import java.util.Optional;

public interface BookingRequestRepository extends JpaRepository<BookingRequest, Integer> {
    @Query("""
            select r from BookingRequest r join fetch r.flightSeat s join fetch s.flight f
            join fetch f.departureAirport join fetch f.destinationAirport join fetch f.aircraftType
            where r.status = 'pending' order by r.createdAt, r.id
            """)
    List<BookingRequest> pending();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from BookingRequest r where r.id = :id")
    Optional<BookingRequest> lockRequest(int id);

    @Query("""
            select r from BookingRequest r left join fetch r.booking b left join fetch b.passenger
            where r.requestCode = :code and r.documentType = :type and r.documentNumber = :number
            """)
    Optional<BookingRequest> findOwn(String code, String type, String number);

    @Modifying(flushAutomatically = true)
    @Query("""
            update BookingRequest r set r.status = 'unavailable'
            where r.flightSeat.id = :seat and r.status = 'pending'
            """)
    void closePending(int seat);
}
