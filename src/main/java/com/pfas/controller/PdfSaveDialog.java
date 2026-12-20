package com.pfas.controller;

import com.pfas.exception.StoreException;
import com.pfas.service.PdfReport;
import com.pfas.service.ReportService;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

import static com.pfas.util.UiUtils.showException;

/** Общий выбор файла для четырёх PDF. */
final class PdfSaveDialog {
    private PdfSaveDialog() {}

    static Button button(String text, PdfReport report) {
        Button button = new Button(text);
        button.setOnAction(event -> save(button.getScene().getWindow(), text, report));
        return button;
    }

    /**
     * Выбирает конечный путь и подтверждает замену до обращения к сервису.
     * При отмене данные не читаются и файлы не создаются.
     */
    private static void save(Window owner, String title, PdfReport report) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(title);
        chooser.setInitialFileName(report.getFileName());
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("PDF (*.pdf)", "*.pdf"));
        File selected = chooser.showSaveDialog(owner);
        if (selected == null) {
            return;
        }
        try {
            Path destination = selected.toPath();
            String name = destination.getFileName().toString();
            if (name.lastIndexOf('.') <= 0) {
                destination = destination.resolveSibling(name + ".pdf");
            }
            boolean replace = Files.exists(destination);
            if (replace) {
                Alert confirmation = pdfAlert(owner, Alert.AlertType.CONFIRMATION,
                        "Заменить файл " + destination + "?");
                confirmation.getButtonTypes().setAll(ButtonType.YES, ButtonType.NO);
                ((Button) confirmation.getDialogPane().lookupButton(ButtonType.YES))
                        .setDefaultButton(false);
                ((Button) confirmation.getDialogPane().lookupButton(ButtonType.NO))
                        .setDefaultButton(true);
                if (confirmation.showAndWait().orElse(ButtonType.NO) != ButtonType.YES) {
                    return;
                }
            }
            new ReportService().savePdf(report, destination, replace);
            pdfAlert(owner, Alert.AlertType.INFORMATION,
                    "PDF сохранён: " + destination.toAbsolutePath()).showAndWait();
        } catch (StoreException e) {
            showException(e);
        } catch (RuntimeException e) {
            showException(new StoreException("Не удалось сохранить PDF по выбранному пути.", e));
        }
    }

    /**
     * Создаёт диалог, привязанный к окну раздела.
     * @param owner родительское окно
     * @param type тип сообщения
     * @param message текст сообщения
     * @return настроенный диалог
     */
    private static Alert pdfAlert(Window owner, Alert.AlertType type, String message) {
        Alert alert = new Alert(type);
        alert.initOwner(owner);
        alert.setTitle("Отчёт в PDF");
        alert.setHeaderText(null);
        alert.setContentText(message);
        return alert;
    }
}
