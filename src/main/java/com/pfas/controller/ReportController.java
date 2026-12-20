
package com.pfas.controller;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.pfas.Product;
import com.pfas.Store;
import com.pfas.service.ReportService;
import com.pfas.service.PdfReport;
import static com.pfas.util.UiUtils.showError;
import static com.pfas.util.UiUtils.configureTable;
import static com.pfas.util.UiUtils.configureMoneyColumn;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.List;
import java.math.BigDecimal;

/**
 * Контроллер интерфейса формирования отчёта о товарах.
 *
 * Отображает таблицу товарных остатков,
 * общее количество товаров и суммарную стоимость остатков.
 */
public class ReportController {

    /** Журнал событий этого класса. */
    private static final Logger LOGGER = LogManager.getLogger(ReportController.class);

    /** Сервис для получения данных отчёта. */
    private final ReportService reportService =
            new ReportService();

    /** Таблица товарных остатков. */
    private TableView<Product> reportTable;

    /** Поле общего количества товаров. */
    private Label totalQuantityLabel;

    /** Поле общей стоимости товаров. */
    private Label totalValueLabel;

    /**
     * Создаёт графический интерфейс раздела отчётов.
     *
     * Формирует таблицу товаров, кнопку обновления
     * и поля итоговых показателей.
     *
     * @return контейнер VBox с интерфейсом отчёта
     */
    public VBox createView() {
        VBox page = new VBox(15);
        page.setStyle("-fx-padding: 25;");

        Label title = new Label("Отчёт о наличии товаров");
        title.getStyleClass().add("section-title");

        reportTable = new TableView<>();

        TableColumn<Product, String> nameColumn =
                new TableColumn<>("Товар");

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
                    store == null
                            ? "Не указан"
                            : store.getAddress());
        });

        TableColumn<Product, BigDecimal> totalColumn =
                new TableColumn<>("Стоимость остатка");

        totalColumn.setCellValueFactory(data -> {
            Product product = data.getValue();

            return new ReadOnlyObjectWrapper<>(
                    product.getStockValue());
        });
        configureMoneyColumn(totalColumn);

        reportTable.getColumns().addAll(
                nameColumn,
                priceColumn,
                quantityColumn,
                storeColumn,
                totalColumn
        );

        configureTable(reportTable);

        totalQuantityLabel = new Label();
        totalValueLabel = new Label();

        totalQuantityLabel.getStyleClass().add("section-title");
        totalValueLabel.getStyleClass().add("section-title");

        Button refresh = new Button("Обновить отчёт");
        refresh.setOnAction(e -> loadReport());

        Button savePdf = PdfSaveDialog.button("Сохранить отчёт в PDF", PdfReport.STOCK);

        page.getChildren().addAll(
                title,
                new HBox(10, refresh, savePdf),
                reportTable,
                totalQuantityLabel,
                totalValueLabel
        );

        loadReport();

        return page;
    }

    /**
     * Загружает данные отчёта и обновляет интерфейс.
     * При техническом сбое пишет ERROR с исключением, сохраняя текст сообщения пользователю.
     *
     * Заполняет таблицу товарами, вычисляет общее
     * количество и стоимость товарных остатков,
     * затем выводит результаты в элементы Label.
     */
    private void loadReport() {
        try {
            List<Product> products =
                    reportService.getReportProducts();

            reportTable.getItems().setAll(products);

            long totalQuantity =
                    reportService.getTotalQuantity(products);

            BigDecimal totalValue =
                    reportService.getTotalValue(products);

            totalQuantityLabel.setText(
                    "Всего единиц товаров: " + totalQuantity);

            totalValueLabel.setText("Общая стоимость остатков: " + ReportService.formatMoney(totalValue));

        } catch (Exception e) {
            LOGGER.error("Не удалось загрузить отчёт", e);
            showError(e.getMessage());
        }
    }
}
