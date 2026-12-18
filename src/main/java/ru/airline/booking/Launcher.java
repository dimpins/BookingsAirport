package ru.airline.booking;

import javafx.application.Application;
import java.util.Locale;
import java.util.TimeZone;

public class Launcher {
    public static void main(String[] args) {
        Locale.setDefault(Locale.forLanguageTag("ru-RU"));
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Moscow"));
        Application.launch(FxApplication.class, args);
    }
}
