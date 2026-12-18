package ru.airline.booking.repository;

import ru.airline.booking.entity.AuditEntry;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditEntryRepository extends JpaRepository<AuditEntry, Integer> {

}
