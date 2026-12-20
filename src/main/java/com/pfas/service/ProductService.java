package com.pfas.service;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.pfas.HibernateConfig;
import com.pfas.Product;
import com.pfas.Store;
import com.pfas.exception.StoreException;
import com.pfas.validation.StoreValidator;
import jakarta.persistence.LockModeType;
import org.hibernate.Session;
import org.hibernate.Transaction;

import java.util.List;

/** Сервис операций БД. INFO фиксирует изменения только после успешного commit. */
public class ProductService {

    /** Журнал событий этого класса. */
    private static final Logger LOGGER = LogManager.getLogger(ProductService.class);

    public List<Product> getAllProducts() {
        try (Session session =
                     HibernateConfig.getSessionFactory().openSession()) {

            return session.createQuery(
                    "select p from Product p left join fetch p.store",
                    Product.class
            ).getResultList();
        }
    }

    /**
     * Сохраняет сущность; после commit пишет одну запись INFO о добавлении или изменении.
     * Ошибки передаются обработчику интерфейса без записи об успехе.
     */
    public void saveProduct(
            Integer productId,
            String name,
            double price,
            int quantity,
            int storeId) {

        StoreValidator.validateProduct(
                name, price, quantity, storeId);

        if (productId != null) {
            StoreValidator.validateId(productId, "ID товара");
        }

        try (Session session =
                     HibernateConfig.getSessionFactory().openSession()) {

            Transaction transaction = session.beginTransaction();

            try {
                Store store = session.find(Store.class, storeId, LockModeType.PESSIMISTIC_READ);

                if (store == null) {
                    throw new StoreException(
                            "Выбранный магазин больше не существует. Выберите другой магазин.");
                }

                Product product;

                if (productId == null) {
                    product = new Product();

                } else {
                    product = session.find(
                            Product.class, productId);

                    if (product == null) {
                        throw new StoreException(
                                "Товар не найден.");
                    }
                }

                product.setName(name.trim());
                product.setPrice(price);
                product.setQuantity(quantity);
                product.setStore(store);

                if (productId == null) {
                    session.persist(product);
                }

                transaction.commit();
                LOGGER.info("Товар {}: ID={}", productId == null ? "добавлен" : "изменён", product.getId());

            } catch (RuntimeException e) {
                rollback(transaction, e);
                throw e;
            }
        }
    }

    /** Удаляет сущность; INFO подтверждает только успешно зафиксированную транзакцию. */
    public void deleteProduct(int productId) {
        StoreValidator.validateId(productId, "ID товара");

        try (Session session =
                     HibernateConfig.getSessionFactory().openSession()) {

            Transaction transaction = session.beginTransaction();

            try {
                Product product = session.find(
                        Product.class, productId);

                if (product == null) {
                    throw new StoreException(
                            "Товар не найден.");
                }

                session.remove(product);
                transaction.commit();
                LOGGER.info("Товар удалён: ID={}", productId);

            } catch (RuntimeException e) {
                rollback(transaction, e);
                throw e;
            }
        }
    }

    private void rollback(
            Transaction transaction,
            RuntimeException originalError) {

        if (transaction != null && transaction.isActive()) {
            try {
                transaction.rollback();

            } catch (RuntimeException e) {
                originalError.addSuppressed(e);
            }
        }
    }
}
