package com.pfas.service;

import com.lowagie.text.Element;
import java.util.List;

/** У каждого документа свои заголовки и ширина столбцов, а оформление общее. */
public enum PdfReport {
    STOCK("Отчёт о состоянии магазинов", "store-report.pdf", "Товары отсутствуют",
            new Column("№", 7, Element.ALIGN_CENTER), new Column("Название товара", 32),
            new Column("Цена за единицу", 17, Element.ALIGN_RIGHT),
            new Column("Количество", 16, Element.ALIGN_RIGHT), new Column("Магазин", 28)),
    PRICE_LIST("Прейскурант", "price-list.pdf", "Товары отсутствуют",
            new Column("Название товара", 40), new Column("Цена", 18, Element.ALIGN_RIGHT),
            new Column("Магазин", 42)),
    SELLERS("Список продавцов", "sellers.pdf", "Продавцы отсутствуют",
            new Column("ФИО", 60), new Column("Телефон", 40)),
    STORES("Справка о магазинах", "stores.pdf", "Магазины отсутствуют",
            new Column("Адрес", 42), new Column("Специализация", 26), new Column("ФИО директора", 32));

    record Column(String label, float width, int alignment) {
        Column(String label, float width) {
            this(label, width, Element.ALIGN_LEFT);
        }
    }

    final String title;
    final String emptyMessage;
    final List<Column> columns;
    private final String fileName;

    PdfReport(String title, String fileName, String emptyMessage, Column... columns) {
        this.title = title;
        this.fileName = fileName;
        this.emptyMessage = emptyMessage;
        this.columns = List.of(columns);
    }

    public String getFileName() {
        return fileName;
    }
}
