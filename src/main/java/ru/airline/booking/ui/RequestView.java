package ru.airline.booking.ui;

import javafx.scene.control.*;
import javafx.scene.layout.*;
import ru.airline.booking.dto.Views.*;
import ru.airline.booking.service.RequestService;
import ru.airline.booking.service.RequestService.Progress;
import ru.airline.booking.service.RequestService.Row;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

import static ru.airline.booking.ui.Ui.*;

record RequestView(Ui ui, RequestService requests) {
    void submit(Trip trip, Seat seat) {
        var name = new TextField();
        var type = new TextField();
        var number = new TextField();
        if (!form("Заявка на бронирование", "Рейс", new Label(trip.number() + " • " + time(trip.departure())),
                "Место", new Label(String.valueOf(seat.number())), "ФИО", name, "Тип документа", type,
                "Номер документа", number, "", new Label("До проверки документа место не закрепляется."))) return;
        var person = new Person(null, name.getText(), type.getText(), number.getText());
        ui.run(() -> requests.submit(trip, seat.id(), person),
                code -> track(code, person.type(), person.number()));
    }

    void find() {
        var code = new TextField();
        var type = new TextField();
        var number = new TextField();
        code.setPromptText("Код заявки R-…");
        type.setPromptText("Тип документа");
        number.setPromptText("Номер документа");
        ui.show("Моя заявка", new Label("Введите код заявки и данные документа."),
                new FlowPane(10, 10, code, type, number,
                        button("Проверить", () -> track(code.getText().strip(), type.getText(), number.getText()))));
    }

    private void track(String code, String type, String number) {
        Callable<Progress> load = () -> requests.own(code, type, number);
        var message = new Label();
        var result = new HBox(10);
        Consumer<Progress> display = state -> {
            message.setText(state.message());
            if (!state.pending()) ui.stopRefresh();
            if (state.bookingCode() != null) {
                result.getChildren().setAll(new Label("Код бронирования"), copyable(state.bookingCode()),
                        new Label("Используйте его в разделе «Моё бронирование»."));
            }
            ui.status.setText(state.pending() ? "Обновление каждые 4 секунды" : "Готово");
        };
        ui.run(load, state -> {
            ui.show("Моя заявка", new HBox(10, new Label("Код заявки"), copyable(code)),
                    new Label("Сохраните код. По нему и документу можно вернуться к результату проверки."),
                    message, result, button("Проверить другую заявку", this::find));
            display.accept(state);
            if (state.pending()) ui.watch(load, display);
        });
    }

    private TextField copyable(String value) {
        var field = new TextField(value);
        field.setPrefWidth(215);
        field.setEditable(false);
        return field;
    }

    void queue() {
        TableView<Row> table = table();
        column(table, "Код заявки", Row::code);
        column(table, "Подана", r -> time(r.created()));
        column(table, "Рейс", r -> r.trip().number());
        column(table, "Вылет", r -> time(r.trip().departure()));
        column(table, "Место", r -> r.seat().number());
        column(table, "Пассажир", r -> r.person().name());
        column(table, "Документ", r -> r.person().type() + " " + r.person().number());
        Consumer<List<Row>> update = rows -> {
            Row selected = table.getSelectionModel().getSelectedItem();
            table.getItems().setAll(rows);
            if (selected != null) rows.stream().filter(r -> r.id() == selected.id()).findFirst()
                    .ifPresent(table.getSelectionModel()::select);
            ui.status.setText("Ожидают проверки — " + rows.size());
        };
        ui.show("Заявки на бронирование • обновление каждые 4 секунды", table,
                new HBox(10, button("Проверить документ", () -> {
                    var row = selected(table);
                    ui.run(() -> requests.details(row.id()), p -> review(row, p));
                }), button("Обновить", () -> ui.run(requests::pending, update))));
        ui.run(requests::pending, update);
        ui.watch(requests::pending, update);
    }

    private void review(Row row, Person person) {
        var checked = new CheckBox("Документ предъявлен и проверен");
        var dialog = new Dialog<ButtonType>();
        dialog.setTitle("Заявка " + row.code());
        dialog.setHeaderText("Рейс " + row.trip().number() + " • " + time(row.trip().departure())
                + " • место " + row.seat().number());
        var pane = dialog.getDialogPane();
        pane.setContent(new VBox(10, new Label(person.name()),
                new Label(person.type() + "   " + person.number()), checked));
        var approve = new ButtonType("Подтвердить");
        var reject = new ButtonType("Отклонить");
        pane.getButtonTypes().addAll(approve, reject, CANCEL);
        pane.lookupButton(approve).disableProperty().bind(checked.selectedProperty().not());
        var action = dialog.showAndWait().orElse(CANCEL);
        if (action == approve) {
            boolean verified = checked.isSelected();
            ui.run(() -> requests.approve(row, verified), ticket -> {
                info("Бронирование подтверждено. Код " + ticket.code());
                queue();
            });
        } else if (action == reject && confirm("Отклонить заявку " + row.code() + "?")) {
            ui.save(() -> requests.reject(row.id()), this::queue);
        }
    }
}
