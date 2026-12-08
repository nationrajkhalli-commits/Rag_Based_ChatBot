package com.shopassist.rag.rag;

import ai.onnxruntime.OrtException;
import com.shopassist.rag.api.ApiException;
import com.shopassist.rag.api.ChatResponse;
import com.shopassist.rag.api.SourceHit;
import com.shopassist.rag.api.StatusResponse;
import com.shopassist.rag.catalog.ProductCatalog;
import com.shopassist.rag.catalog.ProductDocument;
import com.shopassist.rag.config.RagProperties;
import com.shopassist.rag.embedding.BertWordPieceTokenizer;
import com.shopassist.rag.embedding.MiniLmEmbedder;
import com.shopassist.rag.embedding.ModelDownloader;
import com.shopassist.rag.llm.GeminiClient;
import com.shopassist.rag.vector.ScoredDocument;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import javax.annotation.PreDestroy;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

@Service
public class RagService {

    private static final Logger log = LoggerFactory.getLogger(RagService.class);

    private final RagProperties properties;
    private final GeminiClient geminiClient;
    private volatile boolean ready;
    private volatile String startupError;
    private volatile int productCount;
    private volatile RagIndex index;
    private MiniLmEmbedder embedder;

    public RagService(RagProperties properties, GeminiClient geminiClient) {
        this.properties = properties;
        this.geminiClient = geminiClient;
    }

    public void initialize() {
        InputStream vocabStream = null;
        try {
            File dataFile = resolve(properties.getDataPath());
            File modelFile = resolve(properties.getModelPath());
            log.info("Loading and parsing data.json from {}...", dataFile.getAbsolutePath());
            List<ProductDocument> documents = ProductCatalog.load(dataFile);
            log.info("Processing {} products into documents...", documents.size());

            log.info("Checking local {} model at {}...", MiniLmEmbedder.MODEL_NAME, modelFile.getAbsolutePath());
            ModelDownloader.ensure(modelFile, properties.getModelUrl());

            vocabStream = RagService.class.getResourceAsStream("/minilm/vocab.txt");
            if (vocabStream == null) {
                throw new IllegalStateException("BERT vocabulary is missing from the application resources.");
            }
            BertWordPieceTokenizer tokenizer = new BertWordPieceTokenizer(
                    new InputStreamReader(vocabStream, StandardCharsets.UTF_8),
                    properties.getMaxSequenceLength());

            log.info("Initializing local vector store with HuggingFace embeddings ({})...", MiniLmEmbedder.MODEL_NAME);
            long started = System.currentTimeMillis();
            embedder = new MiniLmEmbedder(modelFile.getAbsolutePath(), tokenizer);
            log.info("Embedding model inputs: {}", embedder.inputNames());
            index = RagIndex.build(documents, embedder, properties.getTopK());
            productCount = documents.size();
            ready = true;
            log.info("RAG system initialized successfully. {} products embedded in {} ms. Retriever k={}.",
                    productCount, System.currentTimeMillis() - started, properties.getTopK());
        } catch (Exception ex) {
            ready = false;
            startupError = ex.getMessage() == null ? ex.toString() : ex.getMessage();
            log.error("RAG initialization failed: {}", startupError, ex);
            if (embedder != null) {
                embedder.close();
                embedder = null;
            }
        } finally {
            if (vocabStream != null) {
                try {
                    vocabStream.close();
                } catch (Exception ignored) {
                    // The index is already built, or startup has already recorded the error.
                }
            }
        }
    }

    public ChatResponse ask(String message) {
        if (!ready || index == null) {
            String detail = startupError == null
                    ? "RAG system is still initializing. Please try again in a moment."
                    : "RAG system failed to initialize: " + startupError;
            throw new ApiException(503, detail);
        }
        List<ScoredDocument> hits;
        try {
            hits = index.retrieve(message);
        } catch (OrtException ex) {
            throw new ApiException(500, "Failed to embed the question: " + ex.getMessage());
        }
        for (int i = 0; i < hits.size(); i++) {
            ScoredDocument hit = hits.get(i);
            log.info("Retrieved #{} score={} id={} title={}",
                    i + 1,
                    String.format("%.4f", hit.getScore()),
                    hit.getDocument().getId(),
                    hit.getDocument().getTitle());
        }
        String answer = geminiClient.generate(PromptBuilder.systemPrompt(hits), message);
        return new ChatResponse(answer, toSources(hits));
    }

    public StatusResponse status() {
        String message;
        if (ready) {
            message = "Chatbot ready for queries.";
        } else if (startupError != null) {
            message = startupError;
        } else {
            message = "RAG system is still initializing.";
        }
        return new StatusResponse(ready, productCount, properties.getTopK(), MiniLmEmbedder.MODEL_NAME, message);
    }

    @PreDestroy
    public void close() {
        if (embedder != null) {
            embedder.close();
        }
    }

    private static List<SourceHit> toSources(List<ScoredDocument> hits) {
        List<SourceHit> sources = new ArrayList<SourceHit>();
        for (int i = 0; i < hits.size(); i++) {
            ScoredDocument hit = hits.get(i);
            sources.add(new SourceHit(
                    hit.getDocument().getId(),
                    hit.getDocument().getTitle(),
                    hit.getDocument().getCategory(),
                    hit.getScore(),
                    hit.getDocument().getPageContent()));
        }
        return sources;
    }

    static File resolve(String path) {
        Path candidate = Paths.get(path);
        if (!candidate.isAbsolute()) {
            candidate = Paths.get(System.getProperty("user.dir")).resolve(candidate);
        }
        return candidate.toFile();
    }
}
