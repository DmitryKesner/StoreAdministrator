
package com.pfas.service;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.pfas.Product;
import com.pfas.Seller;
import com.pfas.Store;
import com.pfas.exception.StoreException;
import com.lowagie.text.*;
import com.lowagie.text.pdf.*;
import java.awt.Color;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.Comparator;

import java.util.List;
import java.util.function.Supplier;

/** Формирует отчёты; DEBUG описывает подготовку PDF, INFO подтверждает сохранение конечного файла. */
public class ReportService {

    /** Журнал событий этого класса. */
    private static final Logger LOGGER = LogManager.getLogger(ReportService.class);

    private final ProductService productService;
    private final SellerService sellerService;
    private final StoreService storeService;

    public ReportService() {
        this(new ProductService(), new SellerService(), new StoreService());
    }

    ReportService(ProductService productService, SellerService sellerService, StoreService storeService) {
        this.productService = productService;
        this.sellerService = sellerService;
        this.storeService = storeService;
    }

    public List<Product> getReportProducts() {
        return productService.getAllProducts();
    }

    /**
     * Сохраняет все товары из БД в PDF независимо от состояния интерфейса.
     * Сессия закрывается до формирования документа. Сущности не изменяются.
     * DEBUG отмечает чтение и число строк; INFO пишется только после переноса готового PDF.
     *
     * @param destination конечный путь PDF
     * @param replace разрешена ли замена существующего файла
     * @throws StoreException при ошибке чтения БД, шрифта, формирования или записи
     */
    public void savePdf(Path destination, boolean replace) {
        savePdf(PdfReport.STOCK, destination, replace);
    }

    public void savePdf(PdfReport report, Path destination, boolean replace) {
        LOGGER.debug("Начало подготовки PDF «{}»: {}", report.title, destination);
        Path temporary = null;
        try {
            Path target = destination.toAbsolutePath();
            if (!replace && Files.exists(target)) {
                throw new FileAlreadyExistsException(target.toString());
            }
            List<String[]> rows = getRows(report);
            LOGGER.debug("Формирование PDF «{}»: строк={}", report.title, rows.size());
            BaseFont baseFont = loadPdfFont();
            temporary = Files.createTempFile(target.getParent(), ".store-report-", ".pdf");
            writePdf(temporary, report, rows, baseFont);
            if (replace) {
                // Не удаляем старый документ. Если атомарная замена недоступна,
                // сообщаем об ошибке вместо небезопасного удаления и копирования.
                Files.move(temporary, target,
                        StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } else {
                // ATOMIC_MOVE может заменить файл без разрешения: здесь он не используется.
                Files.move(temporary, target);
            }
            LOGGER.info("PDF сохранён: {}", target);
        } catch (IOException | SecurityException e) {
            StoreException error = new StoreException(
                    "Не удалось записать PDF. Проверьте путь, доступ к файлу и возможность "
                            + "атомарной замены. Существующий документ не заменён.", e);
            removeTemporary(temporary, error);
            throw error;
        } catch (StoreException e) {
            removeTemporary(temporary, e);
            throw e;
        } catch (RuntimeException e) {
            StoreException error = new StoreException("Не удалось сформировать PDF-отчёт.", e);
            removeTemporary(temporary, error);
            throw error;
        }
    }

    private List<String[]> getRows(PdfReport report) {
        List<String[]> rows = new ArrayList<>();
        switch (report) {
            case STOCK, PRICE_LIST -> {
                List<Product> products = readSorted(this::getReportProducts,
                        Comparator.comparing(Product::getId), "товары");
                for (Product product : products) {
                    String price = formatMoney(product.getRoundedPrice());
                    Store store = product.getStore();
                    if (report == PdfReport.STOCK) {
                        rows.add(new String[]{String.valueOf(rows.size() + 1), product.getName(), price,
                                String.valueOf(product.getQuantity()), storeLabel(store)});
                    } else {
                        rows.add(new String[]{product.getName(), price, store == null ? "Не указан" : store.toString()});
                    }
                }
            }
            case SELLERS -> {
                for (Seller seller : readSorted(sellerService::getAllSellers,
                        Comparator.comparing(Seller::getId), "продавцов")) {
                    rows.add(new String[]{seller.getFullName(), seller.getPhone()});
                }
            }
            case STORES -> {
                for (Store store : readSorted(storeService::getAllStores,
                        Comparator.comparing(Store::getId), "магазины")) {
                    rows.add(new String[]{store.getAddress(), store.getSpecialization(),
                            store.getDirector() == null ? "Не назначен" : store.getDirector().getFullName()});
                }
            }
        }
        return rows;
    }

    private static <T> List<T> readSorted(Supplier<List<T>> source, Comparator<T> order, String records) {
        try {
            List<T> rows = new ArrayList<>(source.get());
            rows.sort(order);
            return rows;
        } catch (RuntimeException e) {
            throw new StoreException("Не удалось прочитать " + records + " для PDF из базы данных.", e);
        }
    }

    /**
     * Загружает и встраивает TTF из classpath, в том числе из JAR.
     * @return шрифт с поддержкой кириллицы
     * @throws StoreException если ресурс отсутствует или не читается
     */
    private BaseFont loadPdfFont() {
        try (InputStream input = ReportService.class.getResourceAsStream(
                "/com/pfas/fonts/DejaVuSans.ttf")) {
            if (input == null) {
                throw new IOException("Ресурс DejaVuSans.ttf не найден.");
            }
            return BaseFont.createFont("DejaVuSans.ttf", BaseFont.IDENTITY_H,
                    BaseFont.EMBEDDED, false, input.readAllBytes(), null);
        } catch (IOException | RuntimeException e) {
            throw new StoreException("Не удалось загрузить встроенный шрифт PDF.", e);
        }
    }

    /**
     * Полностью формирует и закрывает временный PDF.
     * @param path временный файл
     * @param report описание столбцов и заголовка
     * @param rows строки в порядке ID
     * @param baseFont встроенный шрифт
     * @throws IOException при ошибке записи
     * @throws DocumentException при ошибке структуры документа
     */
    private void writePdf(Path path, PdfReport report, List<String[]> rows, BaseFont baseFont)
            throws IOException, DocumentException {
        Font font = new Font(baseFont, 10);
        Font heading = new Font(baseFont, 10, Font.BOLD);
        try (OutputStream output = Files.newOutputStream(path)) {
            Document document = new Document(PageSize.A4, 36, 36, 36, 36);
            try {
                PdfWriter.getInstance(document, output);
                document.addTitle(report.title);
                document.open();
                Paragraph title = new Paragraph(report.title,
                        new Font(baseFont, 16, Font.BOLD));
                title.setSpacingAfter(16);
                document.add(title);

                float[] widths = new float[report.columns.size()];
                for (int i = 0; i < widths.length; i++) {
                    widths[i] = report.columns.get(i).width();
                }
                PdfPTable table = new PdfPTable(widths);
                table.setWidthPercentage(100);
                table.setHeaderRows(1);
                table.setSplitRows(true);
                table.setSplitLate(true);
                for (PdfReport.Column column : report.columns) {
                    PdfPCell cell = pdfCell(column.label(), heading, Element.ALIGN_CENTER);
                    cell.setBackgroundColor(new Color(235, 238, 242));
                    table.addCell(cell);
                }
                for (String[] row : rows) {
                    for (int i = 0; i < row.length; i++) {
                        table.addCell(pdfCell(row[i], font, report.columns.get(i).alignment()));
                    }
                }
                if (rows.isEmpty()) {
                    PdfPCell empty = pdfCell(report.emptyMessage, font, Element.ALIGN_CENTER);
                    empty.setColspan(widths.length);
                    table.addCell(empty);
                }
                document.add(table);
            } finally {
                document.close();
            }
        }
    }

    /**
     * Создаёт ячейку без фиксированной высоты с переносом текста.
     * @param text значение
     * @param font шрифт
     * @param alignment горизонтальное выравнивание
     * @return ячейка таблицы
     */
    private PdfPCell pdfCell(String text, Font font, int alignment) {
        PdfPCell cell = new PdfPCell(new Phrase(text == null ? "" : text, font));
        cell.setPadding(5);
        cell.setHorizontalAlignment(alignment);
        cell.setVerticalAlignment(Element.ALIGN_TOP);
        return cell;
    }

    /**
     * Возвращает адрес или резервное обозначение магазина.
     * @param store магазин или null
     * @return отображаемое обозначение
     */
    private String storeLabel(Store store) {
        if (store == null) {
            return "Не указан";
        }
        String address = store.getAddress();
        return address == null || address.isBlank()
                ? "Магазин №" + store.getId() : address;
    }

    /**
     * Удаляет незавершённый файл, сохраняя ошибку очистки в исходном исключении.
     * @param temporary временный путь или null
     * @param error исходная ошибка
     */
    private void removeTemporary(Path temporary, StoreException error) {
        if (temporary != null) {
            try {
                Files.deleteIfExists(temporary);
            } catch (IOException | RuntimeException cleanupError) {
                error.addSuppressed(cleanupError);
            }
        }
    }

    public long getTotalQuantity(List<Product> products) {
        long totalQuantity = 0;

        for (Product product : products) {
            totalQuantity += product.getQuantity();
        }

        return totalQuantity;
    }

    public BigDecimal getTotalValue(List<Product> products) {
        BigDecimal totalValue = BigDecimal.ZERO.setScale(2);

        for (Product product : products) {
            totalValue = totalValue.add(product.getStockValue());
        }

        return totalValue;
    }

    /** Отображает уже рассчитанную сумму с десятичной запятой. */
    public static String formatMoney(BigDecimal amount) {
        return amount.toPlainString().replace('.', ',');
    }
}
