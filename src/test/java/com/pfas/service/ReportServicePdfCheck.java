package com.pfas.service;

import com.pfas.Product;
import com.pfas.Store;
import com.pfas.exception.StoreException;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;

import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.*;

/**
 * Автономная проверка PDF на данных в памяти; Hibernate и БД не используются.
 * Запускается явно через main с classpath проекта, не через Surefire.
 */
public final class ReportServicePdfCheck {
    /** Запрещает создание экземпляра класса проверок. */
    private ReportServicePdfCheck() {}

    /**
     * Проверяет документы и ошибки, сохраняя примеры для визуального просмотра.
     * @param args необязательный каталог результатов
     * @throws Exception если проверка не пройдена
     */
    public static void main(String[] args) throws Exception {
        if (args.length == 2 && args[0].equals("--missing-font")) {
            Path existing = Path.of(args[1]);
            byte[] before = Files.readAllBytes(existing);
            expectFailure(() -> fixture(List.of()).savePdf(existing, true), "font");
            require(Arrays.equals(before, Files.readAllBytes(existing)), "font error preserved old PDF");
            System.out.println("PASS: missing font and original file preserved.");
            return;
        }
        Path directory = Path.of(args.length == 0 ? "target/lab7-check" : args[0]);
        Files.createDirectories(directory);
        Store first = new Store("Москва, улица Ёлочная, дом 1", "Продукты", null);
        first.setId(1);
        Store second = new Store("Казань, проспект Победы, дом 25, корпус 3, "
                + "торговый центр, первый этаж, помещение 123", "Продукты", null);
        second.setId(2);
        Store blank = new Store(" ", "Продукты", null);
        blank.setId(3);
        List<Product> rows = new ArrayList<>();
        rows.add(product(3, "Ёжевика", 1234.565, 8, blank));
        rows.add(product(1, "Ёжевика", 0, 0, first));
        rows.add(product(4, "Без магазина", 1.2, 2, null));
        rows.add(product(2, "Очень длинное название товара: "
                + "свежие сезонные овощи и фрукты в подарочной упаковке "
                + "для большого семейного праздника", 999999999.99, 3, second));
        ReportService service = fixture(rows);
        Path sample = directory.resolve("stores-sample.pdf");
        service.savePdf(sample, true);
        String text = text(sample);
        require(text.contains("Отчёт о состоянии магазинов"), "title");
        require(occurrences(text, "Ёжевика") == 2, "duplicate names preserved");
        require(text.contains("Магазин №3") && text.contains("Не указан"), "store fallbacks");
        for (String value : List.of("0,00", "999999999,99", "1234,57", "1,20",
                "Ёлочная", "Казань")) {
            require(text.contains(value), "value: " + value);
        }
        require(text.indexOf("Очень") < text.lastIndexOf("Ёжевика"), "ID sort");
        require(rows.get(0).getId() == 3 && rows.get(0).getPrice() == 1234.565,
                "source list and prices unchanged");

        byte[] before = Files.readAllBytes(sample);
        expectFailure(() -> service.savePdf(sample, false), "write");
        require(Arrays.equals(before, Files.readAllBytes(sample)), "refused overwrite preserved");
        StoreException databaseFailure = expectFailure(() -> new ReportService() {
            @Override public List<Product> getReportProducts() {
                throw new IllegalStateException("simulated database failure");
            }
        }.savePdf(sample, true), "database");
        require(databaseFailure.getCause() instanceof IllegalStateException, "database cause");
        require(Arrays.equals(before, Files.readAllBytes(sample)), "DB error preserved old PDF");

        expectFailure(() -> fixture(List.of(product(1, "Invalid", Double.NaN, 1, first)))
                .savePdf(sample, true), "generation");
        require(Arrays.equals(before, Files.readAllBytes(sample)), "generation failure preserved");
        expectFailure(() -> service.savePdf(directory.resolve("missing/failed.pdf"), false), "write");
        Path occupiedDirectory = directory.resolve("occupied");
        Files.createDirectories(occupiedDirectory);
        Files.writeString(occupiedDirectory.resolve("keep.txt"), "keep");
        expectFailure(() -> service.savePdf(occupiedDirectory, true), "write");
        require(Files.readString(occupiedDirectory.resolve("keep.txt")).equals("keep"), "directory safe");

        if (System.getProperty("os.name").startsWith("Windows")) {
            try (FileChannel channel = FileChannel.open(sample, StandardOpenOption.READ,
                    StandardOpenOption.WRITE); var lock = channel.lock()) {
                expectFailure(() -> service.savePdf(sample, true), "write");
            }
            require(Arrays.equals(before, Files.readAllBytes(sample)), "locked file preserved");
        }

        Path empty = directory.resolve("stores-empty.pdf");
        fixture(List.of()).savePdf(empty, true);
        require(text(empty).contains("Товары отсутствуют"), "empty message");
        fixture(List.of()).savePdf(sample, true);
        require(text(sample).contains("Товары отсутствуют"), "allowed overwrite");
        service.savePdf(sample, true);

        List<Product> many = new ArrayList<>();
        for (int id = 160; id >= 1; id--) {
            many.add(product(id, String.format(Locale.ROOT, "Товар-%03d", id),
                    id + 0.25, id % 7, id % 2 == 0 ? first : second));
        }
        many.add(product(161, "ДлинноеСлово".repeat(350) + "КОНЕЦ", 42.5, 0, second));
        Path multiple = directory.resolve("stores-multipage.pdf");
        fixture(many).savePdf(multiple, true);
        String all = text(multiple);
        require(occurrences(all, "Товар-") == 160, "all 160 regular rows exactly once");
        int previous = -1;
        for (int id = 1; id <= 160; id++) {
            String label = String.format(Locale.ROOT, "Товар-%03d", id);
            require(occurrences(all, label) == 1, "unique row " + id);
            int position = all.indexOf(label);
            require(position > previous, "ordered row " + id);
            previous = position;
        }
        require(all.contains("КОНЕЦ"), "oversize row not truncated");
        try (PdfReader reader = new PdfReader(Files.readAllBytes(multiple))) {
            require(reader.getNumberOfPages() > 2, "multiple pages");
            PdfTextExtractor extractor = new PdfTextExtractor(reader);
            for (int page = 1; page <= reader.getNumberOfPages(); page++) {
                String content = extractor.getTextFromPage(page);
                require(content.contains("Название товара") && content.contains("Количество")
                        && content.contains("Магазин"), "header on page " + page);
                require(Math.abs(reader.getPageSize(page).getWidth() - 595) < 1
                        && Math.abs(reader.getPageSize(page).getHeight() - 842) < 1, "A4 portrait");
            }
            System.out.println("Multipage pages: " + reader.getNumberOfPages());
        }
        try (var files = Files.list(directory)) {
            require(files.noneMatch(p -> p.getFileName().toString().startsWith(".store-report-")),
                    "temporary files cleaned");
        }
        System.out.println("PASS: PDF content, ordering, pagination, errors, replacement, cleanup.");
        System.out.println("Font resource: " + ReportService.class.getResource("/com/pfas/fonts/DejaVuSans.ttf"));
        System.out.println("Samples: " + directory.toAbsolutePath());
    }

    /**
     * Создаёт сервис без подключения к БД.
     * @param rows тестовые товары
     * @return сервис, читающий только переданный набор
     */
    private static ReportService fixture(List<Product> rows) {
        return new ReportService() {
            @Override public List<Product> getReportProducts() { return rows; }
        };
    }

    /**
     * Создаёт тестовую строку.
     * @param id ID
     * @param name название
     * @param price цена
     * @param quantity количество
     * @param store магазин
     * @return товар
     */
    private static Product product(int id, String name, double price, int quantity, Store store) {
        Product product = new Product(name, price, quantity, store);
        product.setId(id);
        return product;
    }

    /**
     * Извлекает текст всех страниц.
     * @param path PDF
     * @return текст
     * @throws Exception при ошибке чтения
     */
    private static String text(Path path) throws Exception {
        try (PdfReader reader = new PdfReader(Files.readAllBytes(path))) {
            PdfTextExtractor extractor = new PdfTextExtractor(reader);
            StringBuilder result = new StringBuilder();
            for (int i = 1; i <= reader.getNumberOfPages(); i++) {
                result.append(extractor.getTextFromPage(i)).append('\n');
            }
            return result.toString();
        }
    }

    /**
     * Подсчитывает точные вхождения.
     * @param text текст
     * @param token искомая строка
     * @return число вхождений
     */
    private static int occurrences(String text, String token) {
        return (text.length() - text.replace(token, "").length()) / token.length();
    }

    /**
     * Проверяет ошибку и сохранение причины.
     * @param action действие
     * @param phase ожидаемая стадия
     * @return исключение
     */
    private static StoreException expectFailure(Runnable action, String phase) {
        try {
            action.run();
        } catch (StoreException e) {
            require(e.getCause() != null, "cause: " + phase);
            String expected = switch (phase) {
                case "database" -> "прочитать товары";
                case "generation" -> "сформировать";
                case "font" -> "шрифт";
                default -> "записать";
            };
            require(e.getMessage().contains(expected), "error stage: " + phase);
            return e;
        }
        throw new AssertionError("Expected failure: " + phase);
    }

    /**
     * Завершает проверку при нарушении условия.
     * @param condition условие
     * @param message описание
     */
    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
