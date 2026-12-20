package com.pfas.service;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.pfas.HibernateConfig;
import com.pfas.Seller;
import com.pfas.Store;
import com.pfas.exception.StoreException;
import com.pfas.validation.StoreValidator;
import jakarta.persistence.LockModeType;
import org.hibernate.Session;
import org.hibernate.Transaction;

import java.util.List;
import java.util.stream.Collectors;

/** Сервис операций БД. INFO фиксирует изменения только после успешного commit. */
public class SellerService {

    /** Журнал событий этого класса. */
    private static final Logger LOGGER = LogManager.getLogger(SellerService.class);

    public List<Seller> getAllSellers() {
        try (Session session =
                     HibernateConfig.getSessionFactory().openSession()) {

            return session.createQuery(
                    "from Seller", Seller.class
            ).getResultList();
        }
    }

    /**
     * Сохраняет сущность; после commit пишет одну запись INFO о добавлении или изменении.
     * Ошибки передаются обработчику интерфейса без записи об успехе.
     */
    public void saveSeller(
            Integer sellerId,
            String name,
            String phone) {

        StoreValidator.validateSeller(name, phone);

        if (sellerId != null) {
            StoreValidator.validateId(
                    sellerId, "ID продавца");
        }

        try (Session session =
                     HibernateConfig.getSessionFactory().openSession()) {

            Transaction transaction = session.beginTransaction();

            try {
                Seller seller;

                if (sellerId == null) {
                    seller = new Seller();

                } else {
                    seller = session.find(
                            Seller.class, sellerId);

                    if (seller == null) {
                        throw new StoreException(
                                "Продавец не найден.");
                    }
                }

                seller.setFullName(name.trim());
                seller.setPhone(phone.trim());

                if (sellerId == null) {
                    session.persist(seller);
                }

                transaction.commit();
                LOGGER.info("Продавец {}: ID={}", sellerId == null ? "добавлен" : "изменён", seller.getId());

            } catch (RuntimeException e) {
                rollback(transaction, e);
                throw e;
            }
        }
    }

    /** Удаляет сущность; INFO подтверждает только успешно зафиксированную транзакцию. */
    public void deleteSeller(int sellerId) {
        StoreValidator.validateId(
                sellerId, "ID продавца");

        try (Session session =
                     HibernateConfig.getSessionFactory().openSession()) {

            Transaction transaction = session.beginTransaction();

            try {
                Seller seller = session.find(
                        Seller.class, sellerId, LockModeType.PESSIMISTIC_WRITE);

                if (seller == null) {
                    throw new StoreException(
                            "Продавец не найден.");
                }

                List<Store> stores = session.createQuery(
                        "from Store s where s.director.id = :id order by s.id", Store.class)
                        .setParameter("id", sellerId).getResultList();
                if (!stores.isEmpty()) {
                    String list = stores.stream().map(Store::toString).collect(Collectors.joining("; "));
                    throw new StoreException("Сначала выберите другого директора для магазинов: " + list + ".");
                }

                session.remove(seller);
                transaction.commit();
                LOGGER.info("Продавец удалён: ID={}", sellerId);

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
