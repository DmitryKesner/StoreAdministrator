package com.pfas.service;

import org.junit.jupiter.api.Test;
import com.pfas.Product;
import com.pfas.Store;
import java.util.List;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

/** Проверки итогов отчёта на данных в памяти. */
class ReportServiceTest {
    @Test
    void totalQuantityExceedsIntegerRange() {
        List<Product> products = List.of(new Product("Чай", 1, 2_000_000_000, null),
                new Product("Кофе", 1, 2_000_000_000, null));
        assertEquals(4_000_000_000L, new ReportService().getTotalQuantity(products));
    }

    @Test
    void multipliesTheDisplayedUnitPrice() {
        Product product = new Product("Чай", 1.005, 3, null);
        assertEquals("1,01", ReportService.formatMoney(product.getRoundedPrice()));
        assertEquals("3,03", ReportService.formatMoney(product.getStockValue()));
        assertEquals(new BigDecimal("3.03"), new ReportService().getTotalValue(List.of(product)));
        assertEquals(1.005, product.getPrice());
    }

    /** Для двух товаров количество равно 5, стоимость равна 320. */
    @Test
    void calculatesTotalsForTwoProducts() {
        Store store = new Store("Москва, Лесная, 1", "Продукты", null);
        List<Product> products = List.of(
                new Product("Чай", 100, 2, store),
                new Product("Хлеб", 40, 3, store));
        ReportService service = new ReportService();
        
        assertEquals(5, service.getTotalQuantity(products));
        assertEquals(new BigDecimal("320.00"), service.getTotalValue(products));
    }
    /** Пустой список даёт нулевые итоги. */
    @Test
    void returnsZeroTotalsForEmptyList() {
        ReportService service = new ReportService();
        List<Product> products = List.of();
        
        assertEquals(0, service.getTotalQuantity(products));
        assertEquals(new BigDecimal("0.00"), service.getTotalValue(products));
    }

}
