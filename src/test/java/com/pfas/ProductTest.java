package com.pfas;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Проверка создания товара и связи с магазином. */
class ProductTest {
    /** Конструктор сохраняет количество и тот же объект магазина. */
    @Test
    void constructorPreservesQuantityAndStore() {
        Store store = new Store("Москва, Лесная, 1", "Продукты", null);
        
        Product product = new Product("Чай", 100.0, 2, store);
        
        assertEquals(2, product.getQuantity());
        assertSame(store, product.getStore());
    }

}
