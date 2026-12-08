package com.shopassist.rag.catalog;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.nio.file.Paths;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProductCatalogTest {

    @Test
    void loadsEveryProductWithTheLectureDocumentTemplate() throws Exception {
        List<ProductDocument> documents = ProductCatalog.load(Paths.get("data/data.json").toFile());
        assertEquals(30, documents.size());

        ProductDocument first = documents.get(0);
        assertEquals(1, first.getId());
        assertEquals("Essence Mascara Lash Princess", first.getTitle());
        assertEquals("beauty", first.getCategory());
        assertEquals(
                "Product Name: Essence Mascara Lash Princess\n"
                        + "Brand: Essence\n"
                        + "Category: beauty\n"
                        + "Description: The Essence Mascara Lash Princess is a popular mascara known for its volumizing and lengthening effects. Achieve dramatic lashes with this long-lasting and cruelty-free formula.\n"
                        + "Price: $9.99\n"
                        + "Rating: 2.56 / 5\n"
                        + "Tags: beauty, mascara",
                first.getPageContent());
    }

    @Test
    void missingTagsBecomeNone() throws Exception {
        String json = "{\"id\":7,\"title\":\"Desk\",\"brand\":\"Oak\",\"category\":\"furniture\",\"description\":\"A desk\",\"price\":10,\"rating\":4.5}";
        ProductDocument document = ProductCatalog.toDocument(new ObjectMapper().readTree(json));
        assertTrue(document.getPageContent().contains("Price: $10\n"));
        assertTrue(document.getPageContent().contains("Rating: 4.5 / 5\n"));
        assertTrue(document.getPageContent().endsWith("Tags: None"));
    }
}
