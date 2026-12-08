package com.shopassist.rag.catalog;

public class ProductDocument {

    private final int id;
    private final String title;
    private final String category;
    private final String pageContent;

    public ProductDocument(int id, String title, String category, String pageContent) {
        this.id = id;
        this.title = title;
        this.category = category;
        this.pageContent = pageContent;
    }

    public int getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getCategory() {
        return category;
    }

    public String getPageContent() {
        return pageContent;
    }
}
