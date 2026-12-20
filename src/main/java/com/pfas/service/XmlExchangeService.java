package com.pfas.service;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.pfas.Admin;
import com.pfas.HibernateConfig;
import com.pfas.Person;
import com.pfas.Product;
import com.pfas.Seller;
import com.pfas.Store;
import com.pfas.exception.StoreException;
import com.pfas.xml.StoreSnapshot;
import com.pfas.xml.StoreSnapshot.PersonRow;
import com.pfas.xml.StoreSnapshot.PersonType;
import com.pfas.xml.StoreSnapshot.ProductRow;
import com.pfas.xml.StoreSnapshot.StoreRow;
import com.pfas.xml.StoreXmlCodec;
import org.hibernate.LockMode;
import org.hibernate.Session;
import org.hibernate.Transaction;

import java.nio.file.Path;
import java.sql.Connection;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Экспортирует данные Hibernate и заменяет их проверенным XML-снимком.
 * INFO подтверждает запись XML или commit импорта; DEBUG описывает чтение до подтверждения. */
public final class XmlExchangeService {

    /** Журнал событий этого класса. */
    private static final Logger LOGGER = LogManager.getLogger(XmlExchangeService.class);

    private final StoreXmlCodec codec = new StoreXmlCodec();

    /**
     * Экспортирует согласованный снимок текущих данных; INFO пишется после записи файла.
     *
     * @param destination конечный XML-файл
     * @param replace разрешение заменить существующий файл
     * @throws StoreException если снимок не удалось получить или записать
     */
    public void exportXml(Path destination, boolean replace) {
        StoreSnapshot snapshot;
        try (Session session = HibernateConfig.getSessionFactory().openSession()) {
            Transaction transaction = session.beginTransaction();
            try {
                requireSnapshotIsolation(session);
                snapshot = readSnapshot(session, LockMode.NONE);
                transaction.commit();
            } catch (RuntimeException e) {
                rollback(transaction, e);
                throw e;
            }
        }
        codec.write(snapshot, destination, replace);
        LOGGER.info("Экспорт XML завершён: {}", destination.toAbsolutePath());
    }

    /**
     * Загружает и проверяет XML до подтверждения замены данных.
     * DEBUG отмечает начало чтения и размеры проверенного снимка, но не успешный импорт.
     *
     * @param source исходный XML-файл
     * @return проверенный снимок
     * @throws StoreException если файл не прошёл проверку
     */
    public StoreSnapshot readImport(Path source) {
        LOGGER.debug("Чтение XML для импорта: {}", source);
        StoreSnapshot snapshot = codec.read(source);
        LOGGER.debug("XML прочитан и проверен: людей={}, магазинов={}, товаров={}",
                snapshot.persons().size(), snapshot.stores().size(), snapshot.products().size());
        return snapshot;
    }

    /**
     * Создаёт резервную копию и заменяет данные одной транзакцией.
     * Вызывающий код должен получить явное согласие пользователя.
     * Только после commit пишет единственную запись INFO об успешном импорте.
     *
     * @param snapshot снимок для импорта
     * @param backupDirectory каталог для нового резервного файла
     * @return путь к резервной копии
     * @throws StoreException если проверка, резервное копирование или замена невозможны
     */
    public Path replaceFromSnapshot(StoreSnapshot snapshot, Path backupDirectory) {
        codec.validate(snapshot);
        Path backup = backupDirectory.resolve("store-backup-" + UUID.randomUUID() + ".xml");

        try (Session session = HibernateConfig.getSessionFactory().openSession()) {
            Transaction transaction = session.beginTransaction();
            boolean backupCreated = false;
            try {
                requireSnapshotIsolation(session);
                // Полные блокирующие чтения удерживают строки и интервалы ключей
                // до фиксации, в том числе для таблиц без записей.
                StoreSnapshot before = readSnapshot(session, LockMode.PESSIMISTIC_WRITE);
                requireSafeReplacement(session, snapshot);
                try {
                    codec.write(before, backup, false);
                    backupCreated = true;
                } catch (StoreException e) {
                    throw new StoreException("Не удалось создать пригодную для импорта резервную копию. "
                            + "Замена отменена. " + e.getMessage(), e);
                }

                session.clear();
                session.createMutationQuery("delete from Product").executeUpdate();
                session.createMutationQuery("delete from Store").executeUpdate();
                session.createMutationQuery("delete from Person").executeUpdate();
                restore(session, snapshot);
                transaction.commit();
                LOGGER.info("Импорт XML завершён: людей={}, магазинов={}, товаров={}; резервная копия={}",
                        snapshot.persons().size(), snapshot.stores().size(), snapshot.products().size(),
                        backup.toAbsolutePath());
                return backup;
            } catch (RuntimeException e) {
                rollback(transaction, e);
                if (backupCreated) {
                    throw new StoreException("Не удалось завершить замену данных. Резервная копия: "
                            + backup.toAbsolutePath(), e);
                }
                throw e;
            }
        }
    }

    private static StoreSnapshot readSnapshot(Session session, LockMode lockMode) {
        var persons = session.createSelectionQuery("from Person p order by p.id", Person.class)
                .setHibernateLockMode(lockMode)
                .getResultList().stream()
                .map(person -> new PersonRow(person.getId(), personType(person),
                        person.getFullName(), person.getPhone()))
                .toList();
        var stores = session.createSelectionQuery("from Store s order by s.id", Store.class)
                .setHibernateLockMode(lockMode)
                .getResultList().stream()
                .map(store -> new StoreRow(store.getId(), store.getAddress(), store.getSpecialization(),
                        store.getDirector() == null ? null : store.getDirector().getId()))
                .toList();
        var products = session.createSelectionQuery("from Product p order by p.id", Product.class)
                .setHibernateLockMode(lockMode)
                .getResultList().stream()
                .map(product -> {
                    if (product.getStore() == null) {
                        throw new StoreException("У товара с ID " + product.getId()
                                + " отсутствует магазин. Полный XML-снимок создать нельзя.");
                    }
                    return new ProductRow(product.getId(), product.getName(), product.getPrice(),
                            product.getQuantity(), product.getStore().getId());
                })
                .toList();
        return new StoreSnapshot(persons, stores, products);
    }

    private static PersonType personType(Person person) {
        if (person instanceof Admin) {
            return PersonType.ADMIN;
        }
        if (person instanceof Seller) {
            return PersonType.SELLER;
        }
        return PersonType.PERSON;
    }

    private static void restore(Session session, StoreSnapshot snapshot) {
        Map<Integer, Person> persons = new HashMap<>();
        for (PersonRow row : snapshot.persons()) {
            Person person = switch (row.type()) {
                case PERSON -> new Person(row.fullName(), row.phone());
                case ADMIN -> new Admin(row.fullName(), row.phone());
                case SELLER -> new Seller(row.fullName(), row.phone());
            };
            session.persist(person);
            persons.put(row.id(), person);
        }

        Map<Integer, Store> stores = new HashMap<>();
        for (StoreRow row : snapshot.stores()) {
            Person director = row.directorRef() == null ? null : persons.get(row.directorRef());
            Store store = new Store(row.address(), row.specialization(), director);
            session.persist(store);
            stores.put(row.id(), store);
        }

        for (ProductRow row : snapshot.products()) {
            session.persist(new Product(row.name(), row.price(), row.quantity(), stores.get(row.storeRef())));
        }
    }

    private static void requireSnapshotIsolation(Session session) {
        int isolation = session.doReturningWork(Connection::getTransactionIsolation);
        if (isolation != Connection.TRANSACTION_REPEATABLE_READ
                && isolation != Connection.TRANSACTION_SERIALIZABLE) {
            throw new StoreException("Для XML-обмена требуется изоляция MySQL REPEATABLE READ или SERIALIZABLE.");
        }
    }

    private static void requireSafeReplacement(Session session, StoreSnapshot snapshot) {
        session.doWork(connection -> {
            try (var statement = connection.createStatement();
                 var rows = statement.executeQuery("""
                         select count(*) from information_schema.tables
                         where table_schema = database()
                           and table_name in ('persons', 'stores', 'products')
                           and engine = 'InnoDB'
                         """)) {
                rows.next();
                if (rows.getInt(1) != 3) {
                    throw new StoreException("Для замены все три таблицы должны использовать InnoDB.");
                }
            }

            try (var statement = connection.createStatement();
                 var rows = statement.executeQuery("""
                         select count(*) from information_schema.key_column_usage
                         where referenced_table_schema = database()
                           and referenced_table_name in ('persons', 'stores', 'products')
                           and not (table_schema = database()
                                    and table_name in ('persons', 'stores', 'products'))
                         """)) {
                rows.next();
                if (rows.getInt(1) != 0) {
                    throw new StoreException("На данные ссылаются таблицы вне XML-снимка. Замена отменена.");
                }
            }

            if (snapshot.stores().stream().anyMatch(row -> row.directorRef() == null)) {
                try (var statement = connection.createStatement();
                     var rows = statement.executeQuery("""
                             select is_nullable from information_schema.columns
                             where table_schema = database()
                               and table_name = 'stores' and column_name = 'director_id'
                             """)) {
                    if (!rows.next() || !"YES".equals(rows.getString(1))) {
                        throw new StoreException("В целевой БД директор обязателен для каждого магазина.");
                    }
                }
            }

            try (var statement = connection.createStatement();
                 var rows = statement.executeQuery("""
                         select @@session.sql_mode, (
                             select count(*) from information_schema.triggers
                             where event_object_schema = database()
                               and event_object_table in ('persons', 'stores', 'products')
                         )
                         """)) {
                rows.next();
                var modes = Arrays.asList(rows.getString(1).split(","));
                if (!modes.contains("STRICT_TRANS_TABLES") && !modes.contains("STRICT_ALL_TABLES")) {
                    throw new StoreException("Для импорта необходим строгий режим MySQL.");
                }
                if (rows.getInt(2) != 0) {
                    throw new StoreException("В таблицах XML-снимка есть триггеры. Замена отменена.");
                }
            }
        });
    }

    private static void rollback(Transaction transaction, RuntimeException error) {
        if (transaction.isActive()) {
            try {
                transaction.rollback();
            } catch (RuntimeException rollbackError) {
                error.addSuppressed(rollbackError);
            }
        }
    }
}
