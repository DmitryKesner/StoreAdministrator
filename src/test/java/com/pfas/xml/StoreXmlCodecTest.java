package com.pfas.xml;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import com.pfas.xml.StoreSnapshot.PersonRow;
import com.pfas.xml.StoreSnapshot.PersonType;
import com.pfas.xml.StoreSnapshot.StoreRow;
import com.pfas.xml.StoreSnapshot.ProductRow;
import java.util.List;
import com.pfas.exception.StoreException;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

/** Проверки XML-сериализации и целостности ссылок. */
class StoreXmlCodecTest {
    @ParameterizedTest
    @EnumSource(value = PersonType.class, names = {"PERSON", "ADMIN"})
    void preservesFreeFormatAndLimitsForOtherPeople(PersonType type) {
        StoreXmlCodec codec = new StoreXmlCodec();
        String name = "1".repeat(100);
        String phone = "x".repeat(30);
        codec.validate(new StoreSnapshot(List.of(new PersonRow(1, type, name, phone)), List.of(), List.of()));
        for (PersonRow invalid : List.of(new PersonRow(1, type, name + "1", phone),
                new PersonRow(1, type, name, phone + "x"))) {
            assertThrows(StoreException.class,
                    () -> codec.validate(new StoreSnapshot(List.of(invalid), List.of(), List.of())));
        }
    }

    @Test
    void preservesAllPersonTypesAndExactLengthLimits() {
        String name = "Я".repeat(100);
        StoreSnapshot snapshot = new StoreSnapshot(
                List.of(new PersonRow(1, PersonType.PERSON, "Человек №1", null),
                        new PersonRow(2, PersonType.ADMIN, "Администратор №2", ""),
                        new PersonRow(3, PersonType.SELLER, name, "7".repeat(30))),
                List.of(new StoreRow(1, "А".repeat(200), name, 1)),
                List.of(new ProductRow(1, name, 1, 1, 1)));
        StoreXmlCodec codec = new StoreXmlCodec();
        Path file = tempDir.resolve("пределы.xml");
        codec.write(snapshot, file, false);
        assertEquals(snapshot, codec.read(file));
    }

    @ParameterizedTest
    @ValueSource(strings = {"ФИО", "Телефон", "Адрес", "Специализация", "Название товара"})
    void rejectsOneExtraCharacterInXml(String field) {
        StoreSnapshot snapshot = new StoreSnapshot(
                List.of(new PersonRow(1, PersonType.SELLER,
                        "Я".repeat(field.equals("ФИО") ? 101 : 100),
                        "7".repeat(field.equals("Телефон") ? 31 : 30))),
                List.of(new StoreRow(1, "А".repeat(field.equals("Адрес") ? 201 : 200),
                        "С".repeat(field.equals("Специализация") ? 101 : 100), 1)),
                List.of(new ProductRow(1, "Т".repeat(field.equals("Название товара") ? 101 : 100), 1, 1, 1)));
        StoreException error = assertThrows(StoreException.class, () -> new StoreXmlCodec().validate(snapshot));
        assertTrue(error.getMessage().contains("«" + field + "»"));
    }

    @Test
    void rejectsSellerPhoneWithLetters() {
        StoreSnapshot snapshot = new StoreSnapshot(
                List.of(new PersonRow(7, PersonType.SELLER, "Анна", "+12А")), List.of(), List.of());
        StoreException error = assertThrows(StoreException.class, () -> new StoreXmlCodec().validate(snapshot));
        assertTrue(error.getMessage().contains("person (ID 7)"));
        assertTrue(error.getMessage().contains("телефон"));
    }

    /** Временная папка XML-файлов. */
    @TempDir
    Path tempDir;

    /** Запись и чтение сохраняют все данные связанного снимка. */
    @Test
    void roundTripPreservesSnapshot() {
        StoreSnapshot expected = new StoreSnapshot(
                List.of(new PersonRow(1, PersonType.ADMIN, "Иванов Иван", "+79991234567")),
                List.of(new StoreRow(10, "Москва, Лесная, 1", "Продукты", 1)),
                List.of(new ProductRow(20, "Чай", 100.0, 2, 10)));
        StoreXmlCodec codec = new StoreXmlCodec();
        Path file = tempDir.resolve("snapshot.xml");
        
        codec.write(expected, file, false);
        StoreSnapshot actual = codec.read(file);
        
        assertEquals(expected, actual);
    }
    /** Ссылка товара на отсутствующий магазин отклоняется. */
    @Test
    void rejectsMissingStoreReference() {
        StoreSnapshot snapshot = new StoreSnapshot(
                List.of(new PersonRow(1, PersonType.ADMIN, "Иванов Иван", "+79991234567")),
                List.of(new StoreRow(10, "Москва, Лесная, 1", "Продукты", 1)),
                List.of(new ProductRow(20, "Чай", 100.0, 2, 99)));
        StoreXmlCodec codec = new StoreXmlCodec();
        
        StoreException error = assertThrows(StoreException.class, () -> codec.validate(snapshot));
        
        assertEquals("product (ID 20). Магазин с ID 99 отсутствует в stores.", error.getMessage());
    }

}
