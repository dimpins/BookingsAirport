package ru.airline.booking.repository;

import ru.airline.booking.entity.AircraftType;
import org.springframework.data.jpa.repository.*;
import jakarta.persistence.LockModeType;
import java.util.*;

public interface AircraftTypeRepository extends JpaRepository<AircraftType, Integer> {
    List<AircraftType> findAllByOrderByTypeName();
    Optional<AircraftType> findByTypeName(String name);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from AircraftType t where t.id in :ids order by t.id")
    List<AircraftType> lockTypes(Collection<Integer> ids);
}
