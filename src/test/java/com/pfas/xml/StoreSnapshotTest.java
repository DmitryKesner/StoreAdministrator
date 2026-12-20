package com.pfas.xml;

import org.junit.jupiter.api.Test;
import com.pfas.xml.StoreSnapshot.PersonRow;
import com.pfas.xml.StoreSnapshot.PersonType;
import com.pfas.xml.StoreSnapshot.StoreRow;
import com.pfas.xml.StoreSnapshot.ProductRow;
import java.util.List;
import java.util.ArrayList;
import static org.junit.jupiter.api.Assertions.*;

/** Проверка независимости снимка от исходных списков. */
class StoreSnapshotTest {
    /** Изменение переданных списков не меняет снимок. */
    @Test
    void copiesMutableSourceLists() {
        PersonRow person = new PersonRow(1, PersonType.ADMIN, "Иванов Иван", "+79991234567");
        StoreRow store = new StoreRow(10, "Москва, Лесная, 1", "Продукты", 1);
        ProductRow product = new ProductRow(20, "Чай", 100.0, 2, 10);
        List<PersonRow> persons = new ArrayList<>(List.of(person));
        List<StoreRow> stores = new ArrayList<>(List.of(store));
        List<ProductRow> products = new ArrayList<>(List.of(product));
        StoreSnapshot snapshot = new StoreSnapshot(persons, stores, products);
        
        persons.clear();
        stores.clear();
        products.clear();
        
        assertEquals(List.of(person), snapshot.persons());
        assertEquals(List.of(store), snapshot.stores());
        assertEquals(List.of(product), snapshot.products());
    }

}
