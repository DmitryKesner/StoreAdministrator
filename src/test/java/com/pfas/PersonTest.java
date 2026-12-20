package com.pfas;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Проверки изменения данных человека. */
class PersonTest {
    /** Установка ФИО заменяет прежнее значение. */
    @Test
    void updatesFullName() {
        Person person = new Person("Иванов Иван", "+79991234567");
        
        person.setFullName("Петров Пётр");
        
        assertEquals("Петров Пётр", person.getFullName());
    }
    /** Установка телефона заменяет прежнее значение. */
    @Test
    void updatesPhone() {
        Person person = new Person("Иванов Иван", "+79991234567");
        
        person.setPhone("+79997654321");
        
        assertEquals("+79997654321", person.getPhone());
    }

}
