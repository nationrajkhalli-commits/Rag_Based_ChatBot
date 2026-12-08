package com.shopassist.rag.rag;

import com.shopassist.rag.catalog.ProductCatalog;
import com.shopassist.rag.catalog.ProductDocument;
import com.shopassist.rag.embedding.BertWordPieceTokenizer;
import com.shopassist.rag.embedding.MiniLmEmbedder;
import com.shopassist.rag.vector.ScoredDocument;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Paths;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RagIndexTest {

    @Test
    void topHitForAMascaraQuestionIsTheMascara() throws Exception {
        InputStream vocab = RagIndexTest.class.getResourceAsStream("/minilm/vocab.txt");
        BertWordPieceTokenizer tokenizer = new BertWordPieceTokenizer(
                new InputStreamReader(vocab, StandardCharsets.UTF_8), 256);
        vocab.close();

        MiniLmEmbedder embedder = new MiniLmEmbedder(
                Paths.get("models/all-MiniLM-L6-v2/model.onnx").toAbsolutePath().toString(),
                tokenizer);
        try {
            List<ProductDocument> documents = ProductCatalog.load(Paths.get("data/data.json").toFile());
            RagIndex index = RagIndex.build(documents, embedder, 3);

            List<ScoredDocument> mascaraHits = index.retrieve("Which mascara lengthens lashes?");
            assertEquals(3, mascaraHits.size());
            assertTrue(mascaraHits.get(0).getScore() >= mascaraHits.get(1).getScore());
            assertTrue(mascaraHits.get(0).getDocument().getTitle().toLowerCase().contains("mascara"),
                    mascaraHits.get(0).getDocument().getTitle());

            List<ScoredDocument> perfumeHits = index.retrieve("Do you have Chanel perfume?");
            String top = perfumeHits.get(0).getDocument().getPageContent().toLowerCase();
            assertTrue(top.contains("chanel") || top.contains("fragrance"), top);

            String prompt = PromptBuilder.systemPrompt(mascaraHits);
            assertTrue(prompt.contains("You are a helpful and knowledgeable shopping assistant"));
            assertTrue(prompt.contains("Context: Product Name:"));
            assertTrue(prompt.contains("\n\nProduct Name:"));
        } finally {
            embedder.close();
        }
    }
}
