package com.shopassist.rag.embedding;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;

import java.io.Closeable;
import java.nio.FloatBuffer;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Local embedding model from the lecture: Xenova/all-MiniLM-L6-v2.
 * No embedding API is called. The ONNX file runs in this process.
 * Output is mean-pooled over tokens and L2-normalized, which is how
 * sentence-transformers turns this model into one vector per text.
 */
public class MiniLmEmbedder implements Closeable {

    public static final String MODEL_NAME = "Xenova/all-MiniLM-L6-v2";
    public static final int EMBEDDING_DIMENSION = 384;

    private final BertWordPieceTokenizer tokenizer;
    private final OrtEnvironment environment;
    private final OrtSession session;
    private final String outputName;

    public MiniLmEmbedder(String modelPath, BertWordPieceTokenizer tokenizer) throws OrtException {
        this.tokenizer = tokenizer;
        this.environment = OrtEnvironment.getEnvironment();
        OrtSession.SessionOptions options = new OrtSession.SessionOptions();
        options.setIntraOpNumThreads(2);
        this.session = environment.createSession(modelPath, options);
        this.outputName = chooseOutput(session.getOutputNames());
    }

    public float[] embed(String text) throws OrtException {
        BertWordPieceTokenizer.Tokenized tokenized = tokenizer.encode(text);
        Map<String, OnnxTensor> inputs = new HashMap<String, OnnxTensor>();
        try {
            Set<String> names = session.getInputNames();
            if (names.contains("input_ids")) {
                inputs.put("input_ids", OnnxTensor.createTensor(environment, new long[][]{tokenized.getIds()}));
            }
            if (names.contains("attention_mask")) {
                inputs.put("attention_mask", OnnxTensor.createTensor(environment, new long[][]{tokenized.getAttentionMask()}));
            }
            if (names.contains("token_type_ids")) {
                inputs.put("token_type_ids", OnnxTensor.createTensor(environment, new long[][]{tokenized.getTokenTypeIds()}));
            }
            synchronized (session) {
                OrtSession.Result result = session.run(inputs);
                try {
                    return toEmbedding((OnnxTensor) result.get(0), tokenized.getAttentionMask());
                } finally {
                    result.close();
                }
            }
        } finally {
            for (OnnxTensor tensor : inputs.values()) {
                tensor.close();
            }
        }
    }

    private float[] toEmbedding(OnnxTensor tensor, long[] attentionMask) throws OrtException {
        long[] shape = tensor.getInfo().getShape();
        FloatBuffer buffer = tensor.getFloatBuffer();
        if (shape.length == 3) {
            int sequence = (int) shape[1];
            int hidden = (int) shape[2];
            return l2Normalize(meanPool(buffer, attentionMask, sequence, hidden));
        }
        if (shape.length == 2 && shape[0] == 1) {
            float[] vector = new float[(int) shape[1]];
            buffer.get(vector);
            return l2Normalize(vector);
        }
        throw new IllegalStateException("Unexpected embedding output shape for " + outputName + ": " + shapeText(shape));
    }

    private static float[] meanPool(FloatBuffer buffer, long[] attentionMask, int sequence, int hidden) {
        float[] sum = new float[hidden];
        int counted = 0;
        int tokens = Math.min(sequence, attentionMask.length);
        for (int token = 0; token < tokens; token++) {
            if (attentionMask[token] == 0L) {
                continue;
            }
            int offset = token * hidden;
            for (int h = 0; h < hidden; h++) {
                sum[h] += buffer.get(offset + h);
            }
            counted++;
        }
        if (counted == 0) {
            return sum;
        }
        for (int h = 0; h < hidden; h++) {
            sum[h] = sum[h] / counted;
        }
        return sum;
    }

    static float[] l2Normalize(float[] vector) {
        double square = 0.0;
        for (int i = 0; i < vector.length; i++) {
            square += vector[i] * vector[i];
        }
        if (square == 0.0) {
            return vector;
        }
        float norm = (float) Math.sqrt(square);
        float[] normalized = new float[vector.length];
        for (int i = 0; i < vector.length; i++) {
            normalized[i] = vector[i] / norm;
        }
        return normalized;
    }

    private static String chooseOutput(Set<String> names) {
        if (names.contains("last_hidden_state")) {
            return "last_hidden_state";
        }
        if (names.isEmpty()) {
            throw new IllegalStateException("ONNX model has no outputs.");
        }
        return names.iterator().next();
    }

    private static String shapeText(long[] shape) {
        StringBuilder text = new StringBuilder();
        text.append('[');
        for (int i = 0; i < shape.length; i++) {
            if (i > 0) {
                text.append(", ");
            }
            text.append(shape[i]);
        }
        text.append(']');
        return text.toString();
    }

    public void close() {
        try {
            session.close();
        } catch (OrtException ex) {
            throw new IllegalStateException("Could not close the embedding model.", ex);
        }
    }

    public Set<String> inputNames() {
        return Collections.unmodifiableSet(session.getInputNames());
    }
}
