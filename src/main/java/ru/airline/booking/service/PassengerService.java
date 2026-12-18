package ru.airline.booking.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.airline.booking.entity.*;
import ru.airline.booking.repository.*;
import ru.airline.booking.security.Session;
import java.util.*;
import static ru.airline.booking.security.Session.Role.*;
import static ru.airline.booking.service.Rules.*;
import org.springframework.data.domain.PageRequest;
import ru.airline.booking.dto.Views.Person;

@Service
@Transactional(readOnly = true)
public class PassengerService {
    private final PassengerRepository passengers;
    private final Session session;
    private final Audit audit;

    public PassengerService(PassengerRepository passengers, Session session, Audit audit) {
        this.passengers = passengers;
        this.session = session;
        this.audit = audit;
    }

    public List<Person> search(String query) {
        session.staffId();
        return passengers.search(query.strip(), session.role() == OPERATOR, PageRequest.of(0, 200))
                .stream().map(this::masked).toList();
    }

    Person masked(Passenger p) {
        String number = p.getDocumentNumber();
        String name = p.getFullName();
        if (session.role() == ADMIN) name = name.split(" ")[0] + " ***";
        return new Person(p.getId(), name, p.getDocumentType(), mask(number));
    }

    static String mask(String number) {
        return "****" + (number.length() > 4 ? number.substring(number.length() - 2) : "");
    }

    public Person details(int id) {
        session.require(OPERATOR);
        var p = passengers.findById(id).orElseThrow(Rules::stale);
        return new Person(id, p.getFullName(), p.getDocumentType(), p.getDocumentNumber());
    }

    static Person validate(Person p) {
        check(p != null, "Укажите пассажира.");
        return new Person(p.id(), text(p.name(), 150, "ФИО"), text(p.type(), 30, "Тип документа"),
                text(p.number(), 30, "Номер документа"));
    }

    // Вызывается внутри транзакции бронирования.
    Passenger resolve(Person input, boolean checked) {
        session.require(OPERATOR);
        check(checked, "Подтвердите проверку документа.");
        var data = validate(input);
        var existing = passengers.findByDocumentTypeAndDocumentNumber(data.type(), data.number());
        if (existing.isPresent()) {
            Passenger p = existing.get();
            if (data.id() != null && !data.id().equals(p.getId())) throw stale();
            check(p.getFullName().equals(data.name()),
                    "ФИО для этого документа отличается. Проверьте и исправьте запись в разделе «Пассажиры».");
            return p;
        }
        if (data.id() != null) throw stale();
        var p = passengers.save(new Passenger(data.name(), data.type(), data.number()));
        audit.log("CREATE", "passenger", p.getId());
        return p;
    }

    @Transactional
    public void correct(Person input, boolean checked) {
        session.require(OPERATOR);
        check(checked, "Подтвердите проверку документа.");
        Person data = validate(input);
        check(data.id() != null, "Выберите пассажира.");
        Passenger p = passengers.findById(data.id()).orElseThrow(Rules::stale);
        check(passengers.findByDocumentTypeAndDocumentNumber(data.type(), data.number())
                .map(Passenger::getId).orElse(data.id()).equals(data.id()), "Документ принадлежит другому пассажиру.");
        p.setFullName(data.name());
        p.setDocumentType(data.type());
        p.setDocumentNumber(data.number());
        audit.log("UPDATE", "passenger", p.getId());
    }
}
