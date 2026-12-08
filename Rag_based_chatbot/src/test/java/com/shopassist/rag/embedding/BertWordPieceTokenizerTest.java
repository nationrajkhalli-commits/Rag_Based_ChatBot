package com.shopassist.rag.embedding;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class BertWordPieceTokenizerTest {

    @Test
    void encodesHelloWorldTheBertWay() throws Exception {
        BertWordPieceTokenizer tokenizer = load();
        BertWordPieceTokenizer.Tokenized plain = tokenizer.encode("hello world");
        assertArrayEquals(new long[]{101, 7592, 2088, 102}, plain.getIds());
        assertEquals(4, plain.getAttentionMask().length);
        assertEquals(1L, plain.getAttentionMask()[0]);
        assertEquals(0L, plain.getTokenTypeIds()[0]);

        BertWordPieceTokenizer.Tokenized punctuated = tokenizer.encode("Hello, world!");
        assertArrayEquals(new long[]{101, 7592, 1010, 2088, 999, 102}, punctuated.getIds());
    }

    @Test
    void splitsUnknownPiecesIntoUnk() throws Exception {
        BertWordPieceTokenizer tokenizer = load();
        assertEquals(Collections.singletonList("\u2603"), tokenizer.basicTokenize("\u2603"));
        BertWordPieceTokenizer.Tokenized tokenized = tokenizer.encode("\u2603");
        assertArrayEquals(new long[]{101, 100, 102}, tokenized.getIds());
    }

    private static BertWordPieceTokenizer load() throws Exception {
        InputStream stream = BertWordPieceTokenizerTest.class.getResourceAsStream("/minilm/vocab.txt");
        if (stream == null) {
            throw new IllegalStateException("vocab.txt is not on the test classpath");
        }
        try {
            return new BertWordPieceTokenizer(new InputStreamReader(stream, StandardCharsets.UTF_8), 256);
        } finally {
            stream.close();
        }
    }

    @Test
    void basicTokenizerLowercasesAndSplitsPunctuation() throws Exception {
        BertWordPieceTokenizer tokenizer = load();
        assertEquals(Arrays.asList("cruelty", "-", "free"), tokenizer.basicTokenize("Cruelty-free"));
    }
}
