package com.pfas;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Проверка передачи данных в базовый класс Person. */
class SellerTest {
    /** Конструктор сохраняет ФИО и телефон в унаследованных полях. */
    @Test
    void constructorPreservesNameAndPhone() {
        Seller seller = new Seller("Иванов Иван", "+79991234567");
        
        assertEquals("Иванов Иван", seller.getFullName());
        assertEquals("+79991234567", seller.getPhone());
    }

}
