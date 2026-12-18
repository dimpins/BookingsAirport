package ru.airline.booking.repository;

import ru.airline.booking.entity.Passenger;
import org.springframework.data.jpa.repository.*;
import java.util.*;

public interface PassengerRepository extends JpaRepository<Passenger, Integer> {
    Optional<Passenger> findByDocumentTypeAndDocumentNumber(String type, String number);

    @Query("""
            select p from Passenger p where locate(lower(:text), lower(p.fullName)) > 0
            or (:documents = true and locate(lower(:text), lower(p.documentNumber)) > 0)
            order by p.fullName, p.id
            """)
    List<Passenger> search(String text, boolean documents, org.springframework.data.domain.Pageable page);
}
