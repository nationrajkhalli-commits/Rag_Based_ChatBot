package com.shopassist.rag.rag;

import ai.onnxruntime.OrtException;
import com.shopassist.rag.catalog.ProductDocument;
import com.shopassist.rag.embedding.MiniLmEmbedder;
import com.shopassist.rag.vector.InMemoryVectorStore;
import com.shopassist.rag.vector.ScoredDocument;

import java.util.List;

public class RagIndex {

    private final MiniLmEmbedder embedder;
    private final InMemoryVectorStore store;
    private final int topK;

    public RagIndex(MiniLmEmbedder embedder, InMemoryVectorStore store, int topK) {
        this.embedder = embedder;
        this.store = store;
        this.topK = topK;
    }

    public static RagIndex build(List<ProductDocument> documents, MiniLmEmbedder embedder, int topK) throws OrtException {
        InMemoryVectorStore store = new InMemoryVectorStore();
        for (int i = 0; i < documents.size(); i++) {
            ProductDocument document = documents.get(i);
            store.add(document, embedder.embed(document.getPageContent()));
        }
        return new RagIndex(embedder, store, topK);
    }

    public List<ScoredDocument> retrieve(String question) throws OrtException {
        float[] query = embedder.embed(question);
        return store.search(query, topK);
    }

    public int size() {
        return store.size();
    }
}
