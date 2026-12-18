package ru.airline.booking.repository;

import ru.airline.booking.entity.Airport;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface AirportRepository extends JpaRepository<Airport, Integer> {
    List<Airport> findAllByOrderByIataCode();
    Optional<Airport> findByIataCode(String code);
}
