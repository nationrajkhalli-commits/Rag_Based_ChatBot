package com.shopassist.rag.vector;

import com.shopassist.rag.catalog.ProductDocument;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * In-memory vector store. The lecture uses HNSWLib, an approximate nearest-neighbor
 * index over cosine similarity. This store compares the query with every product
 * and keeps the true top K. The catalog has 30 products, so that comparison is the
 * whole index.
 */
public class InMemoryVectorStore {

    private final List<StoredVector> rows = new ArrayList<StoredVector>();

    public void add(ProductDocument document, float[] embedding) {
        rows.add(new StoredVector(document, embedding));
    }

    public int size() {
        return rows.size();
    }

    public List<ScoredDocument> search(float[] query, int k) {
        List<ScoredDocument> scored = new ArrayList<ScoredDocument>();
        for (int i = 0; i < rows.size(); i++) {
            StoredVector row = rows.get(i);
            scored.add(new ScoredDocument(row.document, VectorMath.cosine(query, row.embedding)));
        }
        Collections.sort(scored, new Comparator<ScoredDocument>() {
            public int compare(ScoredDocument left, ScoredDocument right) {
                return Double.compare(right.getScore(), left.getScore());
            }
        });
        if (k >= scored.size()) {
            return scored;
        }
        return new ArrayList<ScoredDocument>(scored.subList(0, Math.max(k, 0)));
    }

    private static final class StoredVector {
        private final ProductDocument document;
        private final float[] embedding;

        private StoredVector(ProductDocument document, float[] embedding) {
            this.document = document;
            this.embedding = embedding;
        }
    }
}
