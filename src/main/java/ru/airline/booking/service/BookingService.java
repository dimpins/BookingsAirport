package ru.airline.booking.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.airline.booking.entity.*;
import ru.airline.booking.repository.*;
import ru.airline.booking.security.Session;
import java.util.*;
import static ru.airline.booking.security.Session.Role.*;
import static ru.airline.booking.service.Rules.*;
import java.time.LocalDate;
import ru.airline.booking.dto.Views.*;

@Service
@Transactional(readOnly = true)
public class BookingService {
    private final FlightRepository flights;
    private final FlightSeatRepository seats;
    private final BookingRepository bookings;
    private final BookingRequestRepository requests;
    private final PassengerService passengers;
    private final Session session;
    private final Audit audit;

    public BookingService(FlightRepository flights, FlightSeatRepository seats, BookingRepository bookings,
                          PassengerService passengers, Session session, Audit audit, BookingRequestRepository requests) {
        this.requests = requests;
        this.flights = flights;
        this.seats = seats;
        this.bookings = bookings;
        this.passengers = passengers;
        this.session = session;
        this.audit = audit;
    }

    private Ticket ticket(Booking b) {
        var seat = b.getFlightSeat();
        return new Ticket(b.getId(), b.getBookingCode(), b.getBookingDatetime(), new Trip(seat.getFlight()),
                new Seat(seat), passengers.masked(b.getPassenger()));
    }

    public Ticket own(String code, String type, String number) {
        session.require(PUBLIC);
        var match = bookings.findByBookingCodeAndPassengerDocumentTypeAndPassengerDocumentNumber(
                text(code, 20, "Код").toUpperCase(Locale.ROOT), text(type, 30, "Тип документа"),
                text(number, 30, "Номер документа"));
        return ticket(match.orElseThrow(() -> new IllegalArgumentException("Бронь с такими данными не найдена.")));
    }

    public List<Ticket> search(LocalDate from, LocalDate to, String query) {
        session.require(OPERATOR);
        return list(from, to, query);
    }

    public List<Ticket> report(LocalDate from, LocalDate to) {
        session.staffId();
        return list(from, to, "");
    }

    private List<Ticket> list(LocalDate from, LocalDate to, String query) {
        dates(from, to);
        return bookings.search(from.atStartOfDay(), to.plusDays(1).atStartOfDay(), query.strip())
                .stream().map(this::ticket).toList();
    }

    @Transactional
    public Ticket create(int flight, int seat, Person person, boolean checked) {
        session.require(OPERATOR);
        lock(flight, flight);
        return createLocked(flight, seat, person, checked, null);
    }

    // Обе точки входа уже держат блокировку рейса в одной транзакции.
    Ticket createLocked(int flight, int seat, Person person, boolean checked, BookingRequest request) {
        session.require(OPERATOR);
        FlightSeat target = available(flight, seat);
        Passenger passenger = passengers.resolve(person, checked);
        String code = UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase(Locale.ROOT);
        target.setStatus("booked");
        Booking b = bookings.save(new Booking(passenger, target, code, now()));
        // Перед массовым обновлением сохраняем решение по принятой заявке.
        if (request != null) request.approve(b);
        requests.closePending(seat);
        audit.log("CREATE", "booking", b.getId());
        return ticket(b);
    }

    @Transactional
    public Ticket change(Ticket original, int flight, int seat, Person replacement, boolean checked) {
        session.require(OPERATOR);
        lock(original.trip().id(), flight);
        Booking b = current(original);
        var old = b.getFlightSeat();
        if (seat != old.getId() || flight != old.getFlight().getId()) {
            FlightSeat target = available(flight, seat);
            old.setStatus("free");
            target.setStatus("booked");
            b.setFlightSeat(target);
            requests.closePending(seat);
        }
        if (replacement != null) b.setPassenger(passengers.resolve(replacement, checked));
        audit.log("UPDATE", "booking", b.getId());
        return ticket(b);
    }

    @Transactional
    public void cancel(Ticket original) {
        session.require(OPERATOR);
        int flight = original.trip().id();
        lock(flight, flight);
        Booking b = current(original);
        b.getFlightSeat().setStatus("free");
        bookings.delete(b);
        audit.log("CANCEL", "booking", b.getId());
    }

    // SELECT FOR UPDATE сортирует ID. До блокировки не загружаем бронь в контекст Hibernate.
    private void lock(int source, int destination) {
        int count = flights.lockFlights(List.of(source, destination)).size();
        if (count != (source == destination ? 1 : 2)) throw stale();
    }

    private Booking current(Ticket original) {
        Booking b = bookings.findById(original.id()).orElseThrow(Rules::stale);
        FlightSeat seat = b.getFlightSeat();
        if (!b.getBookingCode().equals(original.code()) || seat.getId() != original.seat().id()
                || !seat.getFlight().getId().equals(original.trip().id()) || !"booked".equals(seat.getStatus())
                || !b.getPassenger().getId().equals(original.passenger().id())) throw stale();
        return b;
    }

    FlightSeat available(int flight, int seat) {
        var target = seats.findById(seat).orElseThrow(Rules::stale);
        check(target.getFlight().getId() == flight, "Место не относится к выбранному рейсу.");
        check("free".equals(target.getStatus()) && !bookings.existsByFlightSeatId(seat),
                "Место уже занято. Обновите список мест.");
        return target;
    }
}
