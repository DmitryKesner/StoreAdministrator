package com.pfas.validation;

import com.pfas.exception.StoreException;

// Общая проверка данных для товаров, продавцов и магазинов.
public final class StoreValidator {

    private static final int PHONE_LENGTH = 30;

    private StoreValidator() {
    }

    public static String requireNotBlank(
            String value, String field) throws StoreException {

        if (value == null || value.trim().isEmpty()) {
            throw new StoreException(
                    "Поле «" + field + "» не может быть пустым.");
        }

        return value.trim();
    }

    public static void validatePrice(double price)
            throws StoreException {

        if (!Double.isFinite(price) || price < 0) {
            throw new StoreException(
                    "Цена должна быть неотрицательным конечным числом.");
        }
    }

    public static void validateQuantity(int quantity)
            throws StoreException {

        if (quantity < 0) {
            throw new StoreException(
                    "Количество товара не может быть отрицательным.");
        }
    }

    public static void validateId(int id, String field)
            throws StoreException {

        if (id <= 0) {
            throw new StoreException(
                    field + " должен быть больше нуля.");
        }
    }

    public static double parsePrice(String value)
            throws StoreException {

        String text = requireNotBlank(value, "Цена")
                .replace(',', '.');

        try {
            double price = Double.parseDouble(text);

            validatePrice(price);

            return price;

        } catch (NumberFormatException e) {
            throw new StoreException(
                    "Цена должна быть числом.", e);
        }
    }

    public static int parseQuantity(String value)
            throws StoreException {

        String text = requireNotBlank(value, "Количество");

        try {
            int quantity = Integer.parseInt(text);

            validateQuantity(quantity);

            return quantity;

        } catch (NumberFormatException e) {
            throw new StoreException(
                    "Количество должно быть целым числом.", e);
        }
    }

    public static int parseId(String value, String field)
            throws StoreException {

        String text = requireNotBlank(value, field);

        try {
            int id = Integer.parseInt(text);

            validateId(id, field);

            return id;

        } catch (NumberFormatException e) {
            throw new StoreException(
                    field + " должен быть целым числом.", e);
        }
    }

    public static void validateProduct(
            String name,
            double price,
            int quantity,
            int storeId) throws StoreException {

        requireText(name, "Название товара", 100);
        validatePrice(price);
        validateQuantity(quantity);
        validateId(storeId, "ID магазина");
    }

    public static void validateSeller(
            String name, String phone) throws StoreException {

        validateFullName(name);
        validatePhone(phone);
    }

    /** У обычного человека и администратора телефон необязателен, формат ФИО свободный. */
    public static void validatePerson(String fullName, String phone) {
        requireText(fullName, "ФИО", 100);
        checkLength(phone, "Телефон", PHONE_LENGTH);
    }

    /** Промежуточный ввод может быть пустым или содержать только начало номера. */
    public static boolean isPhoneInput(String text) {
        return text.length() <= PHONE_LENGTH && text.matches(" *\\+?[0-9 ()-]*");
    }

    public static void validatePhone(String phone) {
        requireNotBlank(phone, "Телефон");
        checkLength(phone, "Телефон", PHONE_LENGTH);
        if (!isPhoneInput(phone) || !phone.matches(".*[0-9].*")) {
            throw new StoreException("Введите телефон хотя бы с одной цифрой. "
                    + "Допустимы пробелы, дефисы, скобки и плюс в начале номера.");
        }
    }

    private static void checkLength(String value, String field, int maximum) {
        if (value != null && value.codePointCount(0, value.length()) > maximum) {
            throw new StoreException("Поле «" + field + "» превышает " + maximum + " символов.");
        }
    }

    private static String requireText(String value, String field, int maximum) {
        String text = requireNotBlank(value, field);
        checkLength(value, field, maximum);
        return text;
    }

    public static void validateStore(
            String address, String specialization)
            throws StoreException {

        requireText(address, "Адрес", 200);
        requireText(specialization, "Специализация", 100);
    }

    public static void validateDirector(Integer directorId) {
        if (directorId == null) {
            throw new StoreException("Выберите директора магазина.");
        }
        validateId(directorId, "ID директора");
    }
    // Проверка фамилии, имени и отчества
    public static void validateFullName(String fullName)
            throws StoreException {

        String name = requireText(fullName, "ФИО", 100);

        if (!name.matches("[\\p{L}]+(?:[ '-][\\p{L}]+)*")) {
            throw new StoreException(
                    "ФИО может содержать только буквы, " +
                            "пробелы, дефисы и апострофы.");
        }
    }
}
