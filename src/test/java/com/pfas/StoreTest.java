package com.pfas;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Проверка замены директора магазина. */
class StoreTest {
    @Test
    void distinguishesStoresWithIdenticalAddressAndSpecialization() {
        Store first = new Store("Садовая, 1", "Чай", null);
        Store second = new Store("Садовая, 1", "Чай", null);
        first.setId(1);
        second.setId(2);
        assertTrue(first.toString().contains("Садовая, 1"));
        assertTrue(first.toString().contains("Чай"));
        assertNotEquals(first.toString(), second.toString());
    }

    /** После замены возвращается новый объект директора. */
    @Test
    void replacesDirector() {
        Person first = new Person("Иванов Иван", "+79991234567");
        Person second = new Person("Петров Пётр", "+79997654321");
        Store store = new Store("Москва, Лесная, 1", "Продукты", first);
        assertSame(first, store.getDirector());
        
        store.setDirector(second);
        
        assertSame(second, store.getDirector());
    }

}
