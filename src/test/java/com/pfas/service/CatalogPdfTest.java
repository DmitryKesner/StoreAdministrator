package com.pfas.service;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import com.pfas.Person;
import com.pfas.Product;
import com.pfas.Seller;
import com.pfas.Store;
import com.pfas.exception.StoreException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CatalogPdfTest {
    @TempDir Path directory;
    private final List<Product> products = new ArrayList<>();
    private final List<Seller> sellers = new ArrayList<>();
    private final List<Store> stores = new ArrayList<>();

    private final ReportService reports = new ReportService(
            new ProductService() {
                @Override public List<Product> getAllProducts() { return products; }
            },
            new SellerService() {
                @Override public List<Seller> getAllSellers() { return sellers; }
            },
            new StoreService() {
                @Override public List<Store> getAllStores() { return stores; }
            });

    @ParameterizedTest
    @EnumSource(value = PdfReport.class, names = {"PRICE_LIST", "SELLERS", "STORES"})
    void emptyDirectoryStillPrintsTitleHeadersAndMessage(PdfReport report) throws Exception {
        List<String> pages = saveAndRead(report);
        assertEquals(1, pages.size());
        assertTrue(pages.get(0).contains(report.title));
        assertTrue(pages.get(0).contains(report.emptyMessage));
        assertHeaders(report, pages.get(0));
    }

    @ParameterizedTest
    @EnumSource(value = PdfReport.class, names = {"PRICE_LIST", "SELLERS", "STORES"})
    void repeatsHeadersAndPrintsEveryRowOnce(PdfReport report) throws Exception {
        Person director = new Person("Пётр Ёлкин", null);
        for (int id = 100; id >= 1; id--) {
            String marker = "Ёж-" + (1000 + id);
            Store store = new Store("Садовая " + marker, "Книги", director);
            store.setId(id);
            stores.add(store);
            Seller seller = new Seller("Продавец " + marker, "+49 (30) 12-34");
            seller.setId(id);
            sellers.add(seller);
            // Все товары в одном магазине. Остальные магазины также попадут в справку.
            Product product = new Product("Книга " + marker, 1.005, 3, stores.get(0));
            product.setId(id);
            products.add(product);
        }
        List<String> pages = saveAndRead(report);
        assertTrue(pages.size() > 1);
        pages.forEach(page -> assertHeaders(report, page));
        String text = String.join("\n", pages);
        String prefix = switch (report) {
            case PRICE_LIST -> "Книга ";
            case SELLERS -> "Продавец ";
            case STORES -> "Садовая ";
            default -> throw new AssertionError(report);
        };
        int previous = -1;
        for (int id = 1; id <= 100; id++) {
            String value = prefix + "Ёж-" + (1000 + id);
            int position = text.indexOf(value);
            assertTrue(position > previous, value);
            assertEquals(position, text.lastIndexOf(value));
            previous = position;
        }
        switch (report) {
            case PRICE_LIST -> {
                assertTrue(text.contains("1,01"));
                assertTrue(text.contains("Садовая Ёж-1100"));
            }
            case SELLERS -> assertTrue(text.contains("+49 (30) 12-34"));
            case STORES -> {
                assertTrue(text.contains("Книги"));
                assertTrue(text.contains("Пётр Ёлкин"));
            }
        }
    }

    @Test
    void failedPriceListPreservesPreviousPdf() throws Exception {
        Path file = directory.resolve("price-list.pdf");
        reports.savePdf(PdfReport.PRICE_LIST, file, false);
        byte[] before = Files.readAllBytes(file);
        Product invalid = new Product("Товар", Double.NaN, 1, null);
        invalid.setId(1);
        products.add(invalid);
        assertThrows(StoreException.class, () -> reports.savePdf(PdfReport.PRICE_LIST, file, true));
        assertArrayEquals(before, Files.readAllBytes(file));
        try (var files = Files.list(directory)) {
            assertEquals(List.of(file), files.toList());
        }
    }

    private static void assertHeaders(PdfReport report, String page) {
        for (PdfReport.Column column : report.columns) {
            assertTrue(page.contains(column.label()), column.label());
        }
    }

    private List<String> saveAndRead(PdfReport report) throws Exception {
        Path file = directory.resolve(report.getFileName());
        reports.savePdf(report, file, false);
        List<String> pages = new ArrayList<>();
        try (PdfReader reader = new PdfReader(Files.readAllBytes(file))) {
            PdfTextExtractor extractor = new PdfTextExtractor(reader);
            for (int i = 1; i <= reader.getNumberOfPages(); i++) {
                pages.add(extractor.getTextFromPage(i));
            }
        }
        return pages;
    }
}
