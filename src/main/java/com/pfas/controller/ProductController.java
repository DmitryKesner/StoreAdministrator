package com.pfas.controller;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.pfas.Product;
import com.pfas.Store;
import com.pfas.exception.StoreException;
import com.pfas.service.ProductService;
import com.pfas.service.PdfReport;
import com.pfas.service.StoreService;
import com.pfas.validation.StoreValidator;

import static com.pfas.util.UiUtils.showError;
import static com.pfas.util.UiUtils.showException;
import static com.pfas.util.UiUtils.onDialogSave;
import static com.pfas.util.UiUtils.confirmDelete;
import static com.pfas.util.UiUtils.configureTable;
import static com.pfas.util.UiUtils.configureMoneyColumn;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.List;
import java.math.BigDecimal;

/** Управляет товарами; DEBUG описывает загрузку таблицы, успех изменения фиксирует сервис. */
public class ProductController {

    /** Журнал событий этого класса. */
    private static final Logger LOGGER = LogManager.getLogger(ProductController.class);

    private final ProductService productService =
            new ProductService();
    private final StoreService storeService = new StoreService();

    private TableView<Product> productTable;

    /** Создаёт раздел; WARN фиксирует попытку изменения без выбранной строки. */
    public VBox createView() {
        VBox page = new VBox(15);
        page.setStyle("-fx-padding: 25;");

        Label title = new Label("Товары");
        title.getStyleClass().add("section-title");

        productTable = new TableView<>();

        TableColumn<Product, Integer> idColumn =
                new TableColumn<>("ID");

        idColumn.setCellValueFactory(data ->
                new ReadOnlyObjectWrapper<>(
                        data.getValue().getId()));

        TableColumn<Product, String> nameColumn =
                new TableColumn<>("Название");

        nameColumn.setCellValueFactory(data ->
                new ReadOnlyStringWrapper(
                        data.getValue().getName()));

        TableColumn<Product, BigDecimal> priceColumn =
                new TableColumn<>("Цена");

        priceColumn.setCellValueFactory(data ->
                new ReadOnlyObjectWrapper<>(
                        data.getValue().getRoundedPrice()));
        configureMoneyColumn(priceColumn);

        TableColumn<Product, Integer> quantityColumn =
                new TableColumn<>("Количество");

        quantityColumn.setCellValueFactory(data ->
                new ReadOnlyObjectWrapper<>(
                        data.getValue().getQuantity()));

        TableColumn<Product, String> storeColumn =
                new TableColumn<>("Магазин");

        storeColumn.setCellValueFactory(data -> {
            Store store = data.getValue().getStore();

            return new ReadOnlyStringWrapper(
                    store == null ? "Не указан" : store.toString());
        });

        productTable.getColumns().addAll(
                idColumn,
                nameColumn,
                priceColumn,
                quantityColumn,
                storeColumn
        );

        configureTable(productTable);

        Button add = new Button("Добавить");
        Button edit = new Button("Изменить");
        Button delete = new Button("Удалить");
        Button refresh = new Button("Обновить");
        Button savePdf = PdfSaveDialog.button("Сохранить прейскурант в PDF", PdfReport.PRICE_LIST);

        add.setOnAction(e -> showProductDialog(null));

        edit.setOnAction(e -> {
            Product selected = productTable
                    .getSelectionModel().getSelectedItem();

            if (selected == null) {
                LOGGER.warn("Изменение отклонено: выберите товар");
                showError("Выберите товар.");
                return;
            }

            showProductDialog(selected);
        });

        delete.setOnAction(e -> deleteProduct());
        refresh.setOnAction(e -> loadProducts());

        HBox buttons = new HBox(
                10, add, edit, delete, refresh, savePdf);

        page.getChildren().addAll(
                title,
                buttons,
                productTable
        );

        loadProducts();

        return page;
    }

    /** Пишет DEBUG о начале чтения и числе строк, помещённых в таблицу. */
    private void loadProducts() {
        LOGGER.debug("Начало загрузки списка товаров");
        try {
            List<Product> products =
                    productService.getAllProducts();

            productTable.getItems().setAll(products);
            LOGGER.debug("Список товаров загружен: строк={}", products.size());

        } catch (Exception e) {
            showException(e);
        }
    }

    private void showProductDialog(Product product) {
        Dialog<ButtonType> dialog = new Dialog<>();

        dialog.setTitle(product == null
                ? "Добавление товара"
                : "Изменение товара");

        TextField name = new TextField();
        TextField price = new TextField();
        TextField quantity = new TextField();
        ComboBox<Store> storeBox = new ComboBox<>();
        storeBox.setPromptText("Выберите магазин");
        storeBox.setMaxWidth(Double.MAX_VALUE);
        try {
            storeBox.getItems().setAll(storeService.getAllStores());
        } catch (RuntimeException e) {
            showException(e);
            return;
        }
        if (storeBox.getItems().isEmpty()) {
            showError("Сначала создайте магазин в разделе «Магазины».");
            return;
        }

        if (product != null) {
            name.setText(product.getName());

            price.setText(
                    String.valueOf(product.getPrice()));

            quantity.setText(
                    String.valueOf(product.getQuantity()));

            if (product.getStore() != null) {
                for (Store store : storeBox.getItems()) {
                    if (store.getId().equals(product.getStore().getId())) {
                        storeBox.setValue(store);
                        break;
                    }
                }
            }
        }

        VBox form = new VBox(
                10,
                new Label("Название:"), name,
                new Label("Цена:"), price,
                new Label("Количество:"), quantity,
                new Label("Магазин:"), storeBox
        );

        dialog.getDialogPane().setContent(form);

        dialog.getDialogPane().getButtonTypes().addAll(
                ButtonType.OK,
                ButtonType.CANCEL
        );

        onDialogSave(dialog, () -> {
            String productName = name.getText();

            double productPrice =
                    StoreValidator.parsePrice(price.getText());

            int productQuantity =
                    StoreValidator.parseQuantity(quantity.getText());

            Store selectedStore = storeBox.getValue();
            if (selectedStore == null) {
                throw new StoreException("Выберите магазин для товара.");
            }

            Integer productId = product == null
                    ? null
                    : product.getId();

            productService.saveProduct(
                    productId,
                    productName,
                    productPrice,
                    productQuantity,
                    selectedStore.getId()
            );
        });

        if (dialog.showAndWait().orElse(ButtonType.CANCEL)
                == ButtonType.OK) {
            loadProducts();
        }
    }

    /** Удаляет выбранную запись; WARN отмечает отказ, если строка не выбрана. */
    private void deleteProduct() {
        Product selected = productTable
                .getSelectionModel().getSelectedItem();

        if (selected == null) {
            LOGGER.warn("Удаление отклонено: выберите товар");
            showError("Выберите товар.");
            return;
        }

        if (!confirmDelete("товар", selected.getName())) {
            return;
        }

        try {
            productService.deleteProduct(
                    selected.getId());

            loadProducts();

        } catch (Exception e) {
            showException(e);
        }
    }
}
