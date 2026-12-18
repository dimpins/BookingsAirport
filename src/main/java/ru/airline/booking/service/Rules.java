package ru.airline.booking.service;

import java.time.*;

public final class Rules {
    private Rules() {}

    public static void check(boolean valid, String message) {
        if (!valid) throw new IllegalArgumentException(message);
    }

    public static String text(String value, int max, String field) {
        check(value != null && !value.isBlank(), "Заполните поле «" + field + "».");
        String result = value.strip();
        check(result.length() <= max, "Поле «" + field + "» допускает до " + max + " символов.");
        return result;
    }

    public static void dates(LocalDate first, LocalDate last) {
        check(first != null && last != null, "Укажите обе даты периода.");
        check(!first.isAfter(last), "Начало периода позже его окончания.");
    }

    public static LocalDateTime now() {
        return LocalDateTime.now(ZoneId.of("Europe/Moscow")).withNano(0);
    }

    public static IllegalArgumentException stale() {
        return new IllegalArgumentException("Данные изменились. Обновите список и повторите операцию.");
    }
}
