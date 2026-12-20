
package com.pfas;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

/**
 * Главный класс графического приложения "Администратор магазина".
 *
 * Отвечает за запуск JavaFX, загрузку интерфейса из FXML-файла,
 * создание главного окна и завершение работы приложения.
 */
public class FxApp extends Application {

    /** Журнал событий этого класса. */
    private static final Logger LOGGER = LogManager.getLogger(FxApp.class);

    private MainController controller;

    /**
     * Создаёт и отображает главное окно приложения.
     * INFO отмечает начало запуска и готовность окна; ERROR сохраняет сбой запуска со стеком.
     *
     * Загружает разметку main-view.fxml, получает контроллер,
     * создаёт сцену и устанавливает минимальные размеры окна.
     *
     * @param stage главное окно JavaFX
     * @throws Exception если произошла ошибка загрузки интерфейса
     */
    @Override
    public void start(Stage stage) throws Exception {
        LOGGER.info("Запуск приложения");
        try {
        FXMLLoader loader = new FXMLLoader(
                getClass().getResource("/com/pfas/main-view.fxml")
        );

        Parent root = loader.load();
        controller = loader.getController();

        Scene scene = new Scene(root);

        stage.setTitle("Store Administrator");
        stage.setScene(scene);
        stage.setMinWidth(900);
        stage.setMinHeight(600);
        stage.show();
        LOGGER.info("Приложение запущено");
        } catch (Exception | LinkageError e) {
            LOGGER.error("Не удалось запустить приложение", e);
            throw e;
        }
    }

    /**
     * Выполняет действия при закрытии приложения.
     * INFO подтверждает завершение после закрытия ресурсов; ERROR сохраняет причину сбоя.
     *
     * Вызывает метод завершения работы главного контроллера,
     * если контроллер был создан.
     */
    @Override
    public void stop() {
        try {
            if (controller != null) {
                controller.shutdown();
            }
            LOGGER.info("Приложение завершено");
        } catch (RuntimeException e) {
            LOGGER.error("Ошибка завершения приложения", e);
            throw e;
        }
    }

    /**
     * Точка входа в приложение.
     *
     * @param args аргументы командной строки
     */
    public static void main(String[] args) {
        launch(args);
    }
}
