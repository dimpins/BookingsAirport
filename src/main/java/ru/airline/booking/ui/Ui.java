package ru.airline.booking.ui;

import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.*;
import java.util.function.*;

final class Ui {
    static final ButtonType CANCEL = new ButtonType("Отмена", ButtonBar.ButtonData.CANCEL_CLOSE);
    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor();
    private ScheduledFuture<?> refresh;
    final BorderPane root = new BorderPane();
    final Label status = new Label();

    Ui() {
        root.centerProperty().addListener((obs, previous, current) -> stopRefresh());
    }

    void stopRefresh() {
        if (refresh != null) refresh.cancel(false);
        refresh = null;
    }

    // Результат фонового опроса относится только к экрану, который его запросил.
    <T> void watch(Callable<T> read, Consumer<T> update) {
        stopRefresh();
        Node page = root.getCenter();
        refresh = worker.scheduleWithFixedDelay(() -> {
            try {
                T value = read.call();
                Platform.runLater(() -> {
                    if (root.getCenter() == page && !root.isDisabled()) update.accept(value);
                });
            } catch (Exception e) {
                Platform.runLater(() -> {
                    if (root.getCenter() == page) status.setText("Ошибка обновления. Повтор через 4 секунды.");
                });
            }
        }, 4, 4, TimeUnit.SECONDS);
    }

    void close() {
        stopRefresh();
        worker.shutdownNow();
    }

    <T> void run(Callable<T> work, Consumer<T> done) {
        Task<T> task = new Task<>() {
            protected T call() throws Exception { return work.call(); }
        };
        root.setDisable(true);
        status.setText("Загрузка…");
        task.setOnSucceeded(e -> {
            root.setDisable(false);
            status.setText("Готово");
            try { done.accept(task.getValue()); }
            catch (IllegalArgumentException ex) { error(ex); }
        });
        task.setOnFailed(e -> {
            root.setDisable(false);
            status.setText("Операция не выполнена");
            error(task.getException());
        });
        worker.execute(task);
    }

    void save(Runnable work, Runnable reload) {
        run(() -> { work.run(); return "Изменения сохранены"; }, message -> {
            info(message);
            reload.run();
        });
    }

    static void error(Throwable cause) {
        String message = switch (cause) {
            case IllegalArgumentException e -> e.getMessage();
            case DataIntegrityViolationException e -> "Запись уже существует или используется. Обновите данные и повторите.";
            case PessimisticLockingFailureException e -> "Запись занята другим сотрудником. Повторите операцию.";
            default -> "Не удалось выполнить операцию. Проверьте подключение к базе данных и обновите список.";
        };
        alert(Alert.AlertType.ERROR, "Ошибка", message);
    }

    static void info(String message) {
        alert(Alert.AlertType.INFORMATION, "Результат", message);
    }

    static boolean confirm(String message) {
        return alert(Alert.AlertType.CONFIRMATION, "Подтверждение", message);
    }

    private static boolean alert(Alert.AlertType type, String title, String message) {
        var alert = new Alert(type, message);
        if (type == Alert.AlertType.CONFIRMATION) alert.getButtonTypes().setAll(ButtonType.OK, CANCEL);
        alert.setHeaderText(null);
        alert.setTitle(title);
        return alert.showAndWait().orElse(CANCEL) == ButtonType.OK;
    }

    static Button button(String text, Runnable action) {
        var button = new Button(text);
        button.setOnAction(e -> {
            try { action.run(); }
            catch (IllegalArgumentException ex) { error(ex); }
        });
        return button;
    }

    static <T> TableView<T> table() {
        var table = new TableView<T>();
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(new Label("Нет записей"));
        VBox.setVgrow(table, Priority.ALWAYS);
        return table;
    }

    static <T,V> void column(TableView<T> table, String name, Function<T,V> value) {
        var column = new TableColumn<T,V>(name);
        column.setCellValueFactory(row -> new ReadOnlyObjectWrapper<>(value.apply(row.getValue())));
        column.setPrefWidth(155);
        table.getColumns().add(column);
    }

    static <T> T selected(TableView<T> table) {
        T row = table.getSelectionModel().getSelectedItem();
        if (row == null) throw new IllegalArgumentException("Выберите строку в таблице.");
        return row;
    }

    static boolean form(String title, Object... fields) {
        var grid = new GridPane(12, 10);
        grid.setPadding(new Insets(12));
        for (int i = 0; i < fields.length; i += 2) {
            var control = (Region) fields[i + 1];
            control.setPrefWidth(320);
            grid.addRow(i / 2, new Label((String) fields[i]), control);
        }
        var dialog = new Dialog<ButtonType>();
        dialog.setTitle(title);
        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, CANCEL);
        return dialog.showAndWait().orElse(CANCEL) == ButtonType.OK;
    }

    static java.time.LocalDate date(DatePicker picker) {
        try {
            // До первого показа текстовый редактор ещё пуст, хотя дата уже задана.
            if (picker.getSkin() != null) picker.commitValue();
        } catch (java.time.DateTimeException e) {
            throw new IllegalArgumentException("Проверьте дату или выберите её в календаре.");
        }
        if (picker.getValue() == null) throw new IllegalArgumentException("Укажите дату.");
        return picker.getValue();
    }

    static String time(LocalDateTime value) {
        return value.format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"));
    }

    void show(String title, Node... nodes) {
        var box = new VBox(12, new Label(title));
        box.setPadding(new Insets(14));
        box.getChildren().addAll(nodes);
        root.setCenter(box);
        status.setText("");
    }
}
