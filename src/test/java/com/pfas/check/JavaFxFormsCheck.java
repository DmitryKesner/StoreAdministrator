package com.pfas.check;

import com.pfas.FxApp;
import com.pfas.HibernateConfig;
import com.pfas.Person;
import com.pfas.Product;
import com.pfas.Seller;
import com.pfas.Store;
import com.pfas.service.ProductService;
import com.pfas.service.SellerService;
import com.pfas.service.StoreService;
import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

/** Проверяет настоящие диалоги после StoreWorkflowCheck в той же тестовой схеме. */
public final class JavaFxFormsCheck {
    private final Stage stage = new Stage();
    private final SellerService sellers = new SellerService();
    private final StoreService stores = new StoreService();
    private final ProductService products = new ProductService();

    public static void main(String[] args) throws Exception {
        LocalTestDatabase.connect(args[0]);
        var result = new CompletableFuture<Void>();
        Platform.startup(() -> Platform.runLater(() -> {
            try {
                new JavaFxFormsCheck().run(args.length == 2 && "--empty".equals(args[1]));
                result.complete(null);
            } catch (Throwable failure) {
                result.completeExceptionally(failure);
            }
        }));
        try {
            result.get(60, TimeUnit.SECONDS);
            System.out.println("PASS: JavaFX forms.");
        } finally {
            Platform.exit();
            HibernateConfig.shutdown();
        }
    }

    private void run(boolean empty) throws Exception {
        // Запуск из FXML даёт те же кнопки и обработчики, что и обычный Main.
        new FxApp().start(stage);
        stage.setTitle("Проверка форм — " + stage.getTitle());
        if (empty) {
            assertTrue(stores.getAllPersons().isEmpty() && stores.getAllStores().isEmpty());
            checkEmptyDirectory("Магазины", "Продавцы");
            checkEmptyDirectory("Товары", "Магазины");
            stage.close();
            return;
        }
        button("Продавцы").fire();
        checkSeller();
        button("Магазины").fire();
        checkDirector();
        button("Товары").fire();
        checkProduct();
        stage.close();
    }

    private void checkEmptyDirectory(String section, String prerequisite) {
        button(section).fire();
        dialog("Ошибка", button("Добавить")::fire, error -> {
            assertTrue(error.getContentText().contains(prerequisite), error.getContentText());
            press(error, ButtonType.OK);
        });
    }

    private void checkSeller() {
        String fullName = "Мария Тестова";
        assertTrue(sellers.getAllSellers().stream().noneMatch(s -> fullName.equals(s.getFullName())));
        dialog("Добавление продавца", button("Добавить")::fire, pane -> {
            List<TextField> fields = fields(pane);
            fields.get(0).setText(fullName);
            TextField phone = fields.get(1);
            phone.appendText("+");
            phone.appendText("49 (30) 12-34");
            phone.selectRange(1, 3);
            phone.replaceSelection("44");
            assertEquals("+44 (30) 12-34", phone.getText());
            phone.appendText("7А");
            assertEquals("+44 (30) 12-34", phone.getText());
            phone.selectAll();
            phone.deletePreviousChar();
            assertEquals("", phone.getText());
            phone.replaceSelection("() -");
            rejected(pane, "цифр");
            assertEquals(fullName, fields.get(0).getText());
            assertEquals("() -", phone.getText());
            phone.setText("+44 (30) 12-34");
            press(pane, ButtonType.OK);
        });
        Seller saved = sellers.getAllSellers().stream().filter(s -> fullName.equals(s.getFullName()))
                .findFirst().orElseThrow();
        assertEquals("+44 (30) 12-34", saved.getPhone());
        selectRow(Seller.class, s -> saved.getId().equals(s.getId()));
        dialog("Изменение продавца", button("Изменить")::fire, pane -> {
            List<TextField> fields = fields(pane);
            assertEquals(saved.getPhone(), fields.get(1).getText());
            fields.get(0).setText("Я".repeat(101));
            rejected(pane, "100");
            assertEquals(101, fields.get(0).getLength());
            press(pane, ButtonType.CANCEL);
        });
        assertTrue(sellers.getAllSellers().stream().anyMatch(s -> fullName.equals(s.getFullName())));
    }

    private void checkDirector() {
        int before = stores.getAllStores().size();
        dialog("Добавление магазина", button("Добавить")::fire, pane -> {
            List<TextField> fields = fields(pane);
            fields.get(0).setText("Лесная, 1");
            fields.get(1).setText("Чай");
            rejected(pane, "директора");
            assertEquals("Лесная, 1", fields.get(0).getText());
            ComboBox<?> directors = (ComboBox<?>) pane.getContent().lookup(".combo-box");
            directors.getSelectionModel().selectFirst();
            assertInstanceOf(Person.class, directors.getValue());
            fields.get(0).setText("А".repeat(201));
            rejected(pane, "200");
            assertEquals(201, fields.get(0).getLength());
            press(pane, ButtonType.CANCEL);
        });
        assertEquals(before, stores.getAllStores().size());
    }

    private void checkProduct() {
        String name = "Книга для проверки формы";
        List<Store> choices = stores.getAllStores();
        assertEquals(2, choices.size());
        assertTrue(products.getAllProducts().stream().noneMatch(p -> name.equals(p.getName())));
        String oldAddress = "Временный магазин для проверки формы";
        stores.saveStore(null, oldAddress, "Книги", choices.get(0).getDirector().getId());
        int oldId = stores.getAllStores().stream().filter(s -> oldAddress.equals(s.getAddress()))
                .findFirst().orElseThrow().getId();
        dialog("Добавление товара", button("Добавить")::fire, pane -> {
            List<TextField> fields = fields(pane);
            fields.get(0).setText(name);
            fields.get(1).setText("1,005");
            fields.get(2).setText("3");
            rejected(pane, "магазин");
            selectStore(pane, oldId);
            stores.deleteStore(oldId);
            rejected(pane, "больше не существует");
            assertEquals(name, fields.get(0).getText());
            selectStore(pane, choices.get(0).getId());
            press(pane, ButtonType.OK);
        });
        Product added = products.getAllProducts().stream().filter(p -> name.equals(p.getName()))
                .findFirst().orElseThrow();
        assertEquals(choices.get(0).getId(), added.getStore().getId());
        selectRow(Product.class, p -> added.getId().equals(p.getId()));
        dialog("Изменение товара", button("Изменить")::fire, pane -> {
            ComboBox<?> box = (ComboBox<?>) pane.getContent().lookup(".combo-box");
            assertEquals(added.getStore().getId(), ((Store) box.getValue()).getId());
            selectStore(pane, choices.get(1).getId());
            press(pane, ButtonType.OK);
        });
        Product moved = products.getAllProducts().stream().filter(p -> added.getId().equals(p.getId()))
                .findFirst().orElseThrow();
        assertEquals(choices.get(1).getId(), moved.getStore().getId());
    }

    private static void selectStore(DialogPane pane, int id) {
        ComboBox<?> box = (ComboBox<?>) pane.getContent().lookup(".combo-box");
        for (int i = 0; i < box.getItems().size(); i++) {
            if (((Store) box.getItems().get(i)).getId() == id) {
                box.getSelectionModel().select(i);
                return;
            }
        }
        fail("Магазин отсутствует в списке: " + id);
    }

    private static List<TextField> fields(DialogPane pane) {
        return ((Parent) pane.getContent()).getChildrenUnmodifiable().stream()
                .filter(TextField.class::isInstance).map(TextField.class::cast).toList();
    }

    private Button button(String text) {
        return stage.getScene().getRoot().lookupAll(".button").stream().filter(Button.class::isInstance)
                .map(Button.class::cast).filter(b -> text.equals(b.getText())).findFirst().orElseThrow();
    }

    private <T> void selectRow(Class<T> type, Predicate<T> matches) {
        TableView<?> table = (TableView<?>) stage.getScene().getRoot().lookup(".table-view");
        for (int i = 0; i < table.getItems().size(); i++) {
            if (matches.test(type.cast(table.getItems().get(i)))) {
                table.getSelectionModel().select(i);
                return;
            }
        }
        fail("Запись отсутствует в таблице.");
    }

    private static void press(DialogPane pane, ButtonType type) {
        ((Button) pane.lookupButton(type)).fire();
    }

    private static void rejected(DialogPane form, String message) {
        dialog("Ошибка", () -> press(form, ButtonType.OK), error -> {
            assertTrue(error.getContentText().contains(message), error.getContentText());
            press(error, ButtonType.OK);
        });
        assertTrue(form.getScene().getWindow().isShowing());
    }

    /** showAndWait запускает вложенный цикл JavaFX, в котором уже доступна форма. */
    private static void dialog(String title, Runnable open, Consumer<DialogPane> edit) {
        var checked = new CompletableFuture<Void>();
        Platform.runLater(() -> {
            try {
                Stage dialog = Window.getWindows().stream().filter(Stage.class::isInstance)
                        .map(Stage.class::cast).filter(s -> title.equals(s.getTitle())).findFirst().orElseThrow();
                edit.accept((DialogPane) dialog.getScene().getRoot());
                checked.complete(null);
            } catch (Throwable e) {
                checked.completeExceptionally(e);
                for (Window window : List.copyOf(Window.getWindows())) {
                    if (window.getScene().getRoot() instanceof DialogPane) window.hide();
                }
            }
        });
        open.run();
        assertTrue(checked.isDone(), "Диалог не открылся: " + title);
        checked.join();
    }
}
