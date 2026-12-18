package ru.airline.booking.ui;

import javafx.scene.control.*;
import javafx.scene.layout.*;
import ru.airline.booking.dto.Views.*;
import ru.airline.booking.service.*;
import java.time.*;
import java.time.format.*;
import java.util.List;
import java.util.function.BiConsumer;
import static ru.airline.booking.ui.Ui.*;

record FlightView(Ui ui, CatalogService catalog, FlightService flights) {
    private record Options(List<Port> airports, List<Plane> planes) {}

    void open(String title, boolean edit, BiConsumer<Trip, Seat> reserve) {
        ui.run(() -> new Options(catalog.airports(""), catalog.planes()),
                options -> schedule(title, edit, reserve, options));
    }

    private void schedule(String title, boolean edit, BiConsumer<Trip, Seat> reserve, Options options) {
        var from = new DatePicker(LocalDate.now());
        var to = new DatePicker(LocalDate.now().plusDays(30));
        var origin = choice(options.airports(), null);
        var destination = choice(options.airports(), null);
        var type = choice(options.planes(), null);
        var number = new TextField();
        number.setPromptText("Номер рейса");
        origin.setPromptText("Откуда");
        destination.setPromptText("Куда");
        type.setPromptText("Тип самолёта");
        if (!edit) options.airports().stream().filter(p -> p.code().equals("LED")).findFirst().ifPresent(origin::setValue);

        TableView<Trip> trips = table();
        column(trips, "Рейс", Trip::number);
        column(trips, "Откуда", t -> t.origin().toString());
        column(trips, "Куда", t -> t.destination().toString());
        column(trips, "Вылет", t -> time(t.departure()));
        column(trips, "Прилёт", t -> time(t.arrival()));
        column(trips, "Тип самолёта", t -> t.type().name());
        Runnable load = () -> {
            var filter = new FlightService.Filter(date(from), date(to), origin.getValue(),
                    destination.getValue(), type.getValue(), number.getText());
            ui.run(() -> flights.schedule(filter), trips.getItems()::setAll);
        };
        var actions = new HBox(8, button("Посмотреть места", () -> seats(selected(trips), null)));
        if (edit) {
            actions.getChildren().addAll(button("Добавить", () -> edit(null, options, load)),
                    button("Изменить", () -> edit(selected(trips), options, load)),
                    button("Удалить", () -> {
                        var trip = selected(trips);
                        if (confirm("Удалить рейс " + trip.number() + " на " + time(trip.departure()) + "?"))
                            ui.save(() -> flights.delete(trip.id()), load);
                    }));
        }
        if (reserve != null) {
            actions.getChildren().add(button("Выбрать место и оформить бронь", () -> seats(selected(trips), reserve)));
        }
        ui.show(title, new FlowPane(10, 8, new Label("Вылет с"), from, new Label("по"), to, number),
                new FlowPane(10, 8, origin, destination, type, button("Найти", load), button("Сбросить", () -> {
                    origin.setValue(null);
                    destination.setValue(null);
                    type.setValue(null);
                    number.clear();
                    from.setValue(LocalDate.now());
                    to.setValue(LocalDate.now().plusDays(30));
                    load.run();
                })), trips, actions);
        load.run();
    }

    void occupancy() {
        var from = new DatePicker(LocalDate.now());
        var to = new DatePicker(LocalDate.now().plusDays(30));
        TableView<Load> table = table();
        column(table, "Рейс", r -> r.trip().number());
        column(table, "Вылет", r -> time(r.trip().departure()));
        column(table, "Маршрут", r -> r.trip().origin().code() + " → " + r.trip().destination().code());
        column(table, "Всего", Load::total);
        column(table, "Свободно", Load::free);
        column(table, "Занято", Load::occupied);
        column(table, "Занято, %", r -> String.format("%.1f", r.percent()));
        Runnable load = () -> {
            var filter = new FlightService.Filter(date(from), date(to), null, null, null, "");
            ui.run(() -> flights.occupancy(filter), table.getItems()::setAll);
        };
        ui.show("Занятость мест по рейсам", new FlowPane(10, 8, new Label("Вылет с"), from,
                new Label("по"), to, button("Показать", load)), table);
        load.run();
    }

    private void seats(Trip trip, BiConsumer<Trip, Seat> reserve) {
        ui.run(() -> flights.seats(trip.id()), rows -> {
            TableView<Seat> table = table();
            column(table, "Место", Seat::number);
            column(table, "Статус", s -> s.free() ? "Свободно" : "Занято");
            table.getItems().setAll(rows);
            var dialog = new Dialog<ButtonType>();
            dialog.setTitle("Рейс " + trip.number() + " • " + time(trip.departure()));
            dialog.setHeaderText("Свободно " + rows.stream().filter(Seat::free).count() + " из " + rows.size());
            dialog.getDialogPane().setContent(table);
            var choose = new ButtonType("Выбрать");
            if (reserve != null) {
                dialog.getDialogPane().getButtonTypes().add(choose);
                dialog.getDialogPane().lookupButton(choose).disableProperty().bind(
                        table.getSelectionModel().selectedItemProperty().map(s -> !s.free()).orElse(true));
            }
            dialog.getDialogPane().getButtonTypes().add(CANCEL);
            if (dialog.showAndWait().orElse(CANCEL) == choose) reserve.accept(trip, selected(table));
        });
    }

    private void edit(Trip row, Options options, Runnable load) {
        if (options.airports().size() < 2 || options.planes().isEmpty()) {
            info("Сначала добавьте два аэропорта и тип самолёта в справочники.");
            return;
        }
        var now = LocalDate.now().plusDays(1).atTime(12, 0);
        var t = row == null ? new Trip(null, "", null, null, now, now.plusHours(2), null) : row;
        var number = new TextField(t.number());
        var origin = choice(options.airports(), t.origin());
        var destination = choice(options.airports(), t.destination());
        var type = choice(options.planes(), t.type());
        var start = new DatePicker(t.departure().toLocalDate());
        var end = new DatePicker(t.arrival().toLocalDate());
        var departure = new TextField(t.departure().toLocalTime().toString());
        var arrival = new TextField(t.arrival().toLocalTime().toString());
        if (form("Рейс • московское время", "Номер", number, "Откуда", origin, "Куда", destination,
                "Дата вылета", start, "Вылет (ЧЧ:ММ)", departure, "Дата прилёта", end,
                "Прилёт (ЧЧ:ММ)", arrival, "Тип самолёта", type)) {
            var input = new Trip(t.id(), number.getText(), origin.getValue(), destination.getValue(),
                    datetime(start, departure), datetime(end, arrival), type.getValue());
            ui.save(() -> flights.save(input), load);
        }
    }

    private LocalDateTime datetime(DatePicker day, TextField time) {
        try {
            var format = DateTimeFormatter.ofPattern("HH:mm").withResolverStyle(ResolverStyle.STRICT);
            return date(day).atTime(LocalTime.parse(time.getText().strip(), format));
        } catch (DateTimeException e) {
            throw new IllegalArgumentException("Введите время в формате ЧЧ:ММ, например 09:30.");
        }
    }

    private <T> ComboBox<T> choice(List<T> items, T current) {
        var box = new ComboBox<T>();
        box.getItems().setAll(items);
        box.setValue(current);
        box.setPrefWidth(215);
        return box;
    }
}
