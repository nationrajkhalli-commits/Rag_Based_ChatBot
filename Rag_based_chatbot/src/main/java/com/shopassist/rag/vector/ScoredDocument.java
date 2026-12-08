package com.shopassist.rag.vector;

import com.shopassist.rag.catalog.ProductDocument;

public class ScoredDocument {

    private final ProductDocument document;
    private final double score;

    public ScoredDocument(ProductDocument document, double score) {
        this.document = document;
        this.score = score;
    }

    public ProductDocument getDocument() {
        return document;
    }

    public double getScore() {
        return score;
    }
}
