package com.pfas.exception;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Проверка сообщения и исходной причины исключения. */
class StoreExceptionTest {
    /** Конструктор сохраняет сообщение и тот же экземпляр причины. */
    @Test
    void preservesMessageAndCause() {
        IllegalArgumentException cause = new IllegalArgumentException("Исходная ошибка");
        
        StoreException error = new StoreException("Ошибка магазина", cause);
        
        assertEquals("Ошибка магазина", error.getMessage());
        assertSame(cause, error.getCause());
    }

}
