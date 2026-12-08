package com.shopassist.rag.api;

import java.util.ArrayList;
import java.util.List;

public class ChatResponse {

    private String answer;
    private List<SourceHit> sources = new ArrayList<SourceHit>();

    public ChatResponse() {
    }

    public ChatResponse(String answer, List<SourceHit> sources) {
        this.answer = answer;
        this.sources = sources;
    }

    public String getAnswer() {
        return answer;
    }

    public void setAnswer(String answer) {
        this.answer = answer;
    }

    public List<SourceHit> getSources() {
        return sources;
    }

    public void setSources(List<SourceHit> sources) {
        this.sources = sources;
    }
}
