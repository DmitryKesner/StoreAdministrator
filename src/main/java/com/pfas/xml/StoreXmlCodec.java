package com.pfas.xml;

import com.pfas.exception.StoreException;
import com.pfas.validation.StoreValidator;
import com.pfas.xml.StoreSnapshot.PersonRow;
import com.pfas.xml.StoreSnapshot.PersonType;
import com.pfas.xml.StoreSnapshot.ProductRow;
import com.pfas.xml.StoreSnapshot.StoreRow;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;
import org.xml.sax.helpers.DefaultHandler;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.regex.Pattern;

/** Читает, проверяет и записывает XML-снимки приложения через DOM. */
public final class StoreXmlCodec {

    private static final String ROOT = "storeAdministrator";
    private static final String VERSION = "1";
    private static final int MAX_BYTES = 16 * 1024 * 1024;
    private static final Pattern INTEGER = Pattern.compile("[0-9]+");
    private static final Pattern PRICE = Pattern.compile(
            "-?[0-9]+(?:\\.[0-9]+)?(?:[eE][+-]?[0-9]+)?");

    /**
     * Читает и полностью проверяет снимок.
     *
     * @param path исходный XML-файл
     * @return проверенный снимок
     * @throws StoreException при ошибке чтения или проверки
     */
    public StoreSnapshot read(Path path) {
        try (InputStream input = Files.newInputStream(path)) {
            byte[] bytes = input.readNBytes(MAX_BYTES + 1);
            checkSize(bytes.length);
            Document document = builder().parse(new ByteArrayInputStream(bytes));
            Element root = document.getDocumentElement();
            if (!ROOT.equals(root.getTagName())) {
                throw new StoreException("Ожидается корневой элемент " + ROOT + ".");
            }
            checkAttributes(root, Set.of("version"));
            if (!VERSION.equals(required(root, "version"))) {
                throw new StoreException("Версия формата XML не поддерживается.");
            }

            List<Element> sections = children(root);
            if (!sections.stream().map(Element::getTagName).toList()
                    .equals(List.of("persons", "stores", "products"))) {
                throw new StoreException("Ожидаются разделы persons, stores, products в этом порядке.");
            }
            StoreSnapshot snapshot = new StoreSnapshot(
                    readRows(sections.get(0), "person", this::readPerson),
                    readRows(sections.get(1), "store", this::readStore),
                    readRows(sections.get(2), "product", this::readProduct));
            validate(snapshot);
            return snapshot;
        } catch (SAXParseException e) {
            throw new StoreException("Некорректный или запрещённый XML. Строка "
                    + e.getLineNumber() + ", столбец " + e.getColumnNumber() + ".", e);
        } catch (SAXException | IOException | ParserConfigurationException e) {
            throw new StoreException("Не удалось прочитать XML-файл.", e);
        }
    }

    /**
     * Проверяет идентификаторы, ссылки и правила предметной области.
     *
     * @param snapshot проверяемый снимок
     * @throws StoreException если снимок содержит некорректные данные
     */
    public void validate(StoreSnapshot snapshot) {
        Set<Integer> persons = new HashSet<>();
        for (PersonRow row : snapshot.persons()) {
            validateRow("person", row.id(), persons, () -> {
                if (row.type() == null) {
                    throw new StoreException("Тип человека обязателен.");
                }
                if (row.type() == PersonType.SELLER) {
                    StoreValidator.validateSeller(row.fullName(), row.phone());
                } else {
                    StoreValidator.validatePerson(row.fullName(), row.phone());
                }
            });
        }

        Set<Integer> stores = new HashSet<>();
        for (StoreRow row : snapshot.stores()) {
            validateRow("store", row.id(), stores, () -> {
                StoreValidator.validateStore(row.address(), row.specialization());
                if (row.directorRef() != null && !persons.contains(row.directorRef())) {
                    throw new StoreException("Директор с ID " + row.directorRef() + " отсутствует в persons.");
                }
            });
        }

        Set<Integer> products = new HashSet<>();
        for (ProductRow row : snapshot.products()) {
            validateRow("product", row.id(), products, () -> {
                StoreValidator.validateProduct(row.name(), row.price(), row.quantity(), row.storeRef());
                if (!stores.contains(row.storeRef())) {
                    throw new StoreException("Магазин с ID " + row.storeRef() + " отсутствует в stores.");
                }
            });
        }
    }

    /**
     * Записывает полный XML в UTF-8 и публикует его после успешной сериализации.
     *
     * @param snapshot исходные данные
     * @param path конечный XML-файл
     * @param replace разрешение заменить существующий файл
     * @throws StoreException если снимок некорректен или файл не удалось записать
     */
    public void write(StoreSnapshot snapshot, Path path, boolean replace) {
        validate(snapshot);
        Path destination = path.toAbsolutePath();
        Path temporary = null;
        try {
            Document document = builder().newDocument();
            Element root = document.createElement(ROOT);
            document.appendChild(root);
            root.setAttribute("version", VERSION);
            writeRows(root, "persons", snapshot.persons(), this::writePerson);
            writeRows(root, "stores", snapshot.stores(), this::writeStore);
            writeRows(root, "products", snapshot.products(), this::writeProduct);

            TransformerFactory factory = TransformerFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_STYLESHEET, "");
            var transformer = factory.newTransformer();
            transformer.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
            transformer.setOutputProperty(OutputKeys.INDENT, "yes");
            temporary = Files.createTempFile(destination.getParent(), ".store-", ".tmp");
            try (var output = Files.newOutputStream(temporary)) {
                transformer.transform(new DOMSource(document), new StreamResult(output));
            }
            if (!snapshot.equals(read(temporary))) {
                throw new StoreException("XML не сохраняет исходные данные без изменений.");
            }
            try (FileChannel channel = FileChannel.open(temporary, StandardOpenOption.WRITE)) {
                channel.force(true);
            }
            if (replace) {
                Files.move(temporary, destination,
                        StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } else {
                Files.move(temporary, destination);
            }
        } catch (IOException | TransformerException | ParserConfigurationException e) {
            throw new StoreException("Не удалось записать XML-файл: " + destination.getFileName(), e);
        } finally {
            if (temporary != null) {
                try {
                    Files.deleteIfExists(temporary);
                } catch (IOException ignored) {
                    // Не скрываем исходную ошибку записи.
                }
            }
        }
    }

    private static DocumentBuilder builder() throws ParserConfigurationException {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        factory.setAttribute("http://www.oracle.com/xml/jaxp/properties/maxElementDepth", "16");
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);

        DocumentBuilder builder = factory.newDocumentBuilder();
        builder.setErrorHandler(new DefaultHandler() {
            @Override
            public void error(SAXParseException e) throws SAXException {
                throw e;
            }

            @Override
            public void fatalError(SAXParseException e) throws SAXException {
                throw e;
            }
        });
        return builder;
    }

    private static void checkSize(long bytes) {
        if (bytes > MAX_BYTES) {
            throw new StoreException("Размер XML превышает 16 МиБ.");
        }
    }

    private static List<Element> children(Element parent) {
        List<Element> result = new ArrayList<>();
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element) {
                result.add(element);
            } else if (node.getNodeType() != Node.COMMENT_NODE
                    && !(node.getNodeType() == Node.TEXT_NODE && node.getNodeValue().isBlank())) {
                throw new StoreException("Недопустимое содержимое элемента " + parent.getTagName() + ".");
            }
        }
        return result;
    }

    private static void checkAttributes(Element element, Set<String> allowed) {
        if (element.getNamespaceURI() != null) {
            throw new StoreException("Пространства имён в формате XML не поддерживаются.");
        }
        var attributes = element.getAttributes();
        for (int i = 0; i < attributes.getLength(); i++) {
            if (!allowed.contains(attributes.item(i).getNodeName())) {
                throw new StoreException("Неизвестный атрибут элемента " + element.getTagName() + ".");
            }
        }
    }

    private static String required(Element element, String attribute) {
        if (!element.hasAttribute(attribute)) {
            throw new StoreException("Отсутствует атрибут " + attribute + ".");
        }
        return element.getAttribute(attribute);
    }

    private static String optional(Element element, String attribute) {
        return element.hasAttribute(attribute) ? element.getAttribute(attribute) : null;
    }

    private static int integer(Element element, String attribute) {
        String value = required(element, attribute);
        try {
            if (INTEGER.matcher(value).matches()) {
                return Integer.parseInt(value);
            }
        } catch (NumberFormatException ignored) {
            // Сообщение одинаково для неверной записи числа и выхода из диапазона.
        }
        throw new StoreException("Атрибут " + attribute + " должен содержать неотрицательное целое число.");
    }

    private static <T> List<T> readRows(Element section, String tag, Function<Element, T> readRow) {
        checkAttributes(section, Set.of());
        List<T> rows = new ArrayList<>();
        for (Element element : children(section)) {
            try {
                if (!tag.equals(element.getTagName()) || !children(element).isEmpty()) {
                    throw new StoreException("Ожидается элемент " + tag + " без вложенных элементов.");
                }
                rows.add(readRow.apply(element));
            } catch (StoreException e) {
                throw new StoreException("Раздел " + section.getTagName() + ", запись №"
                        + (rows.size() + 1) + ". " + e.getMessage(), e);
            }
        }
        return rows;
    }

    private PersonRow readPerson(Element element) {
        checkAttributes(element, Set.of("id", "type", "fullName", "phone"));
        PersonType type;
        try {
            type = PersonType.valueOf(required(element, "type"));
        } catch (IllegalArgumentException e) {
            throw new StoreException("Неизвестный тип человека.", e);
        }
        return new PersonRow(integer(element, "id"), type, required(element, "fullName"),
                optional(element, "phone"));
    }

    private StoreRow readStore(Element element) {
        checkAttributes(element, Set.of("id", "address", "specialization", "directorRef"));
        Integer director = element.hasAttribute("directorRef") ? integer(element, "directorRef") : null;
        return new StoreRow(integer(element, "id"), required(element, "address"),
                required(element, "specialization"), director);
    }

    private ProductRow readProduct(Element element) {
        checkAttributes(element, Set.of("id", "name", "price", "quantity", "storeRef"));
        String price = required(element, "price");
        if (!PRICE.matcher(price).matches()) {
            throw new StoreException("Цена должна быть десятичным числом с точкой.");
        }
        double value = Double.parseDouble(price);
        try {
            if (value == 0 && new BigDecimal(price).signum() != 0) {
                throw new StoreException("Цена слишком мала для сохранения без потери значения.");
            }
        } catch (NumberFormatException e) {
            throw new StoreException("Цена выходит за пределы поддерживаемого диапазона.", e);
        }
        return new ProductRow(integer(element, "id"), required(element, "name"),
                value, integer(element, "quantity"), integer(element, "storeRef"));
    }

    private static void validateRow(String type, int id, Set<Integer> ids, Runnable validateFields) {
        try {
            StoreValidator.validateId(id, "ID");
            if (!ids.add(id)) {
                throw new StoreException("Повторяющийся идентификатор.");
            }
            validateFields.run();
        } catch (StoreException e) {
            throw new StoreException(type + " (ID " + id + "). " + e.getMessage(), e);
        }
    }

    private static <T> void writeRows(Element root, String name, List<T> rows,
                                      BiFunction<Document, T, Element> writeRow) {
        Document document = root.getOwnerDocument();
        Element section = document.createElement(name);
        root.appendChild(section);
        for (T row : rows) {
            section.appendChild(writeRow.apply(document, row));
        }
    }

    private Element writePerson(Document document, PersonRow row) {
        Element element = rowElement(document, "person", row.id());
        element.setAttribute("type", row.type().name());
        element.setAttribute("fullName", row.fullName());
        if (row.phone() != null) {
            element.setAttribute("phone", row.phone());
        }
        return element;
    }

    private Element writeStore(Document document, StoreRow row) {
        Element element = rowElement(document, "store", row.id());
        element.setAttribute("address", row.address());
        element.setAttribute("specialization", row.specialization());
        if (row.directorRef() != null) {
            element.setAttribute("directorRef", row.directorRef().toString());
        }
        return element;
    }

    private Element writeProduct(Document document, ProductRow row) {
        Element element = rowElement(document, "product", row.id());
        element.setAttribute("name", row.name());
        element.setAttribute("price", Double.toString(row.price()));
        element.setAttribute("quantity", Integer.toString(row.quantity()));
        element.setAttribute("storeRef", Integer.toString(row.storeRef()));
        return element;
    }

    private static Element rowElement(Document document, String tag, int id) {
        Element element = document.createElement(tag);
        element.setAttribute("id", Integer.toString(id));
        return element;
    }
}
