package ru.airline.booking.ui;

import javafx.scene.control.*;
import javafx.scene.layout.*;
import ru.airline.booking.dto.Views.*;
import ru.airline.booking.service.*;
import java.time.LocalDate;
import static ru.airline.booking.ui.Ui.*;

record BookingView(Ui ui, FlightView flights, BookingService bookings, PassengerService passengers) {
    void own() {
        var code = new TextField();
        var type = new TextField();
        var number = new TextField();
        code.setPromptText("Код бронирования");
        type.setPromptText("Тип документа");
        number.setPromptText("Номер документа");
        var result = new Label();
        var find = button("Найти", () -> {
            result.setText("");
            String c = code.getText(), t = type.getText(), n = number.getText();
            number.clear();
            ui.run(() -> bookings.own(c, t, n), ticket -> result.setText(summary(ticket)));
        });
        ui.show("Моё бронирование", new Label("Введите код брони и данные предъявленного документа."),
                new FlowPane(10, 10, code, type, number, find), result);
    }

    private String summary(Ticket b) {
        Trip f = b.trip();
        return "Код бронирования " + b.code() + "\n" + b.passenger().name()
                + "\nРейс " + f.number() + "   " + f.origin() + " → " + f.destination()
                + "\nВылет " + time(f.departure()) + "   Прилёт " + time(f.arrival())
                + "\nМесто " + b.seat().number() + "   •   " + f.type().name();
    }

    void tickets(boolean report) {
        var from = new DatePicker(LocalDate.now().minusDays(30));
        var to = new DatePicker(LocalDate.now());
        var query = new TextField();
        query.setPrefWidth(270);
        query.setPromptText("Код брони, ФИО или номер рейса");
        TableView<Ticket> table = table();
        column(table, "Код брони", Ticket::code);
        column(table, "Оформлено", b -> time(b.created()));
        column(table, "Рейс", b -> b.trip().number());
        column(table, "Вылет", b -> time(b.trip().departure()));
        column(table, "Место", b -> b.seat().number());
        column(table, "Пассажир", b -> b.passenger().name());
        column(table, "Документ", b -> b.passenger().type() + " " + b.passenger().number());
        Runnable load = () -> {
            var start = date(from);
            var end = date(to);
            String text = query.getText();
            ui.run(() -> report ? bookings.report(start, end) : bookings.search(start, end, text),
                    table.getItems()::setAll);
        };
        var filters = new FlowPane(8, 8, new Label("Оформлено с"), from, new Label("по"), to);
        if (!report) filters.getChildren().add(query);
        filters.getChildren().add(button("Показать", load));
        var actions = new FlowPane(8, 8, button("Сведения", () -> info(summary(selected(table)))));
        if (!report) {
            actions.getChildren().addAll(button("Новая бронь", () -> flights.open("Выберите рейс", false, this::create)),
                    button("Сменить пассажира", () -> {
                        Ticket b = selected(table);
                        people(true, b, b.trip(), b.seat());
                    }), button("Перенести бронь", () -> {
                        Ticket b = selected(table);
                        flights.open("Перенос брони " + b.code() + " • выберите рейс", false,
                                (f, s) -> transfer(b, f, s));
                    }), button("Отменить бронь", () -> {
                        Ticket b = selected(table);
                        if (confirm("Отменить бронь " + b.code() + " и освободить место?"))
                            ui.save(() -> bookings.cancel(b), load);
                    }));
        }
        ui.show(report ? "Действующие бронирования за период" : "Бронирование", filters, table, actions);
        load.run();
    }

    void create(Trip trip, Seat seat) {
        people(true, null, trip, seat);
    }

    private void transfer(Ticket old, Trip trip, Seat seat) {
        var replace = new CheckBox("Также сменить пассажира");
        if (!form("Перенос бронирования", "Бронь", new Label(old.code()),
                "Новый рейс", new Label(trip.number() + " • " + time(trip.departure())),
                "Место", new Label(String.valueOf(seat.number())), "", replace)) return;
        if (replace.isSelected()) people(true, old, trip, seat);
        else ui.run(() -> bookings.change(old, trip.id(), seat.id(), null, false), this::success);
    }

    private void success(Ticket ticket) {
        info("Бронирование сохранено\n" + summary(ticket));
        tickets(false);
    }

    void people(boolean operator, Ticket old, Trip trip, Seat seat) {
        boolean booking = trip != null;
        var query = new TextField();
        query.setPrefWidth(300);
        query.setPromptText(operator ? "ФИО или номер документа" : "ФИО");
        TableView<Person> table = table();
        column(table, "Пассажир", Person::name);
        column(table, "Тип документа", Person::type);
        column(table, "Номер", Person::number);
        Runnable load = () -> {
            String text = query.getText();
            ui.run(() -> passengers.search(text), table.getItems()::setAll);
        };
        var actions = new HBox(8);
        if (operator) {
            actions.getChildren().add(button(booking ? "Выбрать пассажира" : "Просмотр и изменение", () -> {
                int id = selected(table).id();
                ui.run(() -> passengers.details(id), p -> document(p, old, trip, seat, load));
            }));
            if (booking) actions.getChildren().add(button("Ввести данные", () ->
                    document(new Person(null, "", "", ""), old, trip, seat, load)));
        }
        String title = booking ? "Рейс " + trip.number() + " • " + time(trip.departure()) + " • место " + seat.number()
                + " • выберите или введите пассажира" : "Пассажиры";
        ui.show(title, new HBox(8, query, button("Найти", load)), table,
                new Label("Показаны первые 200 совпадений. Для уточнения введите поисковый запрос."), actions);
        load.run();
    }

    private void document(Person p, Ticket old, Trip trip, Seat seat, Runnable reload) {
        boolean booking = trip != null;
        var name = new TextField(p.name());
        var type = new TextField(p.type());
        var number = new TextField(p.number());
        var verified = new CheckBox("Документ предъявлен и проверен");
        for (TextField field : new TextField[]{name, type, number}) {
            field.setEditable(!booking || p.id() == null);
        }
        if (!form(booking ? "Подтверждение брони" : "Данные пассажира", "ФИО", name,
                "Тип документа", type, "Номер документа", number, "", verified)) return;
        Person input = new Person(p.id(), name.getText(), type.getText(), number.getText());
        boolean checked = verified.isSelected();
        if (!booking) ui.save(() -> passengers.correct(input, checked), reload);
        else if (old == null) ui.run(() -> bookings.create(trip.id(), seat.id(), input, checked), this::success);
        else ui.run(() -> bookings.change(old, trip.id(), seat.id(), input, checked), this::success);
    }
}
