package com.pfas.util;

import com.pfas.exception.StoreException;
import com.pfas.service.ReportService;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import javafx.event.ActionEvent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.TableView;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import java.math.BigDecimal;

/** Общие диалоги: WARN для отклонённого ввода, ERROR со стеком для технических сбоев. */
public final class UiUtils {

    /** Журнал ошибок интерфейса. */
    private static final Logger LOGGER = LogManager.getLogger(UiUtils.class);

    private UiUtils() {
    }

    public static void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Ошибка");
        alert.setHeaderText(null);
        alert.setContentText(
                message == null ? "Неизвестная ошибка" : message);
        alert.showAndWait();
    }

    /** Протоколирует отказ или сбой, затем показывает прежнее сообщение пользователю. */
    public static void showException(Exception e) {
        logException("Выполнение действия", e);
        if (e instanceof StoreException) {
            showError(e.getMessage());
        } else {
            // Стек уже передан журналу в logException.
            showError(
                    "Не удалось выполнить операцию. " +
                            "Проверьте работу базы данных.");
        }
    }

    // Сохранение до закрытия диалогового окна.
    // При ошибке окно остаётся открытым.
    /**
     * Сохраняет ввод. При отказе пишет WARN с названием операции из заголовка диалога;
     * при техническом сбое — ERROR со стеком. Ошибка оставляет диалог открытым для исправления.
     * @param dialog диалог с названием операции
     * @param saveAction проверка и сохранение данных
     */
    public static void onDialogSave(
            Dialog<ButtonType> dialog, Runnable saveAction) {

        Button okButton = (Button) dialog.getDialogPane()
                .lookupButton(ButtonType.OK);

        okButton.addEventFilter(ActionEvent.ACTION, event -> {
            try {
                saveAction.run();

            } catch (StoreException e) {
                logException(dialog.getTitle(), e);
                showError(e.getMessage());
                event.consume();

            } catch (RuntimeException e) {
                LOGGER.error("Сбой операции: " + dialog.getTitle(), e);
                showError("Не удалось выполнить операцию. Проверьте работу базы данных.");
                event.consume();
            }
        });
    }

    /**
     * Различает ожидаемый отказ (в том числе неверный формат числа) и техническую причину.
     * WARN содержит операцию и причину; ERROR получает исходное исключение вместе со стеком.
     */
    private static void logException(String operation, Exception e) {
        if (e instanceof StoreException
                && (e.getCause() == null || e.getCause() instanceof NumberFormatException)
                && e.getSuppressed().length == 0) {
            LOGGER.warn("Операция «{}» отклонена: {}", operation, e.getMessage());
        } else {
            LOGGER.error("Сбой операции «" + operation + "»", e);
        }
    }

    public static boolean confirmDelete(String type, String name) {
        Alert alert = new Alert(
                Alert.AlertType.CONFIRMATION,
                "Удалить " + type + " «" + name + "»?",
                ButtonType.YES,
                ButtonType.NO
        );

        return alert.showAndWait().orElse(ButtonType.NO)
                == ButtonType.YES;
    }

    public static <T> void configureTable(TableView<T> table) {
        table.setColumnResizePolicy(
                TableView.CONSTRAINED_RESIZE_POLICY);

        VBox.setVgrow(table, Priority.ALWAYS);
    }

    /** Меняет представление суммы, сохраняя числовую сортировку столбца. */
    public static <T> void configureMoneyColumn(TableColumn<T, BigDecimal> column) {
        column.setCellFactory(ignored -> new TableCell<>() {
            @Override
            protected void updateItem(BigDecimal amount, boolean empty) {
                super.updateItem(amount, empty);
                setText(empty || amount == null ? null : ReportService.formatMoney(amount));
            }
        });
    }
}
