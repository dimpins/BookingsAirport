package ru.airline.booking.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.airline.booking.dto.Views.*;
import ru.airline.booking.entity.*;
import ru.airline.booking.repository.*;
import ru.airline.booking.security.Session;
import java.time.LocalDateTime;
import java.util.*;

import static ru.airline.booking.security.Session.Role.*;
import static ru.airline.booking.service.Rules.*;

@Service
@Transactional(readOnly = true)
public class RequestService {
    public record Row(int id, String code, LocalDateTime created, Trip trip, Seat seat, Person person) {}
    public record Progress(boolean pending, String message, String bookingCode) {}

    private final BookingRequestRepository requests;
    private final FlightRepository flights;
    private final BookingService bookings;
    private final Session session;
    private final Audit audit;

    public RequestService(BookingRequestRepository requests, FlightRepository flights, BookingService bookings,
                          Session session, Audit audit) {
        this.requests = requests;
        this.flights = flights;
        this.bookings = bookings;
        this.session = session;
        this.audit = audit;
    }

    @Transactional
    public String submit(Trip trip, int seatId, Person input) {
        session.require(PUBLIC);
        var person = PassengerService.validate(input);
        lockTrip(trip);
        var seat = bookings.available(trip.id(), seatId);
        String code = "R-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase(Locale.ROOT);
        requests.save(new BookingRequest(code, seat, person.name(), person.type(), person.number(), now()));
        return code;
    }

    public Progress own(String code, String type, String number) {
        session.require(PUBLIC);
        var request = requests.findOwn(text(code, 20, "Код заявки").toUpperCase(Locale.ROOT),
                text(type, 30, "Тип документа"), text(number, 30, "Номер документа"))
                .orElseThrow(() -> new IllegalArgumentException("Заявка с такими данными не найдена."));
        return switch (request.getStatus()) {
            case "approved" -> result(request);
            case "rejected" -> new Progress(false, "Оператор отклонил заявку. Проверьте данные документа.", null);
            case "pending" -> request.getFlightSeat() == null ? unavailable()
                    : new Progress(true, "Ожидается проверка документа оператором. Место пока свободно.", null);
            default -> unavailable();
        };
    }

    private Progress unavailable() {
        return new Progress(false, "Место больше недоступно. Выберите другое место и подайте новую заявку.", null);
    }

    private Progress result(BookingRequest request) {
        var booking = request.getBooking();
        // После отмены или смены пассажира прежний документ не открывает чужую бронь.
        if (booking == null || !request.getDocumentType().equals(booking.getPassenger().getDocumentType())
                || !request.getDocumentNumber().equals(booking.getPassenger().getDocumentNumber())) {
            return new Progress(false, "Бронь по этой заявке больше не доступна. Обратитесь к оператору.", null);
        }
        return new Progress(false, "Бронирование подтверждено.", booking.getBookingCode());
    }

    public List<Row> pending() {
        session.require(OPERATOR);
        return requests.pending().stream().map(r -> {
            FlightSeat seat = r.getFlightSeat();
            var masked = new Person(null, r.getFullName(), r.getDocumentType(), PassengerService.mask(r.getDocumentNumber()));
            return new Row(r.getId(), r.getRequestCode(), r.getCreatedAt(), new Trip(seat.getFlight()), new Seat(seat), masked);
        }).toList();
    }

    public Person details(int id) {
        session.require(OPERATOR);
        var r = requests.findById(id).orElseThrow(Rules::stale);
        ensurePending(r);
        return person(r);
    }

    @Transactional
    public Ticket approve(Row selected, boolean checked) {
        session.require(OPERATOR);
        check(checked, "Подтвердите проверку документа.");
        // Сначала рейс, затем заявка. Два оператора не смогут принять одно решение дважды.
        lockTrip(selected.trip());
        var r = requests.lockRequest(selected.id()).orElseThrow(Rules::stale);
        ensurePending(r);
        if (r.getFlightSeat().getId() != selected.seat().id()) throw stale();
        var ticket = bookings.createLocked(selected.trip().id(), selected.seat().id(), person(r), checked, r);
        audit.log("APPROVE", "booking_request", r.getId());
        return ticket;
    }

    @Transactional
    public void reject(int id) {
        session.require(OPERATOR);
        var r = requests.lockRequest(id).orElseThrow(Rules::stale);
        ensurePending(r);
        r.reject();
        audit.log("REJECT", "booking_request", id);
    }

    private void lockTrip(Trip trip) {
        var current = flights.lockFlights(List.of(trip.id())).stream().findFirst().orElseThrow(Rules::stale);
        if (!new Trip(current).equals(trip)) throw stale();
    }

    private Person person(BookingRequest r) {
        return new Person(null, r.getFullName(), r.getDocumentType(), r.getDocumentNumber());
    }

    private void ensurePending(BookingRequest r) {
        check("pending".equals(r.getStatus()) && r.getFlightSeat() != null,
                "Заявка уже обработана или место недоступно. Обновите список.");
    }
}
