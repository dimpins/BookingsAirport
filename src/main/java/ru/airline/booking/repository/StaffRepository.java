package ru.airline.booking.repository;

import ru.airline.booking.entity.Staff;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface StaffRepository extends JpaRepository<Staff, Integer> {
    Optional<Staff> findByUsername(String username);
}
