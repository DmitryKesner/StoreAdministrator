package com.pfas.service;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.pfas.HibernateConfig;
import com.pfas.Person;
import com.pfas.Store;
import com.pfas.exception.StoreException;
import com.pfas.validation.StoreValidator;
import jakarta.persistence.LockModeType;
import org.hibernate.Session;
import org.hibernate.Transaction;

import java.util.List;

/** Сервис операций БД. INFO фиксирует изменения только после успешного commit. */
public class StoreService {

    /** Журнал событий этого класса. */
    private static final Logger LOGGER = LogManager.getLogger(StoreService.class);

    public List<Store> getAllStores() {
        try (Session session =
                     HibernateConfig.getSessionFactory().openSession()) {

            return session.createQuery(
                    "select s from Store s left join fetch s.director",
                    Store.class
            ).getResultList();
        }
    }

    public List<Person> getAllPersons() {
        try (Session session =
                     HibernateConfig.getSessionFactory().openSession()) {

            return session.createQuery(
                    "from Person", Person.class
            ).getResultList();
        }
    }

    /**
     * Сохраняет сущность; после commit пишет одну запись INFO о добавлении или изменении.
     * Ошибки передаются обработчику интерфейса без записи об успехе.
     */
    public void saveStore(
            Integer storeId,
            String address,
            String specialization,
            Integer directorId) {

        StoreValidator.validateStore(address, specialization);

        if (storeId != null) {
            StoreValidator.validateId(
                    storeId, "ID магазина");
        }

        StoreValidator.validateDirector(directorId);

        try (Session session =
                     HibernateConfig.getSessionFactory().openSession()) {

            Transaction transaction = session.beginTransaction();

            try {
                Store store;

                if (storeId == null) {
                    store = new Store();

                } else {
                    store = session.find(Store.class, storeId);

                    if (store == null) {
                        throw new StoreException(
                                "Магазин не найден.");
                    }
                }

                Person director = session.find(Person.class, directorId, LockModeType.PESSIMISTIC_READ);
                if (director == null) {
                    throw new StoreException("Выбранный директор больше не существует. Выберите другого человека.");
                }

                store.setAddress(address.trim());
                store.setSpecialization(specialization.trim());
                store.setDirector(director);

                if (storeId == null) {
                    session.persist(store);
                }

                transaction.commit();
                LOGGER.info("Магазин {}: ID={}", storeId == null ? "добавлен" : "изменён", store.getId());

            } catch (RuntimeException e) {
                rollback(transaction, e);
                throw e;
            }
        }
    }

    /** Удаляет сущность; INFO подтверждает только успешно зафиксированную транзакцию. */
    public void deleteStore(int storeId) {
        StoreValidator.validateId(storeId, "ID магазина");

        try (Session session =
                     HibernateConfig.getSessionFactory().openSession()) {

            Transaction transaction = session.beginTransaction();

            try {
                Store store = session.find(
                        Store.class, storeId);

                if (store == null) {
                    throw new StoreException(
                            "Магазин не найден.");
                }

                Long productCount = session.createQuery(
                        "select count(p) from Product p " +
                                "where p.store.id = :storeId",
                        Long.class
                ).setParameter(
                        "storeId", storeId
                ).getSingleResult();

                if (productCount > 0) {
                    throw new StoreException(
                            "Нельзя удалить магазин, " +
                                    "в котором есть товары. " +
                                    "Сначала удалите или перенесите его товары.");
                }

                session.remove(store);
                transaction.commit();
                LOGGER.info("Магазин удалён: ID={}", storeId);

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
