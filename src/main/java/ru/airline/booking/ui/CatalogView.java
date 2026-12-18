package ru.airline.booking.ui;

import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import ru.airline.booking.dto.Views.*;
import ru.airline.booking.service.CatalogService;
import static ru.airline.booking.ui.Ui.*;

record CatalogView(Ui ui, CatalogService catalog) {
    void airports() {
        var query = new TextField();
        query.setPromptText("Код, название или город");
        query.setPrefWidth(260);
        TableView<Port> table = table();
        column(table, "Код IATA", Port::code);
        column(table, "Название", Port::name);
        column(table, "Город", Port::city);
        Runnable load = () -> {
            String text = query.getText();
            ui.run(() -> catalog.airports(text), table.getItems()::setAll);
        };
        ui.show("Аэропорты", new HBox(8, query, button("Найти", load)), table,
                new HBox(8, button("Добавить", () -> editPort(new Port(null, "", "", ""), load)),
                        button("Изменить", () -> editPort(selected(table), load)),
                        button("Удалить", () -> {
                            Port port = selected(table);
                            if (confirm("Удалить аэропорт " + port + "?"))
                                ui.save(() -> catalog.deleteAirport(port.id()), load);
                        })));
        load.run();
    }

    private void editPort(Port port, Runnable load) {
        var code = new TextField(port.code());
        var name = new TextField(port.name());
        var city = new TextField(port.city());
        if (form("Аэропорт", "Код IATA", code, "Название", name, "Город", city)) {
            var input = new Port(port.id(), code.getText(), name.getText(), city.getText());
            ui.save(() -> catalog.save(input), load);
        }
    }

    void planes() {
        TableView<Plane> table = table();
        column(table, "Тип самолёта", Plane::name);
        column(table, "Вместимость", Plane::capacity);
        Runnable load = () -> ui.run(catalog::planes, table.getItems()::setAll);
        ui.show("Типы самолётов", table, new HBox(8,
                button("Добавить", () -> editPlane(new Plane(null, "", 0), load)),
                button("Изменить", () -> editPlane(selected(table), load)),
                button("Удалить", () -> {
                    Plane plane = selected(table);
                    if (confirm("Удалить " + plane.name() + "?"))
                        ui.save(() -> catalog.deletePlane(plane.id()), load);
                }), button("Обновить", load)));
        load.run();
    }

    private void editPlane(Plane plane, Runnable load) {
        var name = new TextField(plane.name());
        var capacity = new TextField(plane.id() == null ? "" : String.valueOf(plane.capacity()));
        if (form("Тип самолёта", "Название", name, "Вместимость", capacity)) {
            try {
                var input = new Plane(plane.id(), name.getText(), Integer.parseInt(capacity.getText().strip()));
                ui.save(() -> catalog.save(input), load);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Введите вместимость целым числом.");
            }
        }
    }
}
