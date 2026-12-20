package com.pfas.xml;

import java.util.List;

/**
 * Неизменяемый снимок данных магазина, пригодный для обмена и отчётов.
 *
 * @param persons люди всех типов
 * @param stores магазины
 * @param products товары
 */
public record StoreSnapshot(List<PersonRow> persons, List<StoreRow> stores,
                            List<ProductRow> products) {
    /**
     * Создаёт снимок и копирует переданные списки.
     *
     * @param persons люди всех типов
     * @param stores магазины
     * @param products товары
     */
    public StoreSnapshot {
        persons = List.copyOf(persons);
        stores = List.copyOf(stores);
        products = List.copyOf(products);
    }

    /** Типы записей из общей таблицы людей. */
    public enum PersonType {
        /** Человек без выделенной роли. */
        PERSON,
        /** Администратор. */
        ADMIN,
        /** Продавец. */
        SELLER
    }

    /**
     * Данные человека.
     *
     * @param id исходный идентификатор
     * @param type тип сущности
     * @param fullName ФИО
     * @param phone телефон
     */
    public record PersonRow(int id, PersonType type, String fullName, String phone) {}

    /**
     * Данные магазина.
     *
     * @param id исходный идентификатор
     * @param address адрес
     * @param specialization специализация
     * @param directorRef исходный идентификатор директора или null
     */
    public record StoreRow(int id, String address, String specialization, Integer directorRef) {}

    /**
     * Данные товара.
     *
     * @param id исходный идентификатор
     * @param name название
     * @param price цена
     * @param quantity количество
     * @param storeRef исходный идентификатор магазина
     */
    public record ProductRow(int id, String name, double price, int quantity, int storeRef) {}
}
