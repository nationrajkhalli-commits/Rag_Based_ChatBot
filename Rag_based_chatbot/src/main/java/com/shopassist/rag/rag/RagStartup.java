package com.shopassist.rag.rag;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class RagStartup implements ApplicationRunner {

    private final RagService ragService;

    public RagStartup(RagService ragService) {
        this.ragService = ragService;
    }

    public void run(ApplicationArguments args) {
        ragService.initialize();
    }
}
