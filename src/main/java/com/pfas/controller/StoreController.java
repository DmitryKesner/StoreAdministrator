package com.pfas.controller;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.pfas.Person;
import com.pfas.Store;
import com.pfas.service.StoreService;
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
import javafx.util.StringConverter;

import java.util.List;

/** Управляет разделом; WARN отмечает действия без выбранной строки, успех фиксирует сервис. */
public class StoreController {

    /** Журнал отказов действий пользователя. */
    private static final Logger LOGGER = LogManager.getLogger(StoreController.class);

    private final StoreService storeService =
            new StoreService();

    private TableView<Store> storeTable;

    /** Создаёт раздел; WARN фиксирует попытку изменения без выбранной строки. */
    public VBox createView() {
        VBox page = new VBox(15);
        page.setStyle("-fx-padding: 25;");

        Label title = new Label("Магазины");
        title.getStyleClass().add("section-title");

        storeTable = new TableView<>();

        TableColumn<Store, Integer> idColumn =
                new TableColumn<>("ID");

        idColumn.setCellValueFactory(data ->
                new ReadOnlyObjectWrapper<>(
                        data.getValue().getId()));

        TableColumn<Store, String> addressColumn =
                new TableColumn<>("Адрес");

        addressColumn.setCellValueFactory(data ->
                new ReadOnlyStringWrapper(
                        data.getValue().getAddress()));

        TableColumn<Store, String> specializationColumn =
                new TableColumn<>("Специализация");

        specializationColumn.setCellValueFactory(data ->
                new ReadOnlyStringWrapper(
                        data.getValue().getSpecialization()));

        TableColumn<Store, String> directorColumn =
                new TableColumn<>("Директор");

        directorColumn.setCellValueFactory(data -> {
            Person director = data.getValue().getDirector();

            return new ReadOnlyStringWrapper(
                    director == null
                            ? "Не назначен"
                            : director.getFullName());
        });

        storeTable.getColumns().addAll(
                idColumn,
                addressColumn,
                specializationColumn,
                directorColumn
        );

        configureTable(storeTable);

        Button add = new Button("Добавить");
        Button edit = new Button("Изменить");
        Button delete = new Button("Удалить");
        Button refresh = new Button("Обновить");
        Button savePdf = PdfSaveDialog.button("Сохранить справку в PDF", PdfReport.STORES);

        add.setOnAction(e -> showStoreDialog(null));

        edit.setOnAction(e -> {
            Store selected = storeTable
                    .getSelectionModel().getSelectedItem();

            if (selected == null) {
                LOGGER.warn("Изменение отклонено: выберите магазин");
                showError("Выберите магазин.");
                return;
            }

            showStoreDialog(selected);
        });

        delete.setOnAction(e -> deleteStore());
        refresh.setOnAction(e -> loadStores());

        HBox buttons = new HBox(
                10, add, edit, delete, refresh, savePdf);

        page.getChildren().addAll(
                title,
                buttons,
                storeTable
        );

        loadStores();

        return page;
    }

    private void loadStores() {
        try {
            List<Store> stores =
                    storeService.getAllStores();

            storeTable.getItems().setAll(stores);

        } catch (Exception e) {
            showException(e);
        }
    }

    private void showStoreDialog(Store store) {
        Dialog<ButtonType> dialog = new Dialog<>();

        dialog.setTitle(store == null
                ? "Добавление магазина"
                : "Изменение магазина");

        TextField address = new TextField();
        TextField specialization = new TextField();

        ComboBox<Person> directorBox = new ComboBox<>();

        try {
            List<Person> persons =
                    storeService.getAllPersons();
            if (persons.isEmpty()) {
                showError("Сначала добавьте человека в разделе «Продавцы», затем выберите его директором.");
                return;
            }
            directorBox.getItems().setAll(persons);

        } catch (Exception e) {
            showException(e);
            return;
        }

        directorBox.setConverter(new StringConverter<Person>() {

            @Override
            public String toString(Person person) {
                if (person == null) {
                    return "";
                }

                return person.getFullName()
                        + " (ID: " + person.getId() + ")";
            }

            @Override
            public Person fromString(String text) {
                return null;
            }
        });

        directorBox.setMaxWidth(Double.MAX_VALUE);

        if (store != null) {
            address.setText(store.getAddress());

            specialization.setText(
                    store.getSpecialization());

            if (store.getDirector() != null) {
                Integer directorId =
                        store.getDirector().getId();

                for (Person person : directorBox.getItems()) {
                    if (person.getId().equals(directorId)) {
                        directorBox.setValue(person);
                        break;
                    }
                }
            }
        }

        VBox form = new VBox(
                10,
                new Label("Адрес:"), address,
                new Label("Специализация:"), specialization,
                new Label("Директор:"), directorBox
        );

        dialog.getDialogPane().setContent(form);

        dialog.getDialogPane().getButtonTypes().addAll(
                ButtonType.OK,
                ButtonType.CANCEL
        );

        onDialogSave(dialog, () -> {
            String storeAddress =
                    address.getText();

            String storeSpecialization =
                    specialization.getText();

            Person director = directorBox.getValue();

            Integer directorId = director == null
                    ? null
                    : director.getId();
            StoreValidator.validateDirector(directorId);

            Integer storeId = store == null
                    ? null
                    : store.getId();

            storeService.saveStore(
                    storeId,
                    storeAddress,
                    storeSpecialization,
                    directorId
            );
        });

        if (dialog.showAndWait().orElse(ButtonType.CANCEL)
                == ButtonType.OK) {
            loadStores();
        }
    }

    /** Удаляет выбранную запись; WARN отмечает отказ, если строка не выбрана. */
    private void deleteStore() {
        Store selected = storeTable
                .getSelectionModel().getSelectedItem();

        if (selected == null) {
            LOGGER.warn("Удаление отклонено: выберите магазин");
            showError("Выберите магазин.");
            return;
        }

        if (!confirmDelete("магазин", selected.getAddress())) {
            return;
        }

        try {
            storeService.deleteStore(
                    selected.getId());

            loadStores();

        } catch (Exception e) {
            showException(e);
        }
    }
}
