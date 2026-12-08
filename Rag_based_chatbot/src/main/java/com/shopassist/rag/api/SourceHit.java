package com.shopassist.rag.api;

public class SourceHit {

    private int id;
    private String title;
    private String category;
    private double score;
    private String text;

    public SourceHit() {
    }

    public SourceHit(int id, String title, String category, double score, String text) {
        this.id = id;
        this.title = title;
        this.category = category;
        this.score = score;
        this.text = text;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public double getScore() {
        return score;
    }

    public void setScore(double score) {
        this.score = score;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }
}
