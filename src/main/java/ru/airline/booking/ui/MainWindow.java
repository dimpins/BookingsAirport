package ru.airline.booking.ui;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import org.springframework.stereotype.Component;
import ru.airline.booking.security.Session;
import ru.airline.booking.service.*;
import static ru.airline.booking.security.Session.Role.*;
import static ru.airline.booking.ui.Ui.*;

@Component
@org.springframework.context.annotation.Lazy
public class MainWindow {
    private final Ui ui = new Ui();
    private final Session session;
    private final CatalogView catalog;
    private final FlightView flights;
    private final BookingView booking;
    private final RequestView requests;

    public MainWindow(Session session, CatalogService catalogs, FlightService service,
                      BookingService bookings, PassengerService passengers, RequestService requestService) {
        this.requests = new RequestView(ui, requestService);
        this.flights = new FlightView(ui, catalogs, service);
        this.booking = new BookingView(ui, flights, bookings, passengers);
        this.catalog = new CatalogView(ui, catalogs);
        this.session = session;
    }

    public Parent open() {
        var role = session.role();
        String name = switch (role) {
            case ADMIN -> "Администратор";
            case OPERATOR -> "Оператор";
            case PUBLIC -> "Пассажир";
        };
        var menu = new FlowPane(8, 8);
        menu.setPadding(new Insets(10));
        menu.getChildren().add(button("Расписание рейсов", this::schedule));
        if (role == PUBLIC) {
            menu.getChildren().addAll(button("Моя заявка", requests::find),
                    button("Моё бронирование", booking::own));
        }
        if (role == OPERATOR) {
            menu.getChildren().addAll(button("Заявки", requests::queue),
                    button("Бронирование", () -> booking.tickets(false)));
        }
        if (role != PUBLIC) {
            menu.getChildren().add(button("Пассажиры", () -> booking.people(role == OPERATOR, null, null, null)));
        }
        if (role == ADMIN) {
            menu.getChildren().add(button("Рейсы", () -> flights.open("Управление рейсами", true, null)));
            menu.getChildren().add(new MenuButton("Справочники", null, item("Аэропорты", catalog::airports),
                    item("Типы самолётов", catalog::planes)));
        }
        if (role != PUBLIC) {
            menu.getChildren().add(new MenuButton("Отчёты", null,
                    item("Расписание за период", () -> flights.open("Расписание за период", false, null)),
                    item("Занятость мест", flights::occupancy),
                    item("Бронирования за период", () -> booking.tickets(true))));
        }
        var system = new MenuButton("Система");
        var account = new MenuItem(role == PUBLIC ? "Вход сотрудника" : "Выйти из учётной записи");
        account.setOnAction(e -> {
            if (role == PUBLIC) login();
            else { session.logout(); open(); }
        });
        var quit = new MenuItem("Завершить работу");
        quit.setOnAction(e -> Platform.exit());
        system.getItems().addAll(account, quit);
        menu.getChildren().add(system);
        ui.root.setTop(menu);
        var footer = new HBox(24, new Label(name), new Label("Время московское (UTC+3)"), ui.status);
        footer.setPadding(new Insets(12));
        ui.root.setBottom(footer);
        ui.root.setCenter(null);
        schedule();
        return ui.root;
    }

    private void schedule() {
        flights.open("Расписание рейсов", false, switch (session.role()) {
            case PUBLIC -> requests::submit;
            case OPERATOR -> booking::create;
            case ADMIN -> null;
        });
    }

    private MenuItem item(String title, Runnable action) {
        var item = new MenuItem(title);
        item.setOnAction(e -> action.run());
        return item;
    }

    private void login() {
        var username = new TextField();
        var password = new PasswordField();
        if (form("Вход сотрудника", "Логин", username, "Пароль", password)) {
            String login = username.getText();
            String secret = password.getText();
            password.clear();
            ui.run(() -> { session.login(login, secret); return session.role(); }, role -> open());
        }
    }

    public void close() {
        ui.close();
    }
}
