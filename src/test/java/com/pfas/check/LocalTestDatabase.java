package com.pfas.check;

import com.pfas.HibernateConfig;
import com.pfas.FxApp;
import javafx.application.Application;
import javafx.stage.Stage;
import org.hibernate.engine.jdbc.connections.internal.DriverManagerConnectionProvider;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

/** Только для отдельного тестового JVM. Проверяет фактическую схему при каждой выдаче соединения. */
public final class LocalTestDatabase extends DriverManagerConnectionProvider {
    private static String schema;

    public static void connect(String name) {
        if (!name.matches("store_admin_test_[a-f0-9]{12}")) {
            throw new IllegalArgumentException("Нужна отдельная схема store_admin_test_ и 12 знаков hex.");
        }
        schema = name;
        System.setProperty("hibernate.connection.provider_class", LocalTestDatabase.class.getName());
        // Проверяем и фабрику приложения до первого действия в сервисе или форме.
        try (var session = HibernateConfig.getSessionFactory().openSession()) {
            session.doWork(LocalTestDatabase::verify);
        }
    }

    @Override
    public void configure(Map<String, Object> settings) {
        if (schema == null) {
            throw new IllegalStateException("Тестовая схема ещё не выбрана.");
        }
        var local = new HashMap<>(settings);
        String url = "jdbc:mysql://127.0.0.1:3306/" + schema;
        local.put("hibernate.connection.url", url);
        local.put("jakarta.persistence.jdbc.url", url);
        super.configure(local);
    }

    @Override
    public Connection getConnection() throws SQLException {
        Connection connection = super.getConnection();
        try {
            verify(connection);
            return connection;
        } catch (SQLException e) {
            super.closeConnection(connection);
            throw e;
        }
    }

    private static void verify(Connection connection) throws SQLException {
        try (var query = connection.createStatement();
             var row = query.executeQuery("select database(), @@port")) {
            if (!row.next() || !schema.equals(row.getString(1)) || row.getInt(2) != 3306) {
                throw new SQLException("Соединение указывает за пределы выбранной тестовой схемы.");
            }
        }
    }

    /** Запуск обычного JavaFX-интерфейса с той же проверкой каждого соединения. */
    public static void main(String[] args) {
        connect(args[0]);
        Application.launch(TestApp.class);
    }

    public static final class TestApp extends FxApp {
        @Override
        public void start(Stage stage) throws Exception {
            super.start(stage);
            stage.setTitle("Store Administrator — " + schema);
        }
    }
}
