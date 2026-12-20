package com.pfas.validation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import com.pfas.exception.StoreException;
import static org.junit.jupiter.api.Assertions.*;

/** Проверки граничных значений цены и количества. */
class StoreValidatorTest {
    @Test
    void acceptsExactMysqlCharacterLimits() {
        String name = "Я".repeat(100);
        String address = "А".repeat(200);
        assertDoesNotThrow(() -> StoreValidator.validateSeller(name, "7".repeat(30)));
        assertDoesNotThrow(() -> StoreValidator.validateStore(address, name));
        // MySQL считает символы, включая те, которые занимают два char в Java.
        assertDoesNotThrow(() -> StoreValidator.validateProduct("🍏".repeat(100), 0, 0, 1));
    }

    @ParameterizedTest
    @ValueSource(strings = {"+79991234567", "+49 (30) 123-45", "8 (999) 12-34", "5"})
    void acceptsFormattedPhone(String phone) {
        assertDoesNotThrow(() -> StoreValidator.validatePhone(phone));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "+", "() -", "123Б", "A12", "1+2", "++7", "12\t34"})
    void rejectsIncompleteOrInvalidPhone(String phone) {
        assertThrows(StoreException.class, () -> StoreValidator.validatePhone(phone));
    }

    @Test
    void phoneLengthIncludesSeparators() {
        String phone = "+" + "1".repeat(29);
        assertDoesNotThrow(() -> StoreValidator.validatePhone(phone));
        assertThrows(StoreException.class, () -> StoreValidator.validatePhone(phone + " "));
    }

    @Test
    void allowsClearingAndPartialPhoneDuringEditing() {
        assertTrue(StoreValidator.isPhoneInput(""));
        assertTrue(StoreValidator.isPhoneInput("+("));
        assertFalse(StoreValidator.isPhoneInput("+1x"));
        assertFalse(StoreValidator.isPhoneInput("1".repeat(31)));
    }

    /** Нулевая цена допустима. */
    @Test
    void acceptsZeroPrice() {
        assertDoesNotThrow(() -> StoreValidator.validatePrice(0));
    }
    /** Отрицательная цена отклоняется. */
    @Test
    void rejectsNegativePrice() {
        assertThrows(StoreException.class, () -> StoreValidator.validatePrice(-1));
    }
    /** Цена NaN отклоняется. */
    @Test
    void rejectsNaNPrice() {
        assertThrows(StoreException.class, () -> StoreValidator.validatePrice(Double.NaN));
    }
    /** Нулевое количество допустимо. */
    @Test
    void acceptsZeroQuantity() {
        assertDoesNotThrow(() -> StoreValidator.validateQuantity(0));
    }
    /** Количество минус один отклоняется. */
    @Test
    void rejectsNegativeQuantity() {
        assertThrows(StoreException.class, () -> StoreValidator.validateQuantity(-1));
    }

}
