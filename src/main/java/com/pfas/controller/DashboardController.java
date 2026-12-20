
package com.pfas.controller;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.pfas.service.DashboardService;
import static com.pfas.util.UiUtils.showError;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;

/**
 * Контроллер главной страницы приложения.
 *
 * Отвечает за отображение статистической информации:
 * количества товаров, продавцов и магазинов.
 */
public class DashboardController {

    /** Журнал событий этого класса. */
    private static final Logger LOGGER = LogManager.getLogger(DashboardController.class);

    /** Сервис для получения статистических данных. */
    private final DashboardService dashboardService =
            new DashboardService();

    /** Поле количества товаров. */
    private final Label productsCountLabel;

    /** Поле количества продавцов. */
    private final Label sellersCountLabel;

    /** Поле количества магазинов. */
    private final Label storesCountLabel;

    /**
     * Создаёт контроллер главной страницы.
     *
     * @param productsCountLabel поле для количества товаров
     * @param sellersCountLabel поле для количества продавцов
     * @param storesCountLabel поле для количества магазинов
     */
    public DashboardController(Label productsCountLabel,
                               Label sellersCountLabel,
                               Label storesCountLabel) {

        this.productsCountLabel = productsCountLabel;
        this.sellersCountLabel = sellersCountLabel;
        this.storesCountLabel = storesCountLabel;
    }

    /**
     * Обновляет статистику на главной странице.
     * При техническом сбое пишет ERROR с исключением, сохраняя текст сообщения пользователю.
     *
     * Получает количество товаров, продавцов и магазинов
     * через сервис и выводит значения в элементы Label.
     *
     * При возникновении ошибки показывает сообщение пользователю.
     */
    public void updateStatistics() {
        try {
            long productsCount =
                    dashboardService.getProductsCount();

            long sellersCount =
                    dashboardService.getSellersCount();

            long storesCount =
                    dashboardService.getStoresCount();

            productsCountLabel.setText(
                    String.valueOf(productsCount));

            sellersCountLabel.setText(
                    String.valueOf(sellersCount));

            storesCountLabel.setText(
                    String.valueOf(storesCount));

        } catch (Exception e) {
            LOGGER.error("Не удалось обновить статистику", e);
            showError(e.getMessage());
        }
    }
}
