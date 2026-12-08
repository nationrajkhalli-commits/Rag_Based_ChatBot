package com.shopassist.rag.api;

public class StatusResponse {

    private boolean ready;
    private int productCount;
    private int topK;
    private String embeddingModel;
    private String message;

    public StatusResponse(boolean ready, int productCount, int topK, String embeddingModel, String message) {
        this.ready = ready;
        this.productCount = productCount;
        this.topK = topK;
        this.embeddingModel = embeddingModel;
        this.message = message;
    }

    public boolean isReady() {
        return ready;
    }

    public int getProductCount() {
        return productCount;
    }

    public int getTopK() {
        return topK;
    }

    public String getEmbeddingModel() {
        return embeddingModel;
    }

    public String getMessage() {
        return message;
    }
}
