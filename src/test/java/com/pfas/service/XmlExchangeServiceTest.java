package com.pfas.service;

import org.junit.jupiter.api.Test;
import com.pfas.xml.StoreSnapshot.PersonRow;
import com.pfas.xml.StoreSnapshot.PersonType;
import com.pfas.xml.StoreSnapshot.StoreRow;
import com.pfas.xml.StoreSnapshot.ProductRow;
import java.util.List;
import com.pfas.xml.StoreSnapshot;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.nio.file.Files;
import java.io.IOException;
import static org.junit.jupiter.api.Assertions.*;

/** Проверка чтения заранее известного XML формата ЛР №6. */
class XmlExchangeServiceTest {
    /** Временная папка импортируемого файла. */
    @TempDir
    Path tempDir;

    /** Импорт читает известные поля и ссылки без обращения к БД.
     * @throws IOException при ошибке подготовки временного файла */
    @Test
    void readsKnownXmlWithStoreReference() throws IOException {
        Path file = tempDir.resolve("import.xml");
        Files.writeString(file, """
                <?xml version="1.0" encoding="UTF-8"?>
                <storeAdministrator version="1">
                  <persons>
                    <person id="1" type="ADMIN" fullName="Иванов Иван" phone="+79991234567"/>
                  </persons>
                  <stores>
                    <store id="10" address="Москва, Лесная, 1" specialization="Продукты" directorRef="1"/>
                  </stores>
                  <products>
                    <product id="20" name="Чай" price="100.0" quantity="2" storeRef="10"/>
                  </products>
                </storeAdministrator>
                """);
        StoreSnapshot expected = new StoreSnapshot(
                List.of(new PersonRow(1, PersonType.ADMIN, "Иванов Иван", "+79991234567")),
                List.of(new StoreRow(10, "Москва, Лесная, 1", "Продукты", 1)),
                List.of(new ProductRow(20, "Чай", 100.0, 2, 10)));
        XmlExchangeService service = new XmlExchangeService();
        
        StoreSnapshot actual = service.readImport(file);
        
        assertEquals(expected, actual);
        assertEquals(10, actual.products().get(0).storeRef());
    }

}
