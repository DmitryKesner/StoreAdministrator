package com.pfas.service;

import org.junit.jupiter.api.Test;
import com.pfas.exception.StoreException;
import static org.junit.jupiter.api.Assertions.*;

/** Проверка ФИО продавца до обращения к БД. */
class SellerServiceTest {
    @Test
    void rejectsOverlongNameAndPhoneBeforeDatabase() {
        SellerService service = new SellerService();
        assertThrows(StoreException.class, () -> service.saveSeller(null, "А".repeat(101), "+1"));
        assertThrows(StoreException.class, () -> service.saveSeller(null, "Анна", "7".repeat(31)));
    }

    @Test
    void rejectsLettersInPhoneBeforeDatabase() {
        SellerService service = new SellerService();
        assertThrows(StoreException.class, () -> service.saveSeller(1, "Анна", "+12А"));
    }

    /** Проверка ФИО продавца до обращения к БД. */
    @Test
    void rejectsEmptyNameBeforeDatabase() {
        SellerService service = new SellerService();
        
        StoreException error = assertThrows(StoreException.class,
                () -> service.saveSeller(null, "", "+79991234567"));
        
        assertEquals("Поле «ФИО» не может быть пустым.", error.getMessage());
    }

}
