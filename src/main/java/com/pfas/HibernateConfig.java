package com.pfas;

import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;

public class HibernateConfig {

    private static SessionFactory sessionFactory;

    /**
     * Возвращает общую фабрику, создавая её при первом обращении.
     *
     * @return фабрика сессий приложения
     */
    public static synchronized SessionFactory getSessionFactory() {
        if (sessionFactory == null) {
            sessionFactory = buildSessionFactory();
        }
        return sessionFactory;
    }

    /** Закрывает фабрику при завершении приложения, если она была создана. */
    public static synchronized void shutdown() {
        if (sessionFactory != null && !sessionFactory.isClosed()) {
            sessionFactory.close();
        }
    }

    private static SessionFactory buildSessionFactory() {
        Configuration configuration = new Configuration();

        configuration.setProperty("hibernate.connection.driver_class",
                "com.mysql.cj.jdbc.Driver");

        configuration.setProperty("hibernate.connection.url",
                "jdbc:mysql://localhost:3306/store_admin");

        configuration.setProperty("hibernate.connection.username",
                "root");

        configuration.setProperty("hibernate.connection.password",
                "123456");

        configuration.setProperty("hibernate.hbm2ddl.auto",
                "validate");

        // SQL не выводится напрямую; уровни библиотек задаёт log4j2.properties.
        configuration.setProperty("hibernate.show_sql",
                "false");

        configuration.addAnnotatedClass(Person.class);
        configuration.addAnnotatedClass(Admin.class);
        configuration.addAnnotatedClass(Seller.class);
        configuration.addAnnotatedClass(Store.class);
        configuration.addAnnotatedClass(Product.class);

        return configuration.buildSessionFactory();
    }
}
