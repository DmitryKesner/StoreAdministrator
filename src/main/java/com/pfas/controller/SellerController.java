package com.pfas.controller;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.pfas.Seller;
import com.pfas.service.SellerService;
import com.pfas.service.PdfReport;
import com.pfas.validation.StoreValidator;

import static com.pfas.util.UiUtils.showError;
import static com.pfas.util.UiUtils.showException;
import static com.pfas.util.UiUtils.onDialogSave;
import static com.pfas.util.UiUtils.confirmDelete;
import static com.pfas.util.UiUtils.configureTable;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.List;

/** Управляет разделом; WARN отмечает действия без выбранной строки, успех фиксирует сервис. */
public class SellerController {

    /** Журнал отказов действий пользователя. */
    private static final Logger LOGGER = LogManager.getLogger(SellerController.class);

    private final SellerService sellerService =
            new SellerService();

    private TableView<Seller> sellerTable;

    /** Создаёт раздел; WARN фиксирует попытку изменения без выбранной строки. */
    public VBox createView() {
        VBox page = new VBox(15);
        page.setStyle("-fx-padding: 25;");

        Label title = new Label("Продавцы");
        title.getStyleClass().add("section-title");

        sellerTable = new TableView<>();

        TableColumn<Seller, Integer> idColumn =
                new TableColumn<>("ID");

        idColumn.setCellValueFactory(data ->
                new ReadOnlyObjectWrapper<>(
                        data.getValue().getId()));

        TableColumn<Seller, String> nameColumn =
                new TableColumn<>("ФИО");

        nameColumn.setCellValueFactory(data ->
                new ReadOnlyStringWrapper(
                        data.getValue().getFullName()));

        TableColumn<Seller, String> phoneColumn =
                new TableColumn<>("Телефон");

        phoneColumn.setCellValueFactory(data ->
                new ReadOnlyStringWrapper(
                        data.getValue().getPhone()));

        sellerTable.getColumns().addAll(
                idColumn,
                nameColumn,
                phoneColumn
        );

        configureTable(sellerTable);

        Button add = new Button("Добавить");
        Button edit = new Button("Изменить");
        Button delete = new Button("Удалить");
        Button refresh = new Button("Обновить");
        Button savePdf = PdfSaveDialog.button("Сохранить список в PDF", PdfReport.SELLERS);

        add.setOnAction(e -> showSellerDialog(null));

        edit.setOnAction(e -> {
            Seller selected = sellerTable
                    .getSelectionModel().getSelectedItem();

            if (selected == null) {
                LOGGER.warn("Изменение отклонено: выберите продавца");
                showError("Выберите продавца.");
                return;
            }

            showSellerDialog(selected);
        });

        delete.setOnAction(e -> deleteSeller());
        refresh.setOnAction(e -> loadSellers());

        HBox buttons = new HBox(
                10, add, edit, delete, refresh, savePdf);

        page.getChildren().addAll(
                title,
                buttons,
                sellerTable
        );

        loadSellers();

        return page;
    }

    private void loadSellers() {
        try {
            List<Seller> sellers =
                    sellerService.getAllSellers();

            sellerTable.getItems().setAll(sellers);

        } catch (Exception e) {
            showException(e);
        }
    }

    private void showSellerDialog(Seller seller) {
        Dialog<ButtonType> dialog = new Dialog<>();

        dialog.setTitle(seller == null
                ? "Добавление продавца"
                : "Изменение продавца");

        TextField name = new TextField();
        name.setTextFormatter(new TextFormatter<>(change -> {

            String newText = change.getControlNewText();

            if (newText.matches("[\\p{L} '-]*")) {
                return change;
            }

            return null;
        }));
        TextField phone = new TextField(seller == null ? "" : seller.getPhone());
        phone.setTextFormatter(new TextFormatter<>(change -> {
            if (change.getText().isEmpty() || StoreValidator.isPhoneInput(change.getControlNewText())) {
                return change;
            }
            return null;
        }));

        if (seller != null) {
            name.setText(seller.getFullName());
        }

        VBox form = new VBox(
                10,
                new Label("ФИО:"), name,
                new Label("Телефон:"), phone
        );

        dialog.getDialogPane().setContent(form);

        dialog.getDialogPane().getButtonTypes().addAll(
                ButtonType.OK,
                ButtonType.CANCEL
        );

        onDialogSave(dialog, () -> {
            String fullName = name.getText();
            String phoneNumber = phone.getText();

            Integer sellerId = seller == null
                    ? null
                    : seller.getId();

            sellerService.saveSeller(
                    sellerId,
                    fullName,
                    phoneNumber
            );
        });

        if (dialog.showAndWait().orElse(ButtonType.CANCEL)
                == ButtonType.OK) {
            loadSellers();
        }
    }

    /** Удаляет выбранную запись; WARN отмечает отказ, если строка не выбрана. */
    private void deleteSeller() {
        Seller selected = sellerTable
                .getSelectionModel().getSelectedItem();

        if (selected == null) {
            LOGGER.warn("Удаление отклонено: выберите продавца");
            showError("Выберите продавца.");
            return;
        }

        if (!confirmDelete("продавца", selected.getFullName())) {
            return;
        }

        try {
            sellerService.deleteSeller(
                    selected.getId());

            loadSellers();

        } catch (Exception e) {
            showException(e);
        }
    }
}
