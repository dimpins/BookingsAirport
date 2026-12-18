package ru.airline.booking.service;

import org.springframework.stereotype.Component;
import ru.airline.booking.repository.FlightSeatRepository;
import static ru.airline.booking.service.Rules.check;

@Component
class SeatManager {
    private final FlightSeatRepository seats;

    SeatManager(FlightSeatRepository seats) {
        this.seats = seats;
    }

    // Вызывается после блокировки рейса. Неполное удаление откатывает всю транзакцию.
    void resize(int flight, int before, int after) {
        if (after > before) {
            seats.addRange(flight, before + 1, after);
        } else if (after < before) {
            int removed = seats.removeFree(flight, after);
            check(removed == before - after, "За пределами новой вместимости есть занятые места. Изменения отменены.");
        }
    }
}
