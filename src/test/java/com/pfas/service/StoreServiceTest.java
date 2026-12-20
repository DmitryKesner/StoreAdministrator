package com.pfas.service;

import org.junit.jupiter.api.Test;
import com.pfas.exception.StoreException;
import static org.junit.jupiter.api.Assertions.*;

/** Проверки данных магазина до обращения к БД. */
class StoreServiceTest {
    @Test
    void requiresDirectorBeforeOpeningSession() {
        StoreException error = assertThrows(StoreException.class,
                () -> new StoreService().saveStore(null, "Садовая", "Чай", null));
        assertTrue(error.getMessage().contains("директора"));
    }

    @Test
    void rejectsOverlongAddressAndSpecializationBeforeDatabase() {
        StoreService service = new StoreService();
        assertThrows(StoreException.class, () -> service.saveStore(null, "А".repeat(201), "Чай", 1));
        assertThrows(StoreException.class, () -> service.saveStore(null, "Садовая", "А".repeat(101), 1));
    }

    /** Пустой адрес отклоняется до открытия сессии. */
    @Test
    void rejectsEmptyAddressBeforeDatabase() {
        StoreService service = new StoreService();
        
        StoreException error = assertThrows(StoreException.class,
                () -> service.saveStore(null, "", "Продукты", 1));
        
        assertEquals("Поле «Адрес» не может быть пустым.", error.getMessage());
    }
    /** Нулевой идентификатор удаления отклоняется до открытия сессии. */
    @Test
    void rejectsInvalidIdBeforeDatabase() {
        StoreService service = new StoreService();
        
        StoreException error = assertThrows(StoreException.class, () -> service.deleteStore(0));
        
        assertEquals("ID магазина должен быть больше нуля.", error.getMessage());
    }

}
