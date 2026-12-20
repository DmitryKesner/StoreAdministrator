
package com.pfas;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.pfas.controller.DashboardController;
import com.pfas.controller.ProductController;
import com.pfas.controller.SellerController;
import com.pfas.controller.StoreController;
import com.pfas.controller.ReportController;
import com.pfas.service.XmlExchangeService;
import com.pfas.xml.StoreSnapshot;

import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

import static com.pfas.util.UiUtils.showException;

/**
 * Контроллер главного окна приложения.
 * Открытие разделов фиксируется на INFO после установки представления;
 * DEBUG различает чтение XML, подтверждение и отмену, успех импорта пишет сервис.
 *
 * Управляет переключением между разделами интерфейса:
 * главная страница, товары, продавцы, магазины и отчёт.
 *
 * Элементы интерфейса связываются с контроллером
 * через аннотации FXML.
 */
public class MainController {

    /** Журнал событий этого класса. */
    private static final Logger LOGGER = LogManager.getLogger(MainController.class);

    private final XmlExchangeService xmlExchange = new XmlExchangeService();

    /** Область главного окна для отображения разделов. */
    @FXML
    private StackPane contentArea;

    /** Контейнер главной страницы приложения. */
    @FXML
    private VBox dashboard;

    /** Поле для отображения количества товаров. */
    @FXML
    private Label productsCountLabel;

    /** Поле для отображения количества продавцов. */
    @FXML
    private Label sellersCountLabel;

    /** Поле для отображения количества магазинов. */
    @FXML
    private Label storesCountLabel;

    /** Контроллер статистики главной страницы. */
    private DashboardController dashboardController;

    /**
     * Инициализирует элементы главного окна после загрузки FXML.
     *
     * Создаёт контроллер главной страницы и обновляет
     * статистические показатели.
     */
    @FXML
    private void initialize() {
        dashboardController = new DashboardController(
                productsCountLabel,
                sellersCountLabel,
                storesCountLabel
        );

        dashboardController.updateStatistics();
    }

    /**
     * Отображает главную страницу приложения.
     * После установки представления пишет INFO об открытии раздела.
     *
     * Помещает панель статистики в центральную область
     * и обновляет значения показателей.
     */
    @FXML
    private void showDashboard() {
        contentArea.getChildren().setAll(dashboard);
        dashboardController.updateStatistics();
        LOGGER.info("Открыт раздел: Главная");
    }

    /**
     * Отображает раздел управления товарами.
     * После установки представления пишет INFO об открытии раздела.
     *
     * Создаёт интерфейс раздела товаров и помещает
     * его в центральную область главного окна.
     */
    @FXML
    private void showProducts() {
        ProductController controller = new ProductController();
        contentArea.getChildren().setAll(controller.createView());
        LOGGER.info("Открыт раздел: Товары");
    }

    /**
     * Отображает раздел управления продавцами.
     * После установки представления пишет INFO об открытии раздела.
     */
    @FXML
    private void showSellers() {
        SellerController controller = new SellerController();
        contentArea.getChildren().setAll(controller.createView());
        LOGGER.info("Открыт раздел: Продавцы");
    }

    /**
     * Отображает раздел управления магазинами.
     * После установки представления пишет INFO об открытии раздела.
     */
    @FXML
    private void showStore() {
        StoreController controller = new StoreController();
        contentArea.getChildren().setAll(controller.createView());
        LOGGER.info("Открыт раздел: Магазины");
    }

    /**
     * Отображает раздел формирования отчёта о товарах.
     * После установки представления пишет INFO об открытии раздела.
     */
    @FXML
    private void showReport() {
        ReportController controller = new ReportController();
        contentArea.getChildren().setAll(controller.createView());
        LOGGER.info("Открыт раздел: Отчёт");
    }

    @FXML
    private void exportXml() {
        FileChooser chooser = xmlChooser("Экспорт XML");
        chooser.setInitialFileName("store.xml");
        File file = chooser.showSaveDialog(contentArea.getScene().getWindow());
        if (file == null) {
            return;
        }
        try {
            Path destination = file.toPath();
            boolean replace = Files.exists(destination);
            if (replace && !confirm("Замена XML-файла", "Заменить файл " + file.getName() + "?")) {
                return;
            }
            xmlExchange.exportXml(destination, replace);
            showInformation("Экспорт XML", "Данные сохранены в " + destination.toAbsolutePath());
        } catch (RuntimeException e) {
            showException(e);
        }
    }

    @FXML
    private void importXml() {
        File file = xmlChooser("Импорт XML").showOpenDialog(contentArea.getScene().getWindow());
        if (file != null) {
            importSelectedXml(file.toPath());
        }
    }

    /** Читает XML до подтверждения; DEBUG отмечает отмену и согласие, но не успех импорта. */
    private void importSelectedXml(Path source) {
        try {
            StoreSnapshot snapshot = xmlExchange.readImport(source);
            String summary = "Людей: " + snapshot.persons().size()
                    + ", магазинов: " + snapshot.stores().size()
                    + ", товаров: " + snapshot.products().size() + ".";
            if (!confirm("Полная замена данных",
                    "Текущие люди, магазины и товары будут удалены и заменены данными из файла. "
                            + "Пустой раздел очистит соответствующие данные. "
                            + "Записям будут выданы новые идентификаторы.\n\n"
                            + summary + "\n\nПеред заменой будет создана новая резервная копия. "
                            + "Продолжить и выбрать папку для неё?")) {
                LOGGER.debug("Импорт XML отменён на подтверждении: {}", source);
                return;
            }

            LOGGER.debug("Замена данных из XML подтверждена: {}", source);
            DirectoryChooser chooser = new DirectoryChooser();
            chooser.setTitle("Папка для резервной копии");
            File directory = chooser.showDialog(contentArea.getScene().getWindow());
            if (directory == null) {
                LOGGER.debug("Импорт XML отменён при выборе каталога резервной копии");
                return;
            }
            Path backup = xmlExchange.replaceFromSnapshot(snapshot, directory.toPath());
            showDashboard();
            showInformation("Импорт XML", "Данные заменены. Резервная копия: " + backup.toAbsolutePath());
        } catch (RuntimeException e) {
            showException(e);
        }
    }

    private static FileChooser xmlChooser(String title) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(title);
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("XML (*.xml)", "*.xml"));
        return chooser;
    }

    private boolean confirm(String title, String message) {
        Alert alert = xmlAlert(Alert.AlertType.CONFIRMATION, title, message);
        alert.getButtonTypes().setAll(ButtonType.YES, ButtonType.NO);
        ((Button) alert.getDialogPane().lookupButton(ButtonType.YES)).setDefaultButton(false);
        ((Button) alert.getDialogPane().lookupButton(ButtonType.NO)).setDefaultButton(true);
        return alert.showAndWait().orElse(ButtonType.NO) == ButtonType.YES;
    }

    private void showInformation(String title, String message) {
        xmlAlert(Alert.AlertType.INFORMATION, title, message).showAndWait();
    }

    private Alert xmlAlert(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.initOwner(contentArea.getScene().getWindow());
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        return alert;
    }

    /**
     * Завершает работу с базой данных при закрытии приложения.
     *
     * Закрывает фабрику сессий Hibernate, если она ещё открыта.
     */
    public void shutdown() {
        HibernateConfig.shutdown();
    }
}
