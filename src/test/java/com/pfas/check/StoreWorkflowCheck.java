package com.pfas.check;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import com.pfas.HibernateConfig;
import com.pfas.Product;
import com.pfas.Seller;
import com.pfas.Store;
import com.pfas.exception.StoreException;
import com.pfas.service.*;
import com.pfas.xml.StoreSnapshot;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Сквозная проверка в явно указанной пустой тестовой схеме. Не входит в mvn test. */
public final class StoreWorkflowCheck {
    private final ProductService products = new ProductService();
    private final SellerService sellers = new SellerService();
    private final StoreService stores = new StoreService();
    private final ReportService reports = new ReportService();
    private final XmlExchangeService xml = new XmlExchangeService();

    public static void main(String[] args) throws Exception {
        if (args.length != 2) throw new IllegalArgumentException("Укажите тестовую схему и папку результатов.");
        LocalTestDatabase.connect(args[0]);
        try {
            Path directory = Files.createTempDirectory(Files.createDirectories(Path.of(args[1])), "workflow-");
            new StoreWorkflowCheck().run(directory);
            System.out.println("PASS: MySQL, CRUD, four PDFs, XML, backup and restored relations. " + directory);
        } finally {
            HibernateConfig.shutdown();
        }
    }

    private void run(Path directory) throws Exception {
        assertTrue(stores.getAllPersons().isEmpty() && stores.getAllStores().isEmpty()
                && products.getAllProducts().isEmpty(), "Для запуска нужна пустая тестовая схема");
        sellers.saveSeller(null, "Анна Ёлкина", "+49 (30) 12-34");
        sellers.saveSeller(null, "Илья Серов", "123-45");
        Seller anna = seller("Анна Ёлкина");
        Seller ilya = seller("Илья Серов");
        stores.saveStore(null, "Лесная, 1", "Чай", anna.getId());
        stores.saveStore(null, "Садовая, 2", "Кофе", anna.getId());
        Store first = store("Лесная, 1");
        Store second = store("Садовая, 2");
        StoreException linked = assertThrows(StoreException.class, () -> sellers.deleteSeller(anna.getId()));
        assertTrue(linked.getMessage().contains(first.toString()));
        assertTrue(linked.getMessage().contains(second.toString()));

        products.saveProduct(null, "Чай с мёдом", 1.005, 3, first.getId());
        Product product = onlyProduct();
        assertEquals(first.getId(), product.getStore().getId());
        products.saveProduct(product.getId(), product.getName(), 1.005, 3, second.getId());
        assertEquals(second.getId(), onlyProduct().getStore().getId());
        assertThrows(StoreException.class, () -> stores.deleteStore(second.getId()));

        checkPdf(directory, PdfReport.SELLERS, "Анна Ёлкина", "+49 (30) 12-34", "Илья Серов", "123-45");
        stores.saveStore(second.getId(), second.getAddress(), second.getSpecialization(), ilya.getId());
        checkPdf(directory, PdfReport.STORES, "Лесная, 1", "Чай", "Анна Ёлкина", "Садовая, 2", "Кофе", "Илья Серов");
        checkPdf(directory, PdfReport.PRICE_LIST, "Чай с мёдом", "1,01", "Садовая, 2");
        checkPdf(directory, PdfReport.STOCK, "Чай с мёдом", "1,01", "Количество", "Садовая, 2");

        Path export = directory.resolve("store.xml");
        xml.exportXml(export, false);
        StoreSnapshot original = xml.readImport(export);
        stores.deleteStore(first.getId());
        StoreException stale = assertThrows(StoreException.class,
                () -> products.saveProduct(product.getId(), "Ошибка", 2, 1, first.getId()));
        assertTrue(stale.getMessage().contains("магазин больше не существует"));
        assertEquals(product.getName(), onlyProduct().getName());
        assertEquals(second.getId(), onlyProduct().getStore().getId());

        Path backup = xml.replaceFromSnapshot(original, directory);
        assertEquals(1, xml.readImport(backup).stores().size());
        assertEquals(2, stores.getAllStores().size());
        assertEquals(2, sellers.getAllSellers().size());
        assertEquals(2, stores.getAllPersons().size());
        assertEquals("+49 (30) 12-34", seller("Анна Ёлкина").getPhone());
        assertEquals("123-45", seller("Илья Серов").getPhone());
        Store restored = store("Садовая, 2");
        assertEquals("Илья Серов", restored.getDirector().getFullName());
        assertEquals("Кофе", restored.getSpecialization());
        assertEquals("Анна Ёлкина", store("Лесная, 1").getDirector().getFullName());
        assertEquals("Чай", store("Лесная, 1").getSpecialization());
        Product restoredProduct = onlyProduct();
        assertEquals(restored.getId(), restoredProduct.getStore().getId());
        assertEquals("Чай с мёдом", restoredProduct.getName());
        assertEquals(1.005, restoredProduct.getPrice());
        assertEquals(3, restoredProduct.getQuantity());
    }

    private Product onlyProduct() {
        List<Product> rows = products.getAllProducts();
        assertEquals(1, rows.size());
        return rows.get(0);
    }

    private Seller seller(String name) {
        return sellers.getAllSellers().stream().filter(s -> name.equals(s.getFullName())).findFirst().orElseThrow();
    }

    private Store store(String address) {
        return stores.getAllStores().stream().filter(s -> address.equals(s.getAddress())).findFirst().orElseThrow();
    }

    private void checkPdf(Path directory, PdfReport report, String... values) throws Exception {
        Path file = directory.resolve(report.getFileName());
        reports.savePdf(report, file, false);
        try (PdfReader reader = new PdfReader(Files.readAllBytes(file))) {
            String page = new PdfTextExtractor(reader).getTextFromPage(1);
            for (String value : values) assertTrue(page.contains(value), value);
        }
    }
}
