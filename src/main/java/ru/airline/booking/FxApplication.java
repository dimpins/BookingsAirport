package ru.airline.booking;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import ru.airline.booking.ui.MainWindow;
import javafx.stage.Stage;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

public class FxApplication extends Application {
    private ConfigurableApplicationContext context;

    @Override
    public void init() {
        try {
            context = new SpringApplicationBuilder(BookingApplication.class).headless(false).run();
        } catch (RuntimeException e) {
            System.err.println("Не удалось запустить приложение. Проверьте конфигурацию PostgreSQL и демо-режима.");
        }
    }

    @Override
    public void start(Stage stage) {
        if (context == null) {
            var error = new Alert(Alert.AlertType.ERROR, "Проверьте PostgreSQL, настройки .env и доступность базы данных.");
            error.setTitle("Ошибка");
            error.setHeaderText("Не удалось запустить приложение");
            error.showAndWait();
            javafx.application.Platform.exit();
            return;
        }
        stage.setTitle("Бронирование мест на самолёты");
        stage.setScene(new Scene(context.getBean(MainWindow.class).open(), 1180, 700));
        stage.show();
    }

    @Override
    public void stop() {
        if (context != null) {
            context.getBean(MainWindow.class).close();
            context.close();
        }
    }
}
