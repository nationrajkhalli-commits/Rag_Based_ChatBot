package com.shopassist.rag.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Phase 1, step 1 of the lecture pipeline: read data.json and turn each
 * product into one document. Products are short, so each product is its own
 * chunk (document-based chunking). The text matches the lecture template.
 */
public final class ProductCatalog {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private ProductCatalog() {
    }

    public static List<ProductDocument> load(File file) throws IOException {
        JsonNode root = MAPPER.readTree(file);
        JsonNode products = root.get("products");
        if (products == null || !products.isArray()) {
            throw new IOException("data.json must contain a products array.");
        }
        List<ProductDocument> documents = new ArrayList<ProductDocument>();
        for (JsonNode product : products) {
            documents.add(toDocument(product));
        }
        return documents;
    }

    static ProductDocument toDocument(JsonNode product) {
        int id = product.path("id").asInt();
        String title = text(product, "title");
        String category = text(product, "category");
        return new ProductDocument(id, title, category, pageContent(product));
    }

    static String pageContent(JsonNode product) {
        return "Product Name: " + text(product, "title") + "\n"
                + "Brand: " + text(product, "brand") + "\n"
                + "Category: " + text(product, "category") + "\n"
                + "Description: " + text(product, "description") + "\n"
                + "Price: $" + number(product.get("price")) + "\n"
                + "Rating: " + number(product.get("rating")) + " / 5\n"
                + "Tags: " + tags(product.get("tags"));
    }

    private static String text(JsonNode product, String field) {
        JsonNode node = product.get(field);
        if (node == null || node.isNull()) {
            return "";
        }
        return node.asText();
    }

    private static String number(JsonNode node) {
        if (node == null || node.isNull()) {
            return "";
        }
        if (node.isNumber()) {
            return new BigDecimal(node.asText()).stripTrailingZeros().toPlainString();
        }
        return node.asText();
    }

    /**
     * The lecture prints "None" only when tags is missing. An empty array is
     * joined to an empty string, which is what JavaScript does for [].
     */
    private static String tags(JsonNode node) {
        if (node == null || node.isNull() || !node.isArray()) {
            return "None";
        }
        StringBuilder joined = new StringBuilder();
        for (int i = 0; i < node.size(); i++) {
            if (i > 0) {
                joined.append(", ");
            }
            joined.append(node.get(i).asText());
        }
        return joined.toString();
    }
}
