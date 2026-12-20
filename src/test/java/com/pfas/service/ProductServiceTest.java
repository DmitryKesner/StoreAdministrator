package com.pfas.service;

import org.junit.jupiter.api.Test;
import com.pfas.exception.StoreException;
import static org.junit.jupiter.api.Assertions.*;

/** Проверка количества до открытия сессии Hibernate. */
class ProductServiceTest {
    @Test
    void rejectsOverlongNameBeforeDatabase() {
        assertThrows(StoreException.class,
                () -> new ProductService().saveProduct(null, "Я".repeat(101), 1, 1, 1));
    }

    /** Проверка количества до открытия сессии Hibernate. */
    @Test
    void rejectsNegativeQuantityBeforeDatabase() {
        ProductService service = new ProductService();
        
        StoreException error = assertThrows(StoreException.class,
                () -> service.saveProduct(null, "Чай", 100.0, -1, 1));
        
        assertEquals("Количество товара не может быть отрицательным.", error.getMessage());
    }

}
